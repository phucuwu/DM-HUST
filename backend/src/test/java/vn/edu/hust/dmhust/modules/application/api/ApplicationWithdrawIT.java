package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T044: withdrawal and reapplication (US-S2-F13-004). */
class ApplicationWithdrawIT extends ApplicationWebIT {

  @Test
  @Tag("AC-S2-F13-004-04")
  void aStudentWithdrawsWithOrWithoutAReason() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    UUID withReason = submitted(student, intake).id();

    Response r = withdraw(student, withReason, 1, "Đã có chỗ ở");

    assertThat(r.status()).isEqualTo(200);
    assertThat(r.data().get("status").asText()).isEqualTo("WITHDRAWN");
    assertThat(r.data().get("withdrawalReason").asText()).isEqualTo("Đã có chỗ ở");
    assertThat(r.data().get("withdrawnAt").asText()).isEqualTo(NOW.toString());
    assertThat(r.data().get("revision").asLong()).isEqualTo(2);

    UUID without = submitted(student, intake).id();
    Response bare = withdraw(student, without, 1, null);
    assertThat(bare.data().get("status").asText()).isEqualTo("WITHDRAWN");
    assertThat(bare.data().get("withdrawalReason").isNull()).isTrue();
    assertThat(applications(student.id())).as("history is kept").isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F13-004-04")
  void anApprovalCanBeWithdrawnAfterTheWindowClosed() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    UUID id = submitted(student, intake).id();
    setStatus(id, "APPROVED");
    jdbc.update(
        "UPDATE intake SET closes_at = ? WHERE id = ?",
        Timestamp.from(NOW.minusSeconds(1)),
        intake);

    assertThat(withdraw(student, id, 1, null).data().get("status").asText()).isEqualTo("WITHDRAWN");
  }

  @Test
  @Tag("AC-S2-F13-004-04")
  void aFinalApplicationCannotBeWithdrawnAgain() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    withdraw(student, id, 1, null);

    Response again = withdraw(student, id, 2, null);

    assertThat(again.status()).isEqualTo(409);
    assertThat(again.errorCode()).isEqualTo("APPLICATION_STATE_CONFLICT");
    assertThat(withdraw(student, id, 1, null).errorCode())
        .isEqualTo("APPLICATION_REVISION_CHANGED");
  }

  @Test
  @Tag("AC-S2-F13-004-06")
  void aWithdrawnStudentReappliesAsANewApplication() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    Response first = submitted(student, intake);
    withdraw(student, first.id(), 1, null);

    Response second = submit(student, submitJson(intake));

    assertThat(second.status()).isEqualTo(201);
    assertThat(second.id()).isNotEqualTo(first.id());
    assertThat(second.data().get("reference").asText())
        .isNotEqualTo(first.data().get("reference").asText());
    assertThat(second.data().get("status").asText()).isEqualTo("SUBMITTED");
    assertThat(second.data().get("revision").asLong()).isEqualTo(1);
    assertThat(read(student, first.id()).data().get("status").asText()).isEqualTo("WITHDRAWN");
  }

  /** The domain part of 004-05; the AC waits for the claim (S5). */
  @Test
  void anAllocatedApplicationCannotBeWithdrawn() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    setStatus(id, "APPROVED");
    jdbc.update("UPDATE accommodation_application SET allocated_at = now() WHERE id = ?", id);

    assertThat(withdraw(student, id, 1, null).errorCode()).isEqualTo("APPLICATION_ALLOCATED");
  }
}
