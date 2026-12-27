package vn.edu.hust.dmhust.modules.application.application.intake;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import vn.edu.hust.dmhust.modules.application.support.IntakeWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T018: every intake write leaves one audit row; a refused one leaves nothing. */
class IntakeAuditIT extends IntakeWebIT {

  private Map<String, Object> row(String eventType, UUID target) {
    return jdbc.queryForMap(
        "SELECT actor_account_id, occurred_at, target_type, domain, actor_role, old_values::text AS old,"
            + " new_values::text AS new FROM audit_event"
            + " WHERE event_type = ? AND target_id = ?",
        eventType,
        target.toString());
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void createEditPublishAndCancelEachLeaveOneAuditRow() {
    int year = freshYear();
    UUID id = draftIntake(year);
    Response edited =
        asStaff(
            HttpMethod.PATCH,
            "/api/intakes/" + id,
            withVersion(draftJson(year, "Đợt đổi tên", null), intakeVersion(id)));
    assertThat(edited.status()).isEqualTo(200);
    assertThat(publish(id, intakeVersion(id)).status()).isEqualTo(200);
    assertThat(cancel(id, intakeVersion(id)).status()).isEqualTo(200);

    for (String event :
        new String[] {"INTAKE_CREATED", "INTAKE_UPDATED", "INTAKE_PUBLISHED", "INTAKE_CANCELLED"}) {
      assertThat(audit(event, id)).as(event).isEqualTo(1);
      Map<String, Object> row = row(event, id);
      assertThat(row.get("actor_account_id"))
          .isEqualTo(HousingPrincipals.ACCOMMODATION_STAFF.accountId());
      assertThat(row.get("target_type")).isEqualTo("INTAKE");
      assertThat(row.get("domain")).isEqualTo("APPLICATION");
      assertThat(row.get("actor_role")).isEqualTo("ACCOMMODATION_STAFF");
      assertThat(row.get("occurred_at")).isNotNull();
    }
    Map<String, Object> update = row("INTAKE_UPDATED", id);
    assertThat((String) update.get("old")).contains("Đợt " + year).doesNotContain("opensAt");
    assertThat((String) update.get("new")).contains("Đợt đổi tên");
    assertThat((String) row("INTAKE_PUBLISHED", id).get("new")).contains("PUBLISHED");
    assertThat((String) row("INTAKE_CANCELLED", id).get("old")).contains("PUBLISHED");
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void aRefusedPublishChangesNothingAndIsNotAudited() {
    Response draft =
        createIntake(
            "{\"name\":\"Đợt thiếu\",\"opensAt\":\"" + vn(freshYear(), "06-01T08:00:00") + "\"}");
    UUID id = draft.id();

    assertThat(publish(id, draft.version()).errorCode()).isEqualTo("INTAKE_INCOMPLETE");

    assertThat(audit("INTAKE_PUBLISHED", id)).isZero();
    assertThat(scalar("SELECT published_at::text FROM intake WHERE id = ?", id)).isNull();
    assertThat(intakeVersion(id)).isEqualTo(draft.version());
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void anEditThatChangesNothingIsNotAudited() {
    int year = freshYear();
    UUID id = draftIntake(year);

    Response same =
        asStaff(
            HttpMethod.PATCH,
            "/api/intakes/" + id,
            withVersion(draftJson(year, "Đợt " + year, null), intakeVersion(id)));

    assertThat(same.status()).isEqualTo(200);
    assertThat(same.body().get("message").asText()).isEqualTo("No change");
    assertThat(audit("INTAKE_UPDATED", id)).isZero();
  }
}
