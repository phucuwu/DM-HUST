package vn.edu.hust.dmhust.modules.application.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.application.application.review.ManageReviewHandler;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T062: applications left unreviewed at the review deadline are rejected. */
class ReviewDeadlineJobIT extends ApplicationWebIT {

  @Autowired ManageReviewHandler reviews;

  private void runJob() {
    while (reviews.rejectOverdue(100) == 100) {
      // drain
    }
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  void unreviewedApplicationsAreRejectedAtTheDeadlineAndOthersAreKept() {
    UUID intake = openIntake();
    UUID other = openIntake();
    Response submitted = submitted(eligibleStudent(), intake);
    Student editor = eligibleStudent();
    Response underReview = submitted(editor, intake);
    approve(underReview.id(), 1, 0, 0);
    edit(editor, underReview.id(), editJson(2, STAY_START, STAY_END));
    Response approved = submitted(eligibleStudent(), intake);
    approve(approved.id(), 1, 0, 0);
    Response rejected = submitted(eligibleStudent(), intake);
    reject(rejected.id(), 1, "Thiếu giấy tờ");
    Student leaver = eligibleStudent();
    Response withdrawn = submitted(leaver, intake);
    withdraw(leaver, withdrawn.id(), 1, null);
    Response elsewhere = submitted(eligibleStudent(), other);
    assertThat(status(underReview.id())).isEqualTo("UNDER_REVIEW");

    java.time.Instant deadline = NOW.minusSeconds(3_600);
    closeWindow(intake, deadline.minusSeconds(7 * 86_400), deadline);
    runJob();

    for (UUID id : new UUID[] {submitted.id(), underReview.id()}) {
      assertThat(status(id)).isEqualTo("REJECTED");
      var row =
          jdbc.queryForMap(
              "SELECT reason, decided_by, decided_at, appeal_open_until FROM application_review"
                  + " WHERE application_id = ? ORDER BY application_revision DESC LIMIT 1",
              id);
      assertThat(row.get("reason")).isEqualTo("Quá hạn xét duyệt");
      assertThat(row.get("decided_by")).isNull();
      assertThat(((java.sql.Timestamp) row.get("decided_at")).toInstant()).isEqualTo(deadline);
      assertThat(((java.sql.Timestamp) row.get("appeal_open_until")).toInstant())
          .isEqualTo(java.time.Instant.parse("2026-11-28T17:00:00Z"));
    }
    assertThat(status(approved.id())).isEqualTo("APPROVED");
    assertThat(status(rejected.id())).isEqualTo("REJECTED");
    assertThat(reviews(rejected.id())).isEqualTo(1);
    assertThat(status(withdrawn.id())).isEqualTo("WITHDRAWN");
    assertThat(status(elsewhere.id())).isEqualTo("SUBMITTED");

    long rows = count("SELECT count(*) FROM application_review");
    runJob();
    assertThat(count("SELECT count(*) FROM application_review")).isEqualTo(rows);
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  void theAutomaticRejectionCanBeAppealed() {
    UUID intake = openIntake();
    Student student = eligibleStudent();
    Response s = submitted(student, intake);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
    runJob();

    Response appeal = fileAppeal(student, s.id(), "Tôi chưa được xét");
    assertThat(appeal.status()).isEqualTo(201);
    assertThat(appeal.data().get("appeal").get("status").asText()).isEqualTo("PENDING");
  }
}
