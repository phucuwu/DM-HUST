package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * AC-S2-F12-012-02 for the recovery writes of slices S2 and S3: each successful step is audited
 * once with its actor, target and new values, and no link secret, temporary password or new
 * password reaches an audit row, a log line or a response.
 */
@ExtendWith(OutputCaptureExtension.class)
class RecoveryAuditIT extends RecoveryIT {

  @Test
  @Tag("AC-S2-F12-012-02")
  void aPasswordResetIsAuditedAtEachStepWithoutItsLinkOrNewPassword(CapturedOutput output)
      throws Exception {
    UUID owner = sessions.student("audit-reset").accountId();

    MockHttpServletResponse requested = requestReset(emailOf(owner));
    String token = mail.lastToken("RESET", emailOf(owner));
    MockHttpServletResponse completed = completeReset(token, NEW_PASSWORD);
    assertThat(completed.getStatus()).isEqualTo(204);

    Map<String, Object> issued = entry("PASSWORD_RESET_LINK_ISSUED", owner);
    assertThat(issued.get("actor_type")).isEqualTo("SYSTEM");
    assertThat(issued.get("actor_account_id")).isNull();
    assertThat((String) issued.get("new")).contains("linkExpiresAt");
    Map<String, Object> done = entry("PASSWORD_RESET_COMPLETED", owner);
    assertThat(done.get("actor_type")).isEqualTo("USER");
    assertThat(done.get("actor_account_id")).isEqualTo(owner);
    assertThat((String) done.get("new")).contains("sessionsRevoked");

    assertNoSecret(owner, output, List.of(requested, completed), token, NEW_PASSWORD);
  }

  @Test
  @Tag("AC-S2-F12-012-02")
  void aTemporaryPasswordReplacementIsAuditedWithoutItsLinkOrPasswords(CapturedOutput output)
      throws Exception {
    UUID owner = sessions.student("audit-replace").accountId();
    String first = withTemporaryPassword(owner);
    at(Duration.ofSeconds(30));

    MockHttpServletResponse requested = requestReplacement(emailOf(owner));
    String token = mail.lastToken("CONFIRM", emailOf(owner));
    MockHttpServletResponse confirmed = confirm(token);
    assertThat(confirmed.getStatus()).isEqualTo(202);
    String replacement = mail.sent().get(mail.sent().size() - 1).temporaryPassword();
    assertThat(replacement).isNotEqualTo(first);

    Map<String, Object> asked = entry("TEMPORARY_PASSWORD_REPLACEMENT_REQUESTED", owner);
    assertThat(asked.get("actor_type")).isEqualTo("SYSTEM");
    assertThat((String) asked.get("new")).contains("linkExpiresAt");
    Map<String, Object> replaced = entry("TEMPORARY_PASSWORD_REPLACED", owner);
    assertThat(replaced.get("actor_account_id")).isEqualTo(owner);
    assertThat((String) replaced.get("new")).contains("expiresAt");

    // The administrator's one-time display of the first password is the allowed exception; it is
    // not among the responses scanned here.
    assertNoSecret(owner, output, List.of(requested, confirmed), token, first, replacement);
  }

  /** The one SUCCESS entry of {@code event} for {@code owner}. */
  private Map<String, Object> entry(String event, UUID owner) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT actor_type, actor_account_id, outcome, old_values::text AS old,"
                + " new_values::text AS new FROM audit_event"
                + " WHERE event_type = ? AND target_id = ?",
            event,
            owner.toString());
    assertThat(rows).as(event).hasSize(1);
    assertThat(rows.get(0).get("outcome")).isEqualTo("SUCCESS");
    return rows.get(0);
  }

  private void assertNoSecret(
      UUID owner, CapturedOutput output, List<MockHttpServletResponse> responses, String... secrets)
      throws Exception {
    String audit =
        String.join(
            "\n",
            jdbc.queryForList(
                "SELECT coalesce(old_values::text, '') || ' ' || coalesce(new_values::text, '')"
                    + " || ' ' || coalesce(reason, '') FROM audit_event WHERE target_id = ?",
                String.class,
                owner.toString()));
    for (String secret : secrets) {
      assertThat(audit).as("audit").doesNotContain(secret);
      assertThat(output.getAll()).as("logs").doesNotContain(secret);
      for (MockHttpServletResponse response : responses) {
        assertThat(response.getContentAsString()).as("response").doesNotContain(secret);
        assertThat(
                String.valueOf(
                    response.getHeaderNames().stream().map(response::getHeader).toList()))
            .as("response headers")
            .doesNotContain(secret);
      }
    }
  }
}
