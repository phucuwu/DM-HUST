package vn.edu.hust.dmhust.platform.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitDecision.Denied;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitDecision.Reason;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * S2-F12 T036: the rate limiter on the real schema (AC-S2-F12-011-01 to 011-06) and the lead's test
 * list (07 L-5). Each test uses its own policy name, so tests never share counters. Limiters built
 * here with a {@link MutableClock} share the bean's store, keys and transaction manager.
 */
@ExtendWith(OutputCaptureExtension.class)
class RateLimiterIT extends PostgresIT {

  private static final Instant T0 = Instant.parse("2026-12-06T08:00:00Z");

  @Autowired private RateLimiter limiter;
  @Autowired private RateLimitKeys keys;
  @Autowired private NamedParameterJdbcOperations named;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private PlatformTransactionManager transactions;

  private TransactionTemplate tx;
  private MutableClock clock;
  private PostgresRateLimiter timed;

  @BeforeEach
  void setUp() {
    tx = new TransactionTemplate(transactions);
    clock = new MutableClock(T0);
    timed = new PostgresRateLimiter(named, keys, clock);
  }

  @Test
  @Tag("AC-S2-F12-011-01")
  void twentyParallelAttemptsAgainstACapOfFiveAllowExactlyFive() throws Exception {
    RateLimitPolicy policy = policy("conc", Duration.ZERO, 5, Duration.ofHours(1));
    RateLimitSubject subject = RateLimitSubject.email("parallel@example.test");
    ExecutorService pool = Executors.newFixedThreadPool(20);
    CountDownLatch go = new CountDownLatch(1);
    try {
      List<Future<RateLimitDecision>> attempts = new ArrayList<>();
      for (int i = 0; i < 20; i++) {
        attempts.add(
            pool.submit(() -> {
              go.await();
              return tx.execute(status -> limiter.acquire(policy, subject));
            }));
      }
      go.countDown();
      int allowed = 0;
      for (Future<RateLimitDecision> attempt : attempts) {
        RateLimitDecision decision = attempt.get(30, TimeUnit.SECONDS);
        if (decision.allowed()) {
          allowed++;
        } else {
          assertThat(((Denied) decision).reason()).isEqualTo(Reason.LIMITED);
        }
      }
      assertThat(allowed).isEqualTo(5);
      assertThat(rows(policy, subject)).isEqualTo(5);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-011-02")
  void theCooldownEndsAtExactlyThirtySecondsAcrossMidnight() {
    Instant beforeMidnight =
        LocalDateTime.parse("2026-12-06T23:59:50")
            .atZone(ZoneId.of("Asia/Ho_Chi_Minh"))
            .toInstant();
    clock.set(beforeMidnight);
    RateLimitPolicy policy = policy("cool", Duration.ofSeconds(30), 5, Duration.ofHours(24));
    RateLimitSubject subject = RateLimitSubject.email("cooldown@example.test");

    assertThat(acquireAt(beforeMidnight, policy, subject).allowed()).isTrue();
    assertThat(acquireAt(beforeMidnight.plusMillis(29_999), policy, subject))
        .isEqualTo(new Denied(beforeMidnight.plusSeconds(30), Reason.LIMITED));
    assertThat(acquireAt(beforeMidnight.plusSeconds(30), policy, subject).allowed()).isTrue();
  }

  @Test
  @Tag("AC-S2-F12-011-02")
  void anEventExactlyTwentyFourHoursOldNoLongerCounts() {
    RateLimitPolicy policy = policy("day", Duration.ZERO, 2, Duration.ofHours(24));
    RateLimitSubject subject = RateLimitSubject.email("window@example.test");

    assertThat(acquireAt(T0, policy, subject).allowed()).isTrue();
    assertThat(acquireAt(T0.plus(Duration.ofHours(1)), policy, subject).allowed()).isTrue();
    assertThat(acquireAt(T0.plus(Duration.ofHours(2)), policy, subject))
        .isEqualTo(new Denied(T0.plus(Duration.ofHours(24)), Reason.LIMITED));
    assertThat(acquireAt(T0.plus(Duration.ofHours(24)), policy, subject).allowed()).isTrue();
  }

  @Test
  @Tag("AC-S2-F12-011-03")
  void policiesAndKeysAreIsolated() {
    RateLimitPolicy first = policy("iso-a", Duration.ofHours(1), 1, Duration.ofHours(1));
    RateLimitPolicy second = policy("iso-b", Duration.ofHours(1), 1, Duration.ofHours(1));
    RateLimitSubject x = RateLimitSubject.email("x@example.test");
    RateLimitSubject y = RateLimitSubject.email("y@example.test");

    assertThat(acquireAt(T0, first, x).allowed()).isTrue();
    assertThat(acquireAt(T0, first, x).allowed()).isFalse();
    assertThat(acquireAt(T0, second, x).allowed()).as("another policy").isTrue();
    assertThat(acquireAt(T0, first, y).allowed()).as("another key").isTrue();
  }

  @Test
  @Tag("AC-S2-F12-011-04")
  void aRolledBackOrDeniedAttemptCountsNothing() {
    RateLimitPolicy policy = policy("rollback", Duration.ZERO, 1, Duration.ofHours(1));
    RateLimitSubject subject = RateLimitSubject.email("rollback@example.test");

    tx.executeWithoutResult(status -> {
      assertThat(timed.acquire(policy, subject).allowed()).isTrue();
      status.setRollbackOnly();
    });
    assertThat(rows(policy, subject)).isZero();

    assertThat(acquireAt(T0, policy, subject).allowed()).isTrue();
    assertThat(acquireAt(T0, policy, subject).allowed()).isFalse();
    assertThat(rows(policy, subject)).as("the denied attempt wrote nothing").isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F12-011-04")
  void aCooldownOnlyEventStartsTheCooldownAndLeavesTheAllowance() {
    RateLimitPolicy policy = policy("initial", Duration.ofSeconds(30), 1, Duration.ofHours(1));
    RateLimitSubject subject = RateLimitSubject.email("initial@example.test");
    clock.set(T0);
    tx.executeWithoutResult(status -> timed.recordCooldown(policy, subject));

    assertThat(acquireAt(T0.plusSeconds(10), policy, subject))
        .isEqualTo(new Denied(T0.plusSeconds(30), Reason.LIMITED));
    assertThat(acquireAt(T0.plusSeconds(30), policy, subject).allowed())
        .as("the cap of one is still free")
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F12-011-05")
  void unavailableLimitStateDeniesWithoutSideEffectsAndLogsNoKey(CapturedOutput output)
      throws Exception {
    RateLimitPolicy policy = policy("closed", Duration.ZERO, 5, Duration.ofHours(1));
    String email = "unavailable@example.test";
    RateLimitSubject subject = RateLimitSubject.email(email);
    ExecutorService pool = Executors.newSingleThreadExecutor();
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      Future<?> holder =
          pool.submit(() ->
              tx.executeWithoutResult(status -> {
                jdbc.execute("LOCK TABLE rate_limit_event IN ACCESS EXCLUSIVE MODE");
                locked.countDown();
                awaitQuietly(release);
              }));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      RateLimitDecision decision =
          tx.execute(status -> {
            jdbc.execute("SET LOCAL lock_timeout = '200ms'");
            RateLimitDecision inside = limiter.acquire(policy, subject);
            assertThat(jdbc.queryForObject("SELECT 1", Integer.class))
                .as("the caller's transaction is still usable")
                .isEqualTo(1);
            return inside;
          });

      release.countDown();
      holder.get(10, TimeUnit.SECONDS);
      assertThat(decision).isInstanceOf(Denied.class);
      assertThat(((Denied) decision).reason()).isEqualTo(Reason.UNAVAILABLE);
      assertThat(rows(policy, subject)).isZero();
      String digest = keys.digest(subject).orElseThrow();
      assertThat(output.getAll())
          .contains("Rate limit state unavailable for policy " + policy.name())
          .doesNotContain(email)
          .doesNotContain(digest);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-011-05")
  void withoutASecretEveryAttemptIsDenied() {
    PostgresRateLimiter unkeyed = new PostgresRateLimiter(named, new RateLimitKeys(""), clock);
    RateLimitPolicy policy = policy("nokey", Duration.ZERO, 5, Duration.ofHours(1));

    RateLimitDecision decision =
        tx.execute(status -> unkeyed.acquire(policy, RateLimitSubject.email("nokey@example.test")));

    assertThat(decision)
        .isEqualTo(new Denied(T0.plus(PostgresRateLimiter.UNAVAILABLE_RETRY), Reason.UNAVAILABLE));
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM rate_limit_event WHERE policy = ?",
                Long.class,
                policy.name()))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F12-011-06")
  void storedKeysAreHmacDigestsAndNeverTheEmail() {
    RateLimitPolicy policy = policy("digest", Duration.ZERO, 5, Duration.ofHours(1));
    String email = "Private.Person@Example.TEST";
    RateLimitSubject subject = RateLimitSubject.email(email);

    acquireAt(T0, policy, subject);

    List<String> stored =
        jdbc.queryForList(
            "SELECT key_digest FROM rate_limit_event WHERE policy = ?",
            String.class,
            policy.name());
    assertThat(stored).containsExactly(keys.digest(subject).orElseThrow());
    assertThat(stored.get(0)).matches("[0-9a-f]{64}").doesNotContainIgnoringCase("private");
  }

  @Test
  @Tag("AC-S2-F12-011-01")
  void decidingDeletesTheKeysExpiredEventsAndTheKeyIndexExists() {
    RateLimitPolicy policy = policy("cleanup", Duration.ofSeconds(30), 5, Duration.ofHours(24));
    RateLimitSubject subject = RateLimitSubject.email("cleanup@example.test");
    String digest = keys.digest(subject).orElseThrow();
    jdbc.update(
        "INSERT INTO rate_limit_event (id, policy, key_digest, occurred_at, consumes_allowance)"
            + " VALUES (?, ?, ?, ?, true)",
        UUID.randomUUID(),
        policy.name(),
        digest,
        T0.minus(Duration.ofHours(25)).atOffset(ZoneOffset.UTC));

    assertThat(acquireAt(T0, policy, subject).allowed()).isTrue();

    assertThat(rows(policy, subject)).as("only the new event is left").isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE indexname = 'ix_rate_limit_event_key'",
                String.class))
        .contains("(policy, key_digest, occurred_at)");
  }

  @Test
  @Tag("AC-S2-F12-011-01")
  void aRestartedLimiterSeesEarlierEvents() {
    RateLimitPolicy policy = policy("restart", Duration.ofMinutes(5), 5, Duration.ofHours(1));
    RateLimitSubject subject = RateLimitSubject.email("restart@example.test");
    assertThat(acquireAt(T0, policy, subject).allowed()).isTrue();

    PostgresRateLimiter restarted = new PostgresRateLimiter(named, keys, clock);
    clock.set(T0.plusSeconds(60));

    RateLimitDecision decision = tx.execute(status -> restarted.acquire(policy, subject));

    assertThat(decision).isEqualTo(new Denied(T0.plus(Duration.ofMinutes(5)), Reason.LIMITED));
  }

  @Test
  @Tag("AC-S2-F12-011-02")
  void anAttemptThatWaitsForTheLockIsDecidedAtTheTimeItGetsTheLock() throws Exception {
    RateLimitPolicy policy = policy("wait", Duration.ofSeconds(30), 5, Duration.ofHours(24));
    RateLimitSubject subject = RateLimitSubject.email("wait@example.test");
    assertThat(acquireAt(T0, policy, subject).allowed()).isTrue();
    clock.set(T0.plusSeconds(29));
    CountDownLatch holding = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<?> holder =
          pool.submit(() ->
              tx.executeWithoutResult(status -> {
                jdbc.query(
                    "SELECT pg_advisory_xact_lock(?, ?)",
                    rs -> {},
                    PostgresRateLimiter.LOCK_NAMESPACE,
                    PostgresRateLimiter.lockKey(policy, keys.digest(subject).orElseThrow()));
                holding.countDown();
                awaitQuietly(release);
              }));
      assertThat(holding.await(5, TimeUnit.SECONDS)).isTrue();
      Future<RateLimitDecision> waiting =
          pool.submit(() -> tx.execute(status -> timed.acquire(policy, subject)));
      awaitAdvisoryLockWaiter();
      clock.set(T0.plusSeconds(31));
      release.countDown();
      holder.get(5, TimeUnit.SECONDS);

      assertThat(waiting.get(5, TimeUnit.SECONDS).allowed()).isTrue();
      assertThat(
              jdbc.queryForObject(
                  "SELECT max(occurred_at) FROM rate_limit_event WHERE policy = ?",
                  OffsetDateTime.class,
                  policy.name()))
          .isEqualTo(T0.plusSeconds(31).atOffset(ZoneOffset.UTC));
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-011-04")
  void theLimiterOnlyRunsInTheCallersTransaction() {
    RateLimitPolicy policy = policy("mandatory", Duration.ZERO, 5, Duration.ofHours(1));
    RateLimitSubject subject = RateLimitSubject.email("mandatory@example.test");

    assertThatThrownBy(() -> limiter.acquire(policy, subject))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThatThrownBy(() -> limiter.recordCooldown(policy, subject))
        .isInstanceOf(IllegalTransactionStateException.class);
  }

  private RateLimitDecision acquireAt(
      Instant at, RateLimitPolicy policy, RateLimitSubject subject) {
    clock.set(at);
    return tx.execute(status -> timed.acquire(policy, subject));
  }

  private long rows(RateLimitPolicy policy, RateLimitSubject subject) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM rate_limit_event WHERE policy = ? AND key_digest = ?",
        Long.class,
        policy.name(),
        keys.digest(subject).orElseThrow());
  }

  /** A policy name of its own for this run, so counters never leak between tests or runs. */
  private static RateLimitPolicy policy(String label, Duration cooldown, int cap, Duration window) {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    return new RateLimitPolicy("it." + label + "." + suffix, cooldown, cap, window);
  }

  /** Waits until a session waits for an advisory lock, at most five seconds. */
  private void awaitAdvisoryLockWaiter() throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline) {
      Long waiters =
          jdbc.queryForObject(
              "SELECT count(*) FROM pg_locks WHERE locktype = 'advisory' AND NOT granted",
              Long.class);
      if (waiters != null && waiters > 0) {
        return;
      }
      Thread.sleep(20);
    }
    throw new AssertionError("no session waited for the advisory lock");
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
