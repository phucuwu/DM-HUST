package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F12 T047: an administrator reset emails the temporary password after commit; a failed delivery
 * keeps the reset and is recorded without secrets (003-02, 012-02).
 */
@ExtendWith(OutputCaptureExtension.class)
class AdminResetEmailIT extends CredentialsIT {

  @Test
  @Tag("AC-S2-F12-003-02")
  @Tag("BR-AUTH-192")
  void theTemporaryPasswordIsEmailedToTheRegisteredAddressAfterCommit() throws Exception {
    clock.set(Instant.now());
    Session admin = sessions.staff("mail-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    UUID target = sessions.student("mail-target").accountId();
    mail.reset(target);

    MockHttpServletResponse response = action(admin, target, "password-reset", REASON);

    assertThat(response.getStatus()).isEqualTo(200);
    String temporary = data(response).get("temporaryPassword").asText();
    Instant expiresAt = Instant.parse(data(response).get("expiresAt").asText());
    assertThat(mail.sent())
        .containsExactly(
            new RecordingCredentialMail.Sent(emailOf(target), temporary, expiresAt, true));
  }

  @Test
  @Tag("AC-S2-F12-003-02")
  @Tag("AC-S2-F12-012-02")
  @Tag("BR-AUTH-192")
  void aFailedDeliveryKeepsTheResetAndIsRecordedWithoutSecrets(CapturedOutput output)
      throws Exception {
    clock.set(Instant.now());
    Session admin = sessions.staff("mail-fail-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    UUID target = sessions.student("mail-fail-target").accountId();
    String oldHash = hashOf(target);
    mail.reset(target);
    mail.failNext();

    MockHttpServletResponse response = action(admin, target, "password-reset", REASON);

    assertThat(response.getStatus()).isEqualTo(200);
    String temporary = data(response).get("temporaryPassword").asText();
    assertThat(hashOf(target)).isNotEqualTo(oldHash);
    String email = emailOf(target);
    String failure =
        jdbc.queryForObject(
            "SELECT coalesce(new_values::text, '') || coalesce(reason, '') FROM audit_event"
                + " WHERE event_type = 'CREDENTIAL_MAIL_FAILED' AND target_id = ?",
            String.class,
            target.toString());
    assertThat(failure)
        .contains("TEMPORARY_PASSWORD")
        .doesNotContain(temporary)
        .doesNotContain(email);
    String everyAuditRow =
        String.join(
            "\n",
            jdbc.queryForList(
                "SELECT coalesce(new_values::text, '') || coalesce(old_values::text, '')"
                    + " || coalesce(reason, '') FROM audit_event WHERE target_id = ?",
                String.class,
                target.toString()));
    assertThat(everyAuditRow).doesNotContain(temporary);
    assertThat(output.getAll()).doesNotContain(temporary).doesNotContain(email);
  }
}
