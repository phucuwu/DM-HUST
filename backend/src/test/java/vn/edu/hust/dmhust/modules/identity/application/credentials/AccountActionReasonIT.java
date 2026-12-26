package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F12 T047: deactivation, reactivation and an administrator reset need a reason, checked before
 * anything changes, and the reason is on the audit entry (003-01, 012-02).
 */
class AccountActionReasonIT extends CredentialsIT {

  @Test
  @Tag("AC-S2-F12-003-01")
  void eachActionWithoutAValidReasonIsRefusedBeforeAnythingChanges() throws Exception {
    clock.set(Instant.now());
    Session admin = sessions.staff("reason-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.student("reason-target");
    String hash = hashOf(target.accountId());

    for (String action : List.of("deactivate", "reactivate", "password-reset")) {
      for (Object reason : new Object[] {null, "   ", "x".repeat(501)}) {
        MockHttpServletResponse response = action(admin, target.accountId(), action, reason);
        assertThat(response.getStatus()).as("%s %s", action, reason).isEqualTo(400);
        assertThat(error(response).get("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(error(response).get("details").toString())
            .contains(reason != null && reason.toString().length() > 500 ? "TOO_LONG" : "REQUIRED");
      }
    }
    assertThat(isActive(target.accountId())).isTrue();
    assertThat(hashOf(target.accountId())).isEqualTo(hash);
    assertThat(audits(target.accountId())).isZero();
  }

  @Test
  @Tag("AC-S2-F12-003-01")
  @Tag("AC-S2-F12-012-02")
  void withAReasonEachActionProceedsAndTheAuditEntryCarriesIt() throws Exception {
    clock.set(Instant.now());
    Session admin = sessions.staff("reason-ok-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    UUID target = sessions.student("reason-ok-target").accountId();

    assertThat(action(admin, target, "deactivate", "Graduated in 2026").getStatus()).isEqualTo(200);
    assertThat(isActive(target)).isFalse();
    assertThat(action(admin, target, "reactivate", "Returned for a master's degree").getStatus())
        .isEqualTo(200);
    assertThat(isActive(target)).isTrue();
    assertThat(action(admin, target, "password-reset", "Forgot the password").getStatus())
        .isEqualTo(200);

    assertThat(reasonOf("ACCOUNT_DEACTIVATED", target)).isEqualTo("Graduated in 2026");
    assertThat(reasonOf("ACCOUNT_REACTIVATED", target)).isEqualTo("Returned for a master's degree");
    assertThat(reasonOf("PASSWORD_RESET", target)).isEqualTo("Forgot the password");
    // AC-S2-F12-012-02: each entry names its actor and the previous and new state.
    for (String event : new String[] {"ACCOUNT_DEACTIVATED", "ACCOUNT_REACTIVATED"}) {
      java.util.Map<String, Object> row =
          jdbc.queryForMap(
              "SELECT actor_account_id, occurred_at, old_values::text AS old,"
                  + " new_values::text AS new FROM audit_event"
                  + " WHERE event_type = ? AND target_id = ?",
              event,
              target.toString());
      assertThat(row.get("actor_account_id")).as(event).isEqualTo(admin.accountId());
      assertThat(row.get("occurred_at")).as(event).isNotNull();
      boolean deactivated = event.equals("ACCOUNT_DEACTIVATED");
      assertThat((String) row.get("old")).as(event).contains("\"active\": " + deactivated);
      assertThat((String) row.get("new")).as(event).contains("\"active\": " + !deactivated);
    }
  }

  private boolean isActive(UUID account) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT is_active FROM user_account WHERE id = ?", Boolean.class, account));
  }

  private long audits(UUID target) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE target_id = ?", Long.class, target.toString());
  }

  private String reasonOf(String event, UUID target) {
    return jdbc.queryForObject(
        "SELECT reason FROM audit_event WHERE event_type = ? AND target_id = ?"
            + " AND outcome = 'SUCCESS'",
        String.class,
        event,
        target.toString());
  }
}
