package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/** DEC BQ-27b: changing one's own password (US-S1-F02-012; research B11). */
@AutoConfigureMockMvc
class ChangePasswordIT extends PostgresIT {

  private static final String OLD = "the old passphrase";
  private static final String NEW = "a brand new passphrase";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired SignInHandler signIn;
  @Autowired DmsJwtCodec codec;

  @Test
  @Tag("AC-S1-F02-012-01")
  void theNewPasswordWorksTheOtherSessionEndsAndThisOneContinues() throws Exception {
    String email = IdentityFixtures.email("change");
    UUID account = new IdentityFixtures(jdbc).staff(email, OLD, true, RoleCode.FINANCE_STAFF);
    SignInHandler.SignedIn a = signIn.signIn(email, OLD);
    SignInHandler.SignedIn b = signIn.signIn(email, OLD);

    MockHttpServletResponse changed = change(a, OLD, NEW);

    assertThat(changed.getStatus()).isEqualTo(204);
    assertThat(me(b)).as("session B").isEqualTo(401);
    assertThat(me(a)).as("session A, even though the password was temporary").isEqualTo(200);
    assertThat(signIn.signIn(email, NEW).accountId()).isEqualTo(account);
    IdentityException old =
        catchThrowableOfType(IdentityException.class, () -> signIn.signIn(email, OLD));
    assertThat(old.code()).isEqualTo(IdentityErrorCode.AUTH_INVALID_CREDENTIALS);
    assertThat(
            jdbc.queryForObject(
                "SELECT must_change_password FROM user_account WHERE id = ?",
                Boolean.class,
                account))
        .isFalse();
    assertThat(reason(b)).isEqualTo("PASSWORD_CHANGED");
    assertThat(audits(account)).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT new_values::text FROM audit_event WHERE event_type = 'PASSWORD_CHANGED'"
                    + " AND target_id = ?",
                String.class,
                account.toString()))
        .doesNotContain(NEW)
        .doesNotContain(OLD)
        .doesNotContain("argon2");
  }

  @Test
  @Tag("AC-S1-F02-012-02")
  void aWrongCurrentPasswordChangesNothingAndRevokesNothing() throws Exception {
    String email = IdentityFixtures.email("change-wrong");
    UUID account = new IdentityFixtures(jdbc).student(email, OLD);
    SignInHandler.SignedIn a = signIn.signIn(email, OLD);
    SignInHandler.SignedIn b = signIn.signIn(email, OLD);
    String hash = hash(account);

    MockHttpServletResponse response = change(a, "not the old passphrase", NEW);

    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(response.getContentAsString()).contains("\"field\":\"currentPassword\"");
    assertThat(hash(account)).isEqualTo(hash);
    assertThat(me(b)).isEqualTo(200);
    assertThat(audits(account)).isZero();
  }

  @Test
  @Tag("AC-S1-F02-012-03")
  void aNewPasswordBreakingThePolicyChangesNothing() throws Exception {
    String email = IdentityFixtures.email("change-weak");
    UUID account = new IdentityFixtures(jdbc).student(email, OLD);
    SignInHandler.SignedIn a = signIn.signIn(email, OLD);
    SignInHandler.SignedIn b = signIn.signIn(email, OLD);
    String hash = hash(account);

    for (String weak : new String[] {"short", "x".repeat(65), "iloveyou"}) {
      MockHttpServletResponse response = change(a, OLD, weak);
      assertThat(response.getStatus()).as(weak).isEqualTo(400);
      assertThat(response.getContentAsString()).contains("\"field\":\"newPassword\"");
    }
    assertThat(hash(account)).isEqualTo(hash);
    assertThat(me(b)).isEqualTo(200);
  }

  private MockHttpServletResponse change(
      SignInHandler.SignedIn session, String current, String next) throws Exception {
    return mvc.perform(
            post("/api/me/password")
                .with(csrf())
                .cookie(cookie(session))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("currentPassword", current, "newPassword", next))))
        .andReturn()
        .getResponse();
  }

  private int me(SignInHandler.SignedIn session) throws Exception {
    return mvc.perform(get("/api/me").cookie(cookie(session)))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private Cookie cookie(SignInHandler.SignedIn session) {
    return new Cookie(AuthCookies.ACCESS, codec.encode(session.accountId(), session.sessionId()));
  }

  private String hash(UUID account) {
    return jdbc.queryForObject(
        "SELECT password_hash FROM user_account WHERE id = ?", String.class, account);
  }

  private String reason(SignInHandler.SignedIn session) {
    return jdbc.queryForObject(
        "SELECT revocation_reason FROM dms_session WHERE id = ?",
        String.class,
        session.sessionId());
  }

  private long audits(UUID account) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = 'PASSWORD_CHANGED' AND target_id = ?",
        Long.class,
        account.toString());
  }
}
