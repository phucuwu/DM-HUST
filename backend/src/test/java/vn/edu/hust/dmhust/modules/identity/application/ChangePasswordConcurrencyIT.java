package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * AC-S1-F02-012-01 (research B11): a password change cannot leave behind a live session opened with
 * the old password, nor one revived by a concurrent touch.
 */
@AutoConfigureMockMvc
class ChangePasswordConcurrencyIT extends PostgresIT {

  private static final int RUNS = 50;
  private static final String OLD = "the old passphrase";
  private static final String NEW = "a brand new passphrase";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired SessionWriteRepository statements;

  @Test
  @Tag("AC-S1-F02-012-01")
  void aChangeRacingASignInWithTheOldPasswordLeavesNoLiveOldSession() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < RUNS; run++) {
        String email = IdentityFixtures.email("change-race");
        UUID account = new IdentityFixtures(jdbc).student(email, OLD);
        SignedInResult current = signIn.signIn(email, OLD);

        Object[] results =
            together(
                pool,
                () -> change(current),
                () -> {
                  try {
                    return signIn.signIn(email, OLD);
                  } catch (DomainException e) {
                    return IdentityErrorCode.valueOf(e.code());
                  }
                });

        assertThat(results[0]).as("run %d: change", run).isEqualTo(204);
        assertThat(liveSessionsExcept(account, current.sessionId()))
            .as("run %d: a session opened with the old password must not survive", run)
            .isZero();
      }
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S1-F02-012-01")
  void aChangeRacingATouchOnAnotherSessionAlwaysEndsItRevoked() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < RUNS; run++) {
        String email = IdentityFixtures.email("change-touch");
        UUID account = new IdentityFixtures(jdbc).student(email, OLD);
        SignedInResult current = signIn.signIn(email, OLD);
        SignedInResult other = signIn.signIn(email, OLD);

        together(
            pool,
            () -> change(current),
            () -> statements.touchSession(other.sessionId(), account, Instant.now()));

        assertThat(
                jdbc.queryForObject(
                    "SELECT revoked_at IS NOT NULL FROM dms_session WHERE id = ?",
                    Boolean.class,
                    other.sessionId()))
            .as("run %d", run)
            .isTrue();
      }
    } finally {
      pool.shutdownNow();
    }
  }

  private int change(SignedInResult session) throws Exception {
    return mvc.perform(
            post("/api/me/password")
                .with(csrf())
                .cookie(
                    new Cookie(
                        AuthCookies.ACCESS, codec.encode(session.accountId(), session.sessionId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(Map.of("currentPassword", OLD, "newPassword", NEW))))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private long liveSessionsExcept(UUID account, UUID keep) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM dms_session WHERE account_id = ? AND id <> ? AND revoked_at IS NULL",
        Long.class,
        account,
        keep);
  }

  static Object[] together(ExecutorService pool, Callable<?> first, Callable<?> second)
      throws Exception {
    CountDownLatch start = new CountDownLatch(1);
    Future<?> a =
        pool.submit(() -> {
          start.await();
          return first.call();
        });
    Future<?> b =
        pool.submit(() -> {
          start.await();
          return second.call();
        });
    start.countDown();
    return new Object[] {a.get(60, TimeUnit.SECONDS), b.get(60, TimeUnit.SECONDS)};
  }
}
