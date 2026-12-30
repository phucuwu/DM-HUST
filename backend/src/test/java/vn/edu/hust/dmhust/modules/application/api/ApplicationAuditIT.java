package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T048: each successful student command leaves one audit entry (AC-S2-F13-009-03). */
class ApplicationAuditIT extends ApplicationWebIT {

  private String auditField(String event, UUID target, String column) {
    return scalar(
        "SELECT " + column + "::text FROM audit_event WHERE event_type = ? AND target_id = ?",
        event,
        target.toString());
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void submitEditAndWithdrawAreAuditedWithOldAndNewValues() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    edit(student, id, editJson(1, STAY_START.plusDays(1), STAY_END));
    withdraw(student, id, 2, "Đã có chỗ ở");

    assertThat(audit("APPLICATION_SUBMITTED", id)).isEqualTo(1);
    assertThat(audit("APPLICATION_EDITED", id)).isEqualTo(1);
    assertThat(audit("APPLICATION_WITHDRAWN", id)).isEqualTo(1);
    assertThat(auditField("APPLICATION_SUBMITTED", id, "actor_account_id"))
        .isEqualTo(student.id().toString());
    assertThat(auditField("APPLICATION_EDITED", id, "old_values")).contains("\"revision\": 1");
    assertThat(auditField("APPLICATION_EDITED", id, "new_values")).contains("\"revision\": 2");
    assertThat(auditField("APPLICATION_WITHDRAWN", id, "new_values")).contains("WITHDRAWN");
    for (String event :
        new String[] {"APPLICATION_SUBMITTED", "APPLICATION_EDITED", "APPLICATION_WITHDRAWN"}) {
      assertThat(auditField(event, id, "domain")).as(event).isEqualTo("APPLICATION");
      assertThat(auditField(event, id, "actor_role")).as(event).isEqualTo("STUDENT");
    }
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void aRefusedCommandWritesNoBusinessRow() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    UUID id = submitted(student, intake).id();
    long audits =
        count("SELECT count(*) FROM audit_event WHERE actor_account_id = ?", student.id());
    long revisions =
        count("SELECT count(*) FROM application_revision WHERE application_id = ?", id);

    submit(student, submitJson(intake));
    edit(student, id, editJson(9, STAY_START, STAY_END));
    withdraw(student, id, 9, null);

    assertThat(applications(student.id())).isEqualTo(1);
    assertThat(count("SELECT count(*) FROM application_revision WHERE application_id = ?", id))
        .isEqualTo(revisions);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE actor_account_id = ?"
                    + " AND outcome <> 'REJECTED'",
                student.id()))
        .isEqualTo(audits);
  }
}
