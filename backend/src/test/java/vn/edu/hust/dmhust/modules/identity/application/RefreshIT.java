package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RefreshCredentialHandler;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/** Refresh-token rotation and reuse detection (AC-S1-F02-003-05; research SD-03). */
@AutoConfigureMockMvc
class RefreshIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired SignInHandler signIn;
  @Autowired RefreshCredentialHandler refreshCredential;
  @Autowired DmsJwtCodec codec;

  @Test
  @Tag("AC-S1-F02-003-05")
  void aRotatedTokenPresentedAgainRevokesTheWholeSession() throws Exception {
    SignInHandler.SignedIn session = newSession("refresh-reuse");

    MockHttpServletResponse first = refresh(session.refreshToken(), null);
    assertThat(first.getStatus()).isEqualTo(204);
    String second = cookieValue(first, AuthCookies.REFRESH);
    assertThat(second).isNotBlank().isNotEqualTo(session.refreshToken());
    assertThat(cookieValue(first, AuthCookies.ACCESS)).isNotBlank();

    MockHttpServletResponse reuse = refresh(session.refreshToken(), null);
    assertThat(reuse.getStatus()).isEqualTo(401);
    assertThat(reuse.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(reason(session.sessionId())).isEqualTo("REFRESH_REUSE");
    assertThat(refresh(second, null).getStatus()).as("the newer token dies too").isEqualTo(401);
  }

  @Test
  @Tag("AC-S1-F02-003-05")
  void aRevokedIdleOrInactiveSessionIsRefusedAndNothingIsIssued() throws Exception {
    SignInHandler.SignedIn revoked = newSession("refresh-revoked");
    jdbc.update(
        "UPDATE dms_session SET revoked_at = now(), revocation_reason = 'LOGOUT' WHERE id = ?",
        revoked.sessionId());
    SignInHandler.SignedIn idle = newSession("refresh-idle");
    jdbc.update(
        "UPDATE dms_session SET last_activity_at = now() - interval '31 minutes' WHERE id = ?",
        idle.sessionId());
    SignInHandler.SignedIn inactive = newSession("refresh-inactive");
    new IdentityFixtures(jdbc).deactivate(inactive.accountId());

    for (SignInHandler.SignedIn dead : List.of(revoked, idle, inactive)) {
      MockHttpServletResponse response = refresh(dead.refreshToken(), null);
      assertThat(response.getStatus()).isEqualTo(401);
      assertThat(response.getContentAsString()).contains("\"code\":\"AUTH_REQUIRED\"");
      assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM refresh_token WHERE session_id = ?",
                  Long.class,
                  dead.sessionId()))
          .as("no new token")
          .isEqualTo(1);
    }
    assertThat(refresh(null, null).getStatus()).isEqualTo(401);
    assertThat(refresh("unknown-token", null).getStatus()).isEqualTo(401);
  }

  @Test
  @Tag("AC-S1-F02-003-05")
  void ofTwoParallelRefreshesWithOneTokenAtMostOneSucceeds() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < 20; run++) {
        SignInHandler.SignedIn session = newSession("refresh-parallel");
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
          attempts.add(
              pool.submit(() -> {
                start.await();
                try {
                  refreshCredential.refresh(session.refreshToken());
                  return true;
                } catch (IdentityException e) {
                  return false;
                }
              }));
        }
        start.countDown();
        int successes = 0;
        for (Future<Boolean> attempt : attempts) {
          successes += attempt.get(30, TimeUnit.SECONDS) ? 1 : 0;
        }
        assertThat(successes).as("run %d", run).isLessThanOrEqualTo(1);
        assertThat(
                jdbc.queryForObject(
                    "SELECT count(*) FROM refresh_token WHERE session_id = ? AND rotated_at IS NULL"
                        + " AND revoked_at IS NULL",
                    Long.class,
                    session.sessionId()))
            .as("run %d: at most one usable token", run)
            .isLessThanOrEqualTo(1);
      }
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S1-F02-003-05")
  @Tag("AC-S1-F02-003-02")
  @Tag("BR-AUTH-17")
  void aRefreshIsNotActivityEvenWithAValidAccessCookie() throws Exception {
    SignInHandler.SignedIn session = newSession("refresh-activity");
    jdbc.update(
        "UPDATE dms_session SET last_activity_at = now() - interval '10 minutes' WHERE id = ?",
        session.sessionId());
    Timestamp before = lastActivity(session.sessionId());

    String access = codec.encode(session.accountId(), session.sessionId());
    assertThat(refresh(session.refreshToken(), access).getStatus()).isEqualTo(204);

    assertThat(lastActivity(session.sessionId())).isEqualTo(before);
  }

  // helpers ---------------------------------------------------------------------------------------

  private SignInHandler.SignedIn newSession(String prefix) {
    String email = IdentityFixtures.email(prefix);
    new IdentityFixtures(jdbc).student(email, PASSWORD);
    return signIn.signIn(email, PASSWORD);
  }

  private MockHttpServletResponse refresh(String refreshToken, String accessToken)
      throws Exception {
    var request = post("/api/auth/refresh").with(csrf());
    if (refreshToken != null) {
      request.cookie(new Cookie(AuthCookies.REFRESH, refreshToken));
    }
    if (accessToken != null) {
      request.cookie(new Cookie(AuthCookies.ACCESS, accessToken));
    }
    return mvc.perform(request).andReturn().getResponse();
  }

  private static String cookieValue(MockHttpServletResponse response, String name) {
    return response.getHeaders(HttpHeaders.SET_COOKIE).stream()
        .filter(c -> c.startsWith(name + "="))
        .map(c -> c.substring(name.length() + 1, c.indexOf(';')))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no " + name));
  }

  private String reason(UUID session) {
    return jdbc.queryForObject(
        "SELECT revocation_reason FROM dms_session WHERE id = ?", String.class, session);
  }

  private Timestamp lastActivity(UUID session) {
    return jdbc.queryForObject(
        "SELECT last_activity_at FROM dms_session WHERE id = ?", Timestamp.class, session);
  }
}
