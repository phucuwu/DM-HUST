package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * AC-S1-F02-003-06 (FND-38; BR-AUTH-14, 26): an activity touch racing an account-wide revocation
 * can never leave the session live, whichever statement runs first.
 */
class RevocationVsTouchConcurrencyIT extends PostgresIT {

  private static final int RUNS = 100;

  @Autowired SessionWriteRepository statements;
  @Autowired JdbcTemplate jdbc;

  @Test
  @Tag("AC-S1-F02-003-06")
  @Tag("BR-AUTH-14")
  @Tag("BR-AUTH-26")
  void aTouchRacingARevocationAlwaysEndsRevoked() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      UUID account =
          new IdentityFixtures(jdbc).student(IdentityFixtures.email("race-touch"), "irrelevant pw");
      for (int run = 0; run < RUNS; run++) {
        Instant now = Instant.now();
        UUID session = UUID.randomUUID();
        jdbc.update(
            "INSERT INTO dms_session (id, account_id, created_at, last_activity_at)"
                + " VALUES (?, ?, ?, ?)",
            session,
            account,
            Timestamp.from(now.minus(Duration.ofMinutes(2))),
            Timestamp.from(now.minus(Duration.ofMinutes(1))));

        CountDownLatch start = new CountDownLatch(1);
        Future<?> touch =
            pool.submit(() -> {
              start.await();
              return statements.touchSession(session, account, Instant.now());
            });
        Future<?> revoke =
            pool.submit(() -> {
              start.await();
              return statements.revokeSessions(account, "DEACTIVATED", Instant.now());
            });
        start.countDown();
        touch.get(30, TimeUnit.SECONDS);
        revoke.get(30, TimeUnit.SECONDS);

        assertThat(
                jdbc.queryForObject(
                    "SELECT revoked_at IS NOT NULL FROM dms_session WHERE id = ?",
                    Boolean.class,
                    session))
            .as("run %d", run)
            .isTrue();
        assertThat(statements.touchSession(session, account, Instant.now()))
            .as("run %d: a later touch finds nothing to revive", run)
            .isEmpty();
      }
    } finally {
      pool.shutdownNow();
    }
  }
}
