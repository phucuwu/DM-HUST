package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.sql.Timestamp;
import java.time.Duration;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * AC-S1-F02-011-05 (research B4): parallel wrong passwords cannot avoid, delay or extend the lock.
 * The exact failure count is not asserted, because attempts that read the account before the lock
 * was set still count.
 */
@Import(MutableClockConfig.class)
class LoginLockoutConcurrencyIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";
  private static final int ATTEMPTS = 10;
  private static final int RUNS = 20;

  @Autowired ManageSessionHandler signIn;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;

  @Test
  @Tag("AC-S1-F02-011-05")
  void tenParallelWrongPasswordsLockForFifteenMinutesFromTheFifthFailure() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(ATTEMPTS);
    try {
      for (int run = 0; run < RUNS; run++) {
        Instant t = Instant.parse("2026-11-21T10:00:00Z").plus(Duration.ofHours(run));
        clock.set(t);
        String email = IdentityFixtures.email("parallel");
        UUID account = new IdentityFixtures(jdbc).student(email, PASSWORD);

        CountDownLatch start = new CountDownLatch(1);
        List<Future<IdentityErrorCode>> attempts = new ArrayList<>();
        for (int i = 0; i < ATTEMPTS; i++) {
          attempts.add(
              pool.submit(() -> {
                start.await();
                try {
                  signIn.signIn(email, "wrong passphrase " + UUID.randomUUID());
                  return null;
                } catch (DomainException e) {
                  return IdentityErrorCode.valueOf(e.code());
                }
              }));
        }
        start.countDown();
        for (Future<IdentityErrorCode> attempt : attempts) {
          assertThat(attempt.get(60, TimeUnit.SECONDS))
              .as("run %d", run)
              .isEqualTo(IdentityErrorCode.AUTH_INVALID_CREDENTIALS);
        }

        Map<String, Object> row =
            jdbc.queryForMap(
                "SELECT failed_login_count, locked_until FROM user_account WHERE id = ?", account);
        assertThat(((Timestamp) row.get("locked_until")).toInstant())
            .as("run %d: locked 15 minutes after the fifth failure, never later", run)
            .isEqualTo(t.plus(Duration.ofMinutes(15)));
        assertThat(((Number) row.get("failed_login_count")).intValue())
            .as("run %d", run)
            .isBetween(5, ATTEMPTS);
        assertThat(
                jdbc.queryForObject(
                    "SELECT count(*) FROM audit_event WHERE event_type = 'LOGIN_LOCKED'"
                        + " AND target_id = ?",
                    Long.class,
                    account.toString()))
            .as("run %d: one lock, one audit row", run)
            .isEqualTo(1);

        clock.set(t.plus(Duration.ofMinutes(14)).plusSeconds(59));
        DomainException refused =
            catchThrowableOfType(DomainException.class, () -> signIn.signIn(email, PASSWORD));
        assertThat(refused.code()).isEqualTo(IdentityErrorCode.AUTH_INVALID_CREDENTIALS.name());

        clock.set(t.plus(Duration.ofMinutes(15)).plusSeconds(1));
        assertThat(signIn.signIn(email, PASSWORD).accountId()).isEqualTo(account);
      }
    } finally {
      pool.shutdownNow();
    }
  }
}
