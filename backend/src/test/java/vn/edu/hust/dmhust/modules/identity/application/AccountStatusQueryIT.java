package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery.AccountStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.PostgresIT;

/** S2-F12 T009: the identity side of contract C-01 (section 6), on the real schema. */
class AccountStatusQueryIT extends PostgresIT {

  private static final String PASSWORD = "Correct-Horse-9";

  @Autowired private AccountStatusQuery query;
  @Autowired private AccountLifecycle lifecycle;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private PlatformTransactionManager transactions;

  private IdentityFixtures fixtures;
  private TransactionTemplate tx;

  @BeforeEach
  void setUp() {
    fixtures = new IdentityFixtures(jdbc);
    tx = new TransactionTemplate(transactions);
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void findGivesTheClassificationAndStatusAndNothingForAnUnknownId() {
    UUID student = fixtures.student(IdentityFixtures.email("status-student"), PASSWORD);
    UUID staff =
        fixtures.staff(
            IdentityFixtures.email("status-staff"), PASSWORD, false, RoleCode.HOUSING_MANAGER);
    fixtures.deactivate(staff);
    UUID unknown = UUID.randomUUID();

    assertThat(query.find(unknown)).isEmpty();
    assertThat(query.find(student))
        .contains(new AccountStatus(student, Classification.STUDENT, true));
    assertThat(query.find(staff)).contains(new AccountStatus(staff, Classification.STAFF, false));
    assertThat(query.findAll(List.of(student, staff, unknown, student)))
        .containsOnlyKeys(student, staff);
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void theLockedReadsRefuseToRunOutsideATransaction() {
    UUID student = fixtures.student(IdentityFixtures.email("status-no-tx"), PASSWORD);

    assertThatThrownBy(() -> query.lockForShare(student))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThatThrownBy(() -> query.lockAllForShare(List.of(student)))
        .isInstanceOf(IllegalTransactionStateException.class);
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  @Tag("AC-S3-F20-002-02")
  void aHeldShareLockMakesAConcurrentDeactivationWaitUntilTheHolderCommits() throws Exception {
    UUID admin = administrator();
    UUID target = fixtures.student(IdentityFixtures.email("status-held"), PASSWORD);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      Future<Optional<AccountStatus>> holder =
          pool.submit(() ->
              tx.execute(status -> {
                Optional<AccountStatus> read = query.lockForShare(target);
                locked.countDown();
                awaitQuietly(release);
                return read;
              }));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      Future<Boolean> deactivation =
          pool.submit(() -> lifecycle.deactivate(admin, target, "Synthetic test reason"));
      LockWaits.awaitWaiters(jdbc, 1);
      assertThat(deactivation).as("deactivation while the share lock is held").isNotDone();

      release.countDown();
      assertThat(holder.get(10, TimeUnit.SECONDS))
          .contains(new AccountStatus(target, Classification.STUDENT, true));
      assertThat(deactivation.get(10, TimeUnit.SECONDS)).isTrue();
      assertThat(isActive(target)).isFalse();
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void lockAllForShareReturnsTheExistingIdsAndChecksItsInput() {
    UUID student = fixtures.student(IdentityFixtures.email("status-all"), PASSWORD);
    UUID staff =
        fixtures.staff(
            IdentityFixtures.email("status-all-staff"), PASSWORD, false, RoleCode.FINANCE_STAFF);
    UUID unknown = UUID.randomUUID();
    List<UUID> tooMany = new ArrayList<>();
    for (int i = 0; i < 1001; i++) {
      tooMany.add(UUID.randomUUID());
    }

    tx.executeWithoutResult(status -> {
      assertThat(query.lockAllForShare(List.of(student, staff, unknown)))
          .containsOnlyKeys(student, staff)
          .containsEntry(student, new AccountStatus(student, Classification.STUDENT, true))
          .containsEntry(staff, new AccountStatus(staff, Classification.STAFF, true));
      assertThat(query.lockAllForShare(List.of())).isEmpty();
    });
    // A refused input rolls the caller's transaction back, like any exception of a participant.
    assertThatThrownBy(() -> tx.executeWithoutResult(status -> query.lockAllForShare(tooMany)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            tx.executeWithoutResult(status -> query.lockAllForShare(Arrays.asList(student, null))))
        .isInstanceOf(NullPointerException.class);
  }

  private UUID administrator() {
    return fixtures.staff(
        IdentityFixtures.email("status-admin"), PASSWORD, false, RoleCode.SYSTEM_ADMINISTRATOR);
  }

  private boolean isActive(UUID account) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT is_active FROM user_account WHERE id = ?", Boolean.class, account));
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
