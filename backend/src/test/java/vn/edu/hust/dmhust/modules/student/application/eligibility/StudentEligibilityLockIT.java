package vn.edu.hust.dmhust.modules.student.application.eligibility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Facts;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.Race;

/**
 * S2-F12 T012, quickstart slice S1 scenarios 7 to 10, 13 and 14: the locked reads of contract C-01
 * serialize with deactivation, and lock several accounts tier by tier (constitution §V 2.3.0).
 * Every held lock is released as soon as its waiter is seen, well within {@code lock_timeout}.
 */
class StudentEligibilityLockIT extends StudentApiIT {

  private static final int RUNS = 20;

  @Autowired private StudentEligibility eligibility;
  @Autowired private AccountLifecycle lifecycle;
  @Autowired private AccountWriteRepository accountWrites;
  @Autowired private StudentProfileWriteRepository profileWrites;
  @Autowired private PlatformTransactionManager transactions;

  private TransactionTemplate tx;

  @BeforeEach
  void transactions() {
    tx = new TransactionTemplate(transactions);
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void theLockedReadsRefuseToRunOutsideATransaction() throws Exception {
    UUID id = fx.approved("lock-no-tx").accountId();

    assertThatThrownBy(() -> eligibility.readLocked(id))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThatThrownBy(() -> eligibility.readAllLocked(List.of(id)))
        .isInstanceOf(IllegalTransactionStateException.class);
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void aDeactivationWaitsForAHeldLockedReadAndThenRevokesTheSessions() throws Exception {
    UUID admin = fx.administrator().accountId();
    UUID target = fx.approved("lock-read-first").accountId();
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      Future<Facts> reader =
          pool.submit(held(locked, release, () -> eligibility.readLocked(target)));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      Future<Boolean> deactivation =
          pool.submit(() -> lifecycle.deactivate(admin, target, "Synthetic test reason"));
      LockWaits.awaitWaiters(jdbc, 1);
      assertThat(deactivation).as("deactivation while the read holds its locks").isNotDone();

      release.countDown();
      assertThat(reader.get(10, TimeUnit.SECONDS).eligibleForAccommodation()).isTrue();
      assertThat(deactivation.get(10, TimeUnit.SECONDS)).isTrue();
      assertThat(openSessions(target)).isZero();
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void aLockedReadWaitsForAHeldDeactivationAndSeesTheAccountInactive() throws Exception {
    UUID admin = fx.administrator().accountId();
    UUID target = fx.approved("lock-deactivate-first").accountId();
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      // The row-lock steps of ManageAccountHandler.deactivateOnce, held open.
      Future<Boolean> deactivation =
          pool.submit(
              held(
                  locked,
                  release,
                  () -> {
                    accountWrites.lockAdministratorRole();
                    boolean active = accountWrites.lockActive(target);
                    accountWrites.deactivate(admin, target, Instant.now());
                    return active;
                  }));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      Future<Facts> reader = pool.submit(() -> tx.execute(s -> eligibility.readLocked(target)));
      LockWaits.awaitWaiters(jdbc, 1);
      assertThat(reader).as("locked read while the deactivation holds the row").isNotDone();

      release.countDown();
      assertThat(deactivation.get(10, TimeUnit.SECONDS)).isTrue();
      Facts facts = reader.get(10, TimeUnit.SECONDS);
      assertThat(facts.accountActive()).isFalse();
      assertThat(facts.eligibleForAccommodation()).isFalse();
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void aLockedReadAndADeactivationStartedTogetherEndInOneSerialOrder() throws Exception {
    UUID admin = fx.administrator().accountId();
    for (int run = 0; run < RUNS; run++) {
      UUID target = fx.approved("lock-race").accountId();
      AtomicReference<Facts> read = new AtomicReference<>();
      AtomicReference<Boolean> deactivated = new AtomicReference<>();

      // Race.run rethrows any failure of either side, so a deadlock (40P01) or a lock timeout
      // fails the test.
      Race.run(
          () -> read.set(tx.execute(s -> eligibility.readLocked(target))),
          () -> deactivated.set(lifecycle.deactivate(admin, target, "Synthetic test reason")));

      assertThat(deactivated.get()).as("run %d", run).isTrue();
      assertThat(isActive(target)).as("run %d", run).isFalse();
      // Either order is legal: the read saw the account before or after the deactivation.
      assertThat(read.get().profileApproved()).as("run %d", run).isTrue();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void readAllLockedHoldsEveryAccountRowBeforeItWaitsOnAStudentRow() throws Exception {
    UUID p = fx.approved("lock-tier-p").accountId();
    UUID q = fx.approved("lock-tier-q").accountId();
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      Future<Object> studentRows =
          pool.submit(
              held(
                  locked,
                  release,
                  () -> {
                    profileWrites.lock(p);
                    profileWrites.lock(q);
                    return null;
                  }));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      Future<Map<UUID, Facts>> reader =
          pool.submit(() -> tx.execute(s -> eligibility.readAllLocked(List.of(q, p))));
      LockWaits.awaitWaiters(jdbc, 1);

      // Both account rows are already share-locked by the waiting read. A per-id loop, in any
      // order, would hold only one of them here.
      for (UUID account : List.of(p, q)) {
        assertThatThrownBy(() ->
                jdbc.queryForList(
                    "SELECT 1 FROM user_account WHERE id = ? FOR UPDATE NOWAIT", account))
            .as("account %s", account)
            .satisfies(e -> assertThat(sqlState(e)).isEqualTo("55P03"));
      }

      release.countDown();
      studentRows.get(10, TimeUnit.SECONDS);
      Map<UUID, Facts> facts = reader.get(10, TimeUnit.SECONDS);
      assertThat(facts).containsOnlyKeys(p, q);
      assertThat(facts.values()).allMatch(Facts::eligibleForAccommodation);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void readAllLockedGivesOneEntryPerDistinctIdAndRefusesMoreThanAThousand() throws Exception {
    UUID studying = fx.approved("lock-all-a").accountId();
    UUID pending = fx.pending("lock-all-b").accountId();
    UUID unsubmitted = fx.unsubmitted("lock-all-c").accountId();
    UUID unknown = UUID.randomUUID();

    Map<UUID, Facts> facts =
        tx.execute(s ->
            eligibility.readAllLocked(List.of(studying, pending, unsubmitted, unknown, pending)));

    assertThat(facts).hasSize(4).containsOnlyKeys(studying, pending, unsubmitted, unknown);
    assertThat(facts.get(studying)).isEqualTo(eligibility.read(studying));
    assertThat(facts.get(pending)).isEqualTo(eligibility.read(pending));
    assertThat(facts.get(unsubmitted)).isEqualTo(eligibility.read(unsubmitted));
    assertThat(facts.get(unknown)).isEqualTo(eligibility.read(unknown));

    List<UUID> tooMany = new ArrayList<>();
    for (int i = 0; i < 1001; i++) {
      tooMany.add(UUID.randomUUID());
    }
    assertThatThrownBy(() -> tx.execute(s -> eligibility.readAllLocked(tooMany)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** Runs {@code work} in a transaction that stays open until {@code release} opens. */
  private <T> java.util.concurrent.Callable<T> held(
      CountDownLatch locked, CountDownLatch release, Supplier<T> work) {
    return () ->
        tx.execute(status -> {
          T result = work.get();
          locked.countDown();
          try {
            release.await(5, TimeUnit.SECONDS);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          return result;
        });
  }

  private boolean isActive(UUID account) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT is_active FROM user_account WHERE id = ?", Boolean.class, account));
  }

  private long openSessions(UUID account) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM dms_session WHERE account_id = ? AND revoked_at IS NULL",
        Long.class,
        account);
  }

  private static String sqlState(Throwable failure) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      if (t instanceof SQLException sql) {
        return sql.getSQLState();
      }
    }
    return null;
  }
}
