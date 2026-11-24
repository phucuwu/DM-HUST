package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.IdentityStatements;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/** LogoutHandler ends the current session only, at once, and never falsely (US-S1-F02-003). */
@AutoConfigureMockMvc
class LogoutIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired SignInHandler signIn;
  @Autowired DmsJwtCodec codec;
  @MockitoSpyBean IdentityStatements statements;

  @Test
  @Tag("AC-S1-F02-003-04")
  @Tag("AC-S1-F02-003-09")
  @Tag("BR-AUTH-12")
  @Tag("BR-AUTH-13")
  @Tag("BR-AUTH-14")
  @Tag("BR-AUTH-15")
  @Tag("BR-AUTH-23")
  void loggingOutOfOneSessionEndsItAtOnceAndLeavesTheOtherAndTheAccountAlone() throws Exception {
    String email = IdentityFixtures.email("logout");
    UUID account = new IdentityFixtures(jdbc).student(email, PASSWORD);
    SignInHandler.SignedIn a = signIn.signIn(email, PASSWORD);
    SignInHandler.SignedIn b = signIn.signIn(email, PASSWORD);
    Map<String, Object> accountBefore = row("SELECT * FROM user_account WHERE id = ?", account);
    List<String> rolesBefore = roles(account);

    MockHttpServletResponse logout = logout(token(a));
    assertThat(logout.getStatus()).isEqualTo(204);
    List<String> cleared = logout.getHeaders(HttpHeaders.SET_COOKIE);
    assertThat(cleared)
        .anySatisfy(c -> assertThat(c).startsWith(AuthCookies.ACCESS + "=;").contains("Max-Age=0"))
        .anySatisfy(
            c -> assertThat(c).startsWith(AuthCookies.REFRESH + "=;").contains("Max-Age=0"));

    assertThat(me(token(a))).as("A's unexpired access token").isEqualTo(401);
    assertThat(me(token(b))).as("B still works").isEqualTo(200);
    assertThat(row("SELECT * FROM user_account WHERE id = ?", account)).isEqualTo(accountBefore);
    assertThat(roles(account)).isEqualTo(rolesBefore);
    assertThat(
            jdbc.queryForObject(
                "SELECT revocation_reason FROM dms_session WHERE id = ?",
                String.class,
                a.sessionId()))
        .isEqualTo("LOGOUT");
    assertThat(
            jdbc.queryForObject(
                "SELECT bool_and(revoked_at IS NOT NULL OR rotated_at IS NOT NULL)"
                    + " FROM refresh_token WHERE session_id = ?",
                Boolean.class,
                a.sessionId()))
        .as("A's refresh token is dead too")
        .isTrue();
  }

  @Test
  @Tag("AC-S1-F02-003-10")
  @Tag("BR-AUTH-12")
  void whenTheRevocationCannotBeRecordedTheLogoutIsNotReportedAsSuccessful() throws Exception {
    String email = IdentityFixtures.email("logout-fail");
    new IdentityFixtures(jdbc).student(email, PASSWORD);
    SignInHandler.SignedIn session = signIn.signIn(email, PASSWORD);
    doThrow(new DataAccessResourceFailureException("database unavailable"))
        .when(statements)
        .revokeSession(any(), any(), any());

    MockHttpServletResponse response = logout(token(session));

    assertThat(response.getStatus()).isNotEqualTo(204).isGreaterThanOrEqualTo(500);
    assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(response.getContentAsString()).doesNotContain("database unavailable");
    assertThat(
            jdbc.queryForObject(
                "SELECT revoked_at IS NULL FROM dms_session WHERE id = ?",
                Boolean.class,
                session.sessionId()))
        .isTrue();
  }

  @Test
  @Tag("AC-S1-F02-003-11")
  @Tag("BR-AUTH-14")
  @Tag("BR-AUTH-19")
  void anExpiredOrRevokedSessionIsUnauthenticatedAndNeverRestored() throws Exception {
    String email = IdentityFixtures.email("logout-dead");
    new IdentityFixtures(jdbc).student(email, PASSWORD);
    SignInHandler.SignedIn revoked = signIn.signIn(email, PASSWORD);
    SignInHandler.SignedIn idle = signIn.signIn(email, PASSWORD);
    assertThat(logout(token(revoked)).getStatus()).isEqualTo(204);
    jdbc.update(
        "UPDATE dms_session SET last_activity_at = now() - interval '31 minutes' WHERE id = ?",
        idle.sessionId());
    Timestamp idleSince =
        jdbc.queryForObject(
            "SELECT last_activity_at FROM dms_session WHERE id = ?",
            Timestamp.class,
            idle.sessionId());

    for (SignInHandler.SignedIn dead : List.of(revoked, idle)) {
      assertThat(logout(token(dead)).getStatus()).isEqualTo(401);
      assertThat(me(token(dead))).isEqualTo(401);
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT last_activity_at FROM dms_session WHERE id = ?",
                Timestamp.class,
                idle.sessionId()))
        .as("not revived")
        .isEqualTo(idleSince);
  }

  private String token(SignInHandler.SignedIn session) {
    return codec.encode(session.accountId(), session.sessionId());
  }

  private MockHttpServletResponse logout(String token) throws Exception {
    return mvc.perform(
            post("/api/auth/logout").with(csrf()).cookie(new Cookie(AuthCookies.ACCESS, token)))
        .andReturn()
        .getResponse();
  }

  private int me(String token) throws Exception {
    return mvc.perform(get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, token)))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private Map<String, Object> row(String sql, UUID id) {
    return jdbc.queryForMap(sql, id);
  }

  private List<String> roles(UUID account) {
    return jdbc.queryForList(
        "SELECT role_code FROM account_role WHERE account_id = ? ORDER BY role_code",
        String.class,
        account);
  }
}
