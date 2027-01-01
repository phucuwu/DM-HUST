package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * What a sign-in does to the account row while other transactions use it. A clean account is only
 * read ({@code FOR SHARE}), so the sign-in does not wait for a transaction that also only reads it;
 * a failure count or an expired lock is still cleared, whatever runs at the same moment.
 */
@Import(MutableClockConfig.class)
class SignInAccountLockIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";
  private static final Instant T = Instant.parse("2026-11-21T10:00:00Z");

  @Autowired ManageSessionHandler signIn;
  @Autowired ManageAccountHandler manageAccounts;
  @Autowired AccountWriteRepository accounts;
  @Autowired SessionWriteRepository sessions;
  @Autowired PlatformTransactionManager transactions;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;

  private final ExecutorService pool = Executors.newFixedThreadPool(3);
  private final CountDownLatch release = new CountDownLatch(1);
  private String email;
  private UUID account;

  @BeforeEach
  void aStudent() {
    clock.set(T);
    email = IdentityFixtures.email("row-lock");
    account = new IdentityFixtures(jdbc).student(email, PASSWORD);
  }

  @AfterEach
  void stop() {
    release.countDown();
    pool.shutdownNow();
  }

  @Test
  @Tag("AC-S1-F02-011-01")
  void aSignInDoesNotWaitForATransactionThatOnlyReadsTheAccount() throws Exception {
    // As a billing batch does for every student it bills.
    Future<?> reader =
        hold(
            () -> jdbc.queryForList("SELECT id FROM user_account WHERE id = ? FOR SHARE", account));

    // The reader holds the row until the sign-in returned; a wait would end in a lock timeout.
    assertThat(signIn.signIn(email, PASSWORD).accountId()).isEqualTo(account);
    assertThat(liveSessions()).isEqualTo(1);

    release.countDown();
    reader.get(30, TimeUnit.SECONDS);
  }

  @Test
  @Tag("AC-S1-F02-011-01")
  void twoSignInsOfOneAccountAtTheSameMomentBothSucceed() throws Exception {
    CyclicBarrier bothRead = new CyclicBarrier(2);
    Supplier<UUID> open =
        () ->
            tx().execute(status -> {
              accounts.lockForSignIn(account).orElseThrow();
              await(bothRead);
              accounts.recordSuccessfulSignIn(account);
              return openSession();
            });
    Future<UUID> first = pool.submit(open::get);
    Future<UUID> second = pool.submit(open::get);

    assertThat(first.get(30, TimeUnit.SECONDS)).isNotEqualTo(second.get(30, TimeUnit.SECONDS));
    assertThat(liveSessions()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void aSignInThatWaitsForAFailureClearsTheCountThatFailureWrote() throws Exception {
    // The account was clean when the sign-in read it; the failure is not committed yet.
    Future<?> failure = hold(() -> accounts.recordFailedSignIn(account, T));
    Future<UUID> success = pool.submit(() -> signIn.signIn(email, PASSWORD).accountId());
    LockWaits.awaitWaiters(jdbc, 1);
    release.countDown();
    failure.get(30, TimeUnit.SECONDS);

    assertThat(success.get(30, TimeUnit.SECONDS)).isEqualTo(account);
    assertThat(state()).isEqualTo(LockoutPolicy.State.CLEAN);
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  @Tag("AC-S1-F02-011-05")
  void aSignInThatWaitsForTheFifthFailureIsRefusedAndLeavesTheLock() throws Exception {
    failures(4);
    Future<?> fifth = hold(() -> accounts.recordFailedSignIn(account, T));
    Future<UUID> success = pool.submit(() -> signIn.signIn(email, PASSWORD).accountId());
    LockWaits.awaitWaiters(jdbc, 1);
    release.countDown();
    fifth.get(30, TimeUnit.SECONDS);

    Exception refused =
        catchThrowableOfType(Exception.class, () -> success.get(30, TimeUnit.SECONDS));
    assertThat(refused.getCause())
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("AUTH_INVALID_CREDENTIALS"));
    assertThat(state()).isEqualTo(new LockoutPolicy.State(5, T.plus(LockoutPolicy.LOCK_DURATION)));
    assertThat(liveSessions()).isZero();
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  @Tag("AC-S1-F02-011-05")
  void aFailureThatWaitsForASignInStartsANewCount() throws Exception {
    // From a clean account (the sign-in writes nothing), a count, and an expired lock.
    for (int before : List.of(0, 4, 5)) {
      jdbc.update(
          "UPDATE user_account SET failed_login_count = ?, locked_until = ? WHERE id = ?",
          before,
          before == 5 ? Timestamp.from(T.minusSeconds(1)) : null,
          account);
      CountDownLatch signedIn = new CountDownLatch(1);
      CountDownLatch commit = new CountDownLatch(1);
      Future<?> success =
          pool.submit(() ->
              tx().executeWithoutResult(status -> {
                accounts.lockForSignIn(account).orElseThrow();
                accounts.recordSuccessfulSignIn(account);
                openSession();
                signedIn.countDown();
                await(commit);
              }));
      assertThat(signedIn.await(30, TimeUnit.SECONDS)).isTrue();
      Future<LockoutPolicy.State> failure =
          pool.submit(() -> accounts.recordFailedSignIn(account, T));
      LockWaits.awaitWaiters(jdbc, 1);
      commit.countDown();
      success.get(30, TimeUnit.SECONDS);

      assertThat(failure.get(30, TimeUnit.SECONDS))
          .as("one failure after a success, from a count of %d", before)
          .isEqualTo(new LockoutPolicy.State(1, null));
      assertThat(state()).isEqualTo(new LockoutPolicy.State(1, null));
    }
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void aSignInAfterTheLockExpiredClearsTheCountAndTheLock() {
    failures(5);
    assertThat(state().lockedUntil()).isNotNull();
    clock.set(T.plus(LockoutPolicy.LOCK_DURATION).plus(Duration.ofSeconds(1)));

    assertThat(signIn.signIn(email, PASSWORD).accountId()).isEqualTo(account);
    assertThat(state()).isEqualTo(LockoutPolicy.State.CLEAN);
  }

  @Test
  @Tag("AC-S1-F02-011-09")
  @Tag("BR-AUTH-26")
  void aDeactivationWaitsForAnOpenSignInAndRevokesItsSession() throws Exception {
    UUID admin =
        new IdentityFixtures(jdbc)
            .staff(
                IdentityFixtures.email("row-lock-admin"),
                PASSWORD,
                false,
                RoleCode.SYSTEM_ADMINISTRATOR);
    Future<?> success =
        hold(() -> {
          accounts.lockForSignIn(account).orElseThrow();
          accounts.recordSuccessfulSignIn(account);
          openSession();
        });
    Future<Boolean> deactivation =
        pool.submit(() -> manageAccounts.deactivate(admin, account, "Left the dormitory."));
    LockWaits.awaitWaiters(jdbc, 1);
    release.countDown();
    success.get(30, TimeUnit.SECONDS);

    assertThat(deactivation.get(30, TimeUnit.SECONDS)).isTrue();
    assertThat(liveSessions()).as("the session opened just before is revoked").isZero();
  }

  // helpers ---------------------------------------------------------------------------------------

  /** Runs {@code work} in a transaction that stays open until {@link #release}. */
  private Future<?> hold(Runnable work) throws InterruptedException {
    CountDownLatch done = new CountDownLatch(1);
    Future<?> holder =
        pool.submit(() ->
            tx().executeWithoutResult(status -> {
              work.run();
              done.countDown();
              await(release);
            }));
    assertThat(done.await(30, TimeUnit.SECONDS)).as("the transaction holds the row").isTrue();
    return holder;
  }

  private TransactionTemplate tx() {
    return new TransactionTemplate(transactions);
  }

  private void failures(int count) {
    for (int i = 0; i < count; i++) {
      accounts.recordFailedSignIn(account, T);
    }
  }

  private UUID openSession() {
    UUID session = UUID.randomUUID();
    String hash = (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
    sessions.openSession(session, account, hash, T);
    return session;
  }

  private LockoutPolicy.State state() {
    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT failed_login_count, locked_until FROM user_account WHERE id = ?", account);
    Timestamp locked = (Timestamp) row.get("locked_until");
    return new LockoutPolicy.State(
        ((Number) row.get("failed_login_count")).intValue(),
        locked == null ? null : locked.toInstant());
  }

  private long liveSessions() {
    return jdbc.queryForObject(
        "SELECT count(*) FROM dms_session WHERE account_id = ? AND revoked_at IS NULL",
        Long.class,
        account);
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(30, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static void await(CyclicBarrier barrier) {
    try {
      barrier.await(30, TimeUnit.SECONDS);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
