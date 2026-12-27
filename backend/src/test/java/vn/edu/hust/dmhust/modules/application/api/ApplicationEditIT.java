package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T043: a student edits an application (US-S2-F13-004). */
class ApplicationEditIT extends ApplicationWebIT {

  private static final LocalDate FEB_1 = LocalDate.of(2027, 2, 1);

  @Test
  @Tag("AC-S2-F13-004-01")
  void anEditKeepsTheSubmissionTimeAndMovesTheApplicationTime() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    Timestamp earlier = Timestamp.from(NOW.minusSeconds(3_600));
    jdbc.update(
        "UPDATE accommodation_application SET submitted_at = ?, application_time = ? WHERE id = ?",
        earlier,
        earlier,
        id);

    Response r = edit(student, id, editJson(1, FEB_1, STAY_END));

    assertThat(r.status()).isEqualTo(200);
    assertThat(r.data().get("revision").asLong()).isEqualTo(2);
    assertThat(r.data().get("submittedAt").asText()).isEqualTo(earlier.toInstant().toString());
    assertThat(r.data().get("applicationTime").asText()).isEqualTo(NOW.toString());
    assertThat(r.data().get("stayStart").asText()).isEqualTo(FEB_1.toString());
    assertThat(r.data().get("claimsDisability").asBoolean()).isTrue();
    assertThat(count("SELECT count(*) FROM application_revision WHERE application_id = ?", id))
        .as("the earlier content is kept")
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F13-004-01")
  void anEditPassesTheSubmissionChecksExceptAgainstItself() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();

    assertThat(edit(student, id, editJson(1, STAY_START, STAY_END)).status())
        .as("its own active application is not a duplicate")
        .isEqualTo(200);
    Response outside = edit(student, id, editJson(2, STAY_START.minusDays(1), STAY_END));
    assertThat(outside.errorCode()).isEqualTo("STAY_OUTSIDE_INTAKE");

    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?",
        student.id());
    assertThat(edit(student, id, editJson(2, FEB_1, STAY_END)).errorCode())
        .isEqualTo("STUDENT_NOT_ELIGIBLE");
    assertThat(read(student, id).data().get("revision").asLong()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F13-004-02")
  void anEditedApprovalGoesBackToReview() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    setStatus(id, "APPROVED");

    Response r = edit(student, id, editJson(1, FEB_1, STAY_END));

    assertThat(r.data().get("status").asText()).isEqualTo("UNDER_REVIEW");
  }

  @Test
  @Tag("AC-S2-F13-004-01")
  void aStaleRevisionIsRefusedAndChangesNothing() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    edit(student, id, editJson(1, FEB_1, STAY_END));

    Response stale = edit(student, id, editJson(1, STAY_START, STAY_END));

    assertThat(stale.status()).isEqualTo(409);
    assertThat(stale.errorCode()).isEqualTo("APPLICATION_REVISION_CHANGED");
    assertThat(read(student, id).data().get("stayStart").asText()).isEqualTo(FEB_1.toString());
  }

  /** The allocation part of 004-03 with a real claim is in AllocationClaimIT. */
  @Test
  @Tag("AC-S2-F13-004-03")
  void anEditAfterClosureOrAllocationIsRefused() {
    Student student = eligibleStudent();
    UUID intake = openIntake();
    UUID id = submitted(student, intake).id();

    jdbc.update(
        "UPDATE intake SET closes_at = ? WHERE id = ?",
        Timestamp.from(NOW.minusSeconds(1)),
        intake);
    assertThat(edit(student, id, editJson(1, FEB_1, STAY_END)).errorCode())
        .isEqualTo("INTAKE_NOT_OPEN");

    setStatus(id, "APPROVED");
    jdbc.update("UPDATE accommodation_application SET allocated_at = now() WHERE id = ?", id);
    assertThat(edit(student, id, editJson(1, FEB_1, STAY_END)).errorCode())
        .isEqualTo("APPLICATION_ALLOCATED");
    assertThat(read(student, id).data().get("revision").asLong()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-002-08")
  void anEditNeedsAFileForEachCategoryItClaims() {
    Student student = studentWithoutFiles();
    addFile(student.id(), "hardship", NOW.minusSeconds(60));
    UUID id = submitted(student, openIntake()).id();

    Response r = edit(student, id, editJson(1, FEB_1, STAY_END));

    assertThat(r.status()).isEqualTo(409);
    assertThat(r.errorCode()).isEqualTo("EVIDENCE_REQUIRED");
    assertThat(read(student, id).data().get("revision").asLong()).isEqualTo(1);
    assertThat(count("SELECT count(*) FROM application_revision WHERE application_id = ?", id))
        .isEqualTo(1);

    addFile(student.id(), "disability", NOW.minusSeconds(10));
    assertThat(edit(student, id, editJson(1, FEB_1, STAY_END)).status()).isEqualTo(200);
  }
}
