package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F12 T053: replacing a temporary password through inbox confirmation (004-01 to 004-06). */
class ReplacementFlowIT extends RecoveryIT {

  @Test
  @Tag("AC-S2-F12-004-01")
  void everyRequestGetsTheSameAnswerAndOnlyAnEligibleAccountGetsALink() throws Exception {
    UUID eligible = sessions.student("repl-eligible").accountId();
    String temporary = withTemporaryPassword(eligible);
    UUID inactive = sessions.student("repl-inactive").accountId();
    withTemporaryPassword(inactive);
    assertThat(action(admin, inactive, "deactivate", REASON).getStatus()).isEqualTo(200);
    UUID noFlow = sessions.student("repl-noflow").accountId();
    at(Duration.ofSeconds(30));

    List<MockHttpServletResponse> answers =
        List.of(
            requestReplacement(emailOf(eligible)),
            requestReplacement("nobody-" + UUID.randomUUID() + "@example.test"),
            requestReplacement(emailOf(inactive)),
            requestReplacement(emailOf(noFlow)));

    for (MockHttpServletResponse answer : answers) {
      assertThat(answer.getStatus()).isEqualTo(202);
      assertThat(answer.getContentAsString()).isEqualTo(answers.get(0).getContentAsString());
    }
    assertThat(mail.links()).hasSize(1);
    assertThat(mail.links().get(0).email()).isEqualTo(emailOf(eligible));
    assertThat(signsIn(eligible, temporary)).as("valid until confirmation").isTrue();
  }

  @Test
  @Tag("AC-S2-F12-004-02")
  void aConfirmationIssuesANewTemporaryPasswordAndEndsThePreviousOne() throws Exception {
    UUID owner = sessions.student("repl-confirm").accountId();
    String old = withTemporaryPassword(owner);
    at(Duration.ofSeconds(30));
    requestReplacement(emailOf(owner));
    String token = mail.lastToken("CONFIRM", emailOf(owner));

    assertThat(confirm(token).getStatus()).isEqualTo(202);

    assertThat(mail.sent()).hasSize(2);
    String fresh = mail.sent().get(1).temporaryPassword();
    assertThat(mail.sent().get(1).expiresAt())
        .isEqualTo(t0.plus(Duration.ofSeconds(30)).plus(Duration.ofHours(1)));
    assertThat(signsIn(owner, old)).isFalse();
    assertThat(signsIn(owner, fresh)).isTrue();
    assertThat(
            jdbc.queryForObject(
                "SELECT must_change_password FROM user_account WHERE id = ?", Boolean.class, owner))
        .isTrue();
    assertThat(confirm(token).getStatus()).as("used once").isEqualTo(409);
  }

  @Test
  @Tag("AC-S2-F12-004-03")
  void theCooldownRunsThirtySecondsFromTheResetEmail() throws Exception {
    UUID owner = sessions.student("repl-cooldown").accountId();
    withTemporaryPassword(owner);

    at(Duration.ofMillis(29_999));
    requestReplacement(emailOf(owner));
    assertThat(mail.links()).as("denied inside the cooldown").isEmpty();

    at(Duration.ofSeconds(30));
    requestReplacement(emailOf(owner));
    assertThat(mail.links()).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F12-004-04")
  void fiveAcceptedRequestsPerRolling24HoursAndTheOldestStopsCountingAtExactly24Hours()
      throws Exception {
    UUID owner = sessions.student("repl-cap").accountId();
    withTemporaryPassword(owner);
    for (int i = 1; i <= 5; i++) {
      at(Duration.ofSeconds(30L * i));
      requestReplacement(emailOf(owner));
    }
    assertThat(mail.links()).hasSize(5);

    at(Duration.ofMinutes(10));
    requestReplacement(emailOf(owner));
    assertThat(mail.links()).as("the sixth is denied").hasSize(5);

    at(Duration.ofSeconds(30).plus(Duration.ofHours(24)));
    requestReplacement(emailOf(owner));
    assertThat(mail.links()).as("the oldest stopped counting").hasSize(6);
  }

  @Test
  @Tag("AC-S2-F12-004-05")
  void aConfirmationOfAnEndedFlowIsRefusedAndChangesNothing() throws Exception {
    UUID expired = sessions.student("repl-expired").accountId();
    withTemporaryPassword(expired);
    at(Duration.ofSeconds(30));
    requestReplacement(emailOf(expired));
    String expiredToken = mail.lastToken("CONFIRM", emailOf(expired));
    String hash = hashOf(expired);
    at(Duration.ofSeconds(30).plus(Duration.ofHours(1)));
    assertThat(confirm(expiredToken).getStatus()).isEqualTo(409);
    assertThat(hashOf(expired)).isEqualTo(hash);

    clock.set(t0.plus(Duration.ofDays(2)));
    Session freshAdmin = sessions.staff("repl-ended-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    UUID resetLater = sessions.student("repl-reset-ends").accountId();
    assertThat(action(freshAdmin, resetLater, "password-reset", REASON).getStatus()).isEqualTo(200);
    clock.set(t0.plus(Duration.ofDays(2)).plusSeconds(30));
    requestReplacement(emailOf(resetLater));
    String endedByReset = mail.lastToken("CONFIRM", emailOf(resetLater));
    requestReset(emailOf(resetLater));
    assertThat(
            completeReset(mail.lastToken("RESET", emailOf(resetLater)), NEW_PASSWORD).getStatus())
        .isEqualTo(204);
    assertThat(confirm(endedByReset).getStatus())
        .as("Forgot password ended the flow")
        .isEqualTo(409);
    assertThat(signsIn(resetLater, NEW_PASSWORD)).isTrue();
  }

  @Test
  @Tag("AC-S2-F12-004-06")
  void oneSourceAddressIsLimitedAcrossAccountsAndStages() throws Exception {
    for (int i = 0; i < 20; i++) {
      MockHttpServletResponse answer =
          i % 2 == 0
              ? requestReplacement("someone-" + i + "@example.test")
              : confirm("not-a-token-" + i);
      assertThat(answer.getStatus()).as("request %d", i).isIn(202, 409);
    }

    MockHttpServletResponse limited = requestReplacement("one-more@example.test");

    assertThat(limited.getStatus()).isEqualTo(429);
    assertThat(limited.getHeader("Retry-After")).isNotBlank();
    assertThat(mail.links()).isEmpty();
  }
}
