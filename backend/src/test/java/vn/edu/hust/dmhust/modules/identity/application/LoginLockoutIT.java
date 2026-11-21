package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * DEC BQ-27d through {@code POST /api/auth/login} on the real schema, with the application clock
 * moved by the test (AC-S1-F02-011-04; research B4).
 */
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class LoginLockoutIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";
  private static final String WRONG = "not the passphrase";
  private static final Instant T0 = Instant.parse("2026-11-21T09:00:00Z");

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired ObjectMapper json;

  private String email;
  private UUID account;

  @BeforeEach
  void aStudent() {
    clock.set(T0);
    email = IdentityFixtures.email("lockout");
    account = new IdentityFixtures(jdbc).student(email, PASSWORD);
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void afterFiveFailuresEvenTheRightPasswordIsRefusedForFifteenMinutes() throws Exception {
    for (int i = 0; i < 4; i++) {
      assertThat(login(email, WRONG).getStatus()).isEqualTo(401);
      clock.advance(Duration.ofSeconds(10));
    }
    Instant fifth = clock.instant();
    MockHttpServletResponse wrong = login(email, WRONG);
    assertThat(lockedUntil()).isEqualTo(fifth.plus(Duration.ofMinutes(15)));

    clock.set(fifth.plus(Duration.ofMinutes(14)).plusSeconds(59));
    MockHttpServletResponse refused = login(email, PASSWORD);
    assertThat(refused.getStatus()).isEqualTo(401);
    assertThat(refused.getContentAsString())
        .as("the same generic answer as a wrong password")
        .isEqualTo(wrong.getContentAsString());
    assertThat(liveSessions()).isZero();

    clock.set(fifth.plus(Duration.ofMinutes(15)).plusSeconds(1));
    assertThat(login(email, PASSWORD).getStatus()).isEqualTo(200);
    assertThat(liveSessions()).isEqualTo(1);
    assertThat(failedCount()).isZero();
    assertThat(lockedUntil()).isNull();
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void aSuccessResetsTheCountSoFourMoreFailuresDoNotLock() throws Exception {
    for (int i = 0; i < 4; i++) {
      login(email, WRONG);
    }
    assertThat(failedCount()).isEqualTo(4);
    assertThat(login(email, PASSWORD).getStatus()).isEqualTo(200);
    assertThat(failedCount()).isZero();
    for (int i = 0; i < 4; i++) {
      login(email, WRONG);
    }
    assertThat(lockedUntil()).isNull();
    assertThat(login(email, PASSWORD).getStatus()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F02-011-04")
  void lockingWritesOneLoginLockedAuditRowAndALockedAttemptChangesNothing() throws Exception {
    for (int i = 0; i < 5; i++) {
      login(email, WRONG);
    }
    Instant locked = lockedUntil();
    clock.advance(Duration.ofMinutes(5));
    login(email, WRONG);
    login(email, PASSWORD);

    assertThat(failedCount()).as("not counted while locked").isEqualTo(5);
    assertThat(lockedUntil()).as("not extended").isEqualTo(locked);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE event_type = 'LOGIN_LOCKED'"
                    + " AND target_id = ? AND actor_type = 'SYSTEM' AND outcome = 'SUCCESS'",
                Long.class,
                account.toString()))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F02-011-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-87")
  void theEmailMatchesInAnotherCaseAndWithSurroundingSpaces() throws Exception {
    assertThat(login("  " + email.toUpperCase() + " ", PASSWORD).getStatus()).isEqualTo(200);
  }

  // helpers ---------------------------------------------------------------------------------------

  private MockHttpServletResponse login(String email, String password) throws Exception {
    return mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password))))
        .andReturn()
        .getResponse();
  }

  private Instant lockedUntil() {
    Timestamp t =
        jdbc.queryForObject(
            "SELECT locked_until FROM user_account WHERE id = ?", Timestamp.class, account);
    return t == null ? null : t.toInstant();
  }

  private int failedCount() {
    return jdbc.queryForObject(
        "SELECT failed_login_count FROM user_account WHERE id = ?", Integer.class, account);
  }

  private long liveSessions() {
    return jdbc.queryForObject(
        "SELECT count(*) FROM dms_session WHERE account_id = ? AND revoked_at IS NULL",
        Long.class,
        account);
  }
}
