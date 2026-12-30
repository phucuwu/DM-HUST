package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;

/** S2-F13 T060: staff approve and reject applications. */
class ApplicationReviewIT extends ApplicationWebIT {

  @Test
  @Tag("AC-S2-F13-005-01")
  void approvalRecordsTheScoreAndTheStudentSeesIt() {
    Student student = eligibleStudent();
    Response s = submitted(student, openIntake());

    Response r = approve(s.id(), 1, 0, 1);

    assertThat(r.status()).isEqualTo(200);
    assertThat(r.data().get("status").asText()).isEqualTo("APPROVED");
    assertThat(r.data().get("revision").asLong()).isEqualTo(2);
    var review = r.data().get("reviews").get(0);
    assertThat(review.get("result").asText()).isEqualTo("APPROVED");
    assertThat(review.get("revision").asLong()).isEqualTo(1);
    assertThat(review.get("score").asInt()).isEqualTo(1);
    assertThat(review.get("decidedBy").asText()).isEqualTo("a0000000-0000-4000-8000-000000000003");
    var own = read(student, s.id()).data();
    assertThat(own.get("decision").get("result").asText()).isEqualTo("APPROVED");
    assertThat(own.get("decision").get("score").asInt()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F13-005-03")
  void aPointForAnUnclaimedCategoryIsRefused() {
    Response s = submitted(eligibleStudent(), openIntake());

    Response r = approve(s.id(), 1, 1, 0);

    assertThat(r.status()).isEqualTo(400);
    assertThat(r.detailFields()).containsExactly("disabilityPoint");
    assertThat(reviews(s.id())).isZero();
  }

  @Test
  @Tag("AC-S2-F13-005-01")
  void rejectionNeedsAReasonAndOpensTheAppealPeriod() {
    Student student = eligibleStudent();
    Response s = submitted(student, openIntake());

    assertThat(reject(s.id(), 1, " ").status()).isEqualTo(400);
    Response r = reject(s.id(), 1, "Thiếu giấy tờ");

    assertThat(r.status()).isEqualTo(200);
    assertThat(r.data().get("status").asText()).isEqualTo("REJECTED");
    assertThat(r.data().get("reviews").get(0).get("appealOpenUntil").asText())
        .isEqualTo("2026-11-28T17:00:00Z");
    var own = read(student, s.id()).data();
    assertThat(own.get("decision").get("result").asText()).isEqualTo("REJECTED");
    assertThat(own.get("decision").get("reason").asText()).isEqualTo("Thiếu giấy tờ");
  }

  @Test
  @Tag("AC-S2-F13-005-02")
  void aStudentNotStudyingIsNotApprovedButMayBeRejected() {
    Student student = eligibleStudent();
    Response s = submitted(student, openIntake());
    setEnrollment(student.id(), "ON_LEAVE");

    Response approval = approve(s.id(), 1, 0, 0);
    assertThat(approval.status()).isEqualTo(409);
    assertThat(approval.errorCode()).isEqualTo("STUDENT_NOT_STUDYING");
    assertThat(status(s.id())).isEqualTo("SUBMITTED");

    setEnrollment(student.id(), null);
    assertThat(approve(s.id(), 1, 0, 0).errorCode()).isEqualTo("STUDENT_NOT_STUDYING");
    assertThat(reject(s.id(), 1, "Không còn đang học").status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-005-06")
  void reviewIsAcceptedAfterClosureUntilTheReviewDeadline() {
    UUID intake = openIntake();
    Response before = submitted(eligibleStudent(), intake);
    Response other = submitted(eligibleStudent(), intake);
    Response third = submitted(eligibleStudent(), intake);

    closeWindow(intake, NOW.minusSeconds(86_400), NOW.plusSeconds(1));
    assertThat(approve(before.id(), 1, 0, 1).status()).isEqualTo(200);

    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW);
    Response atDeadline = approve(other.id(), 1, 0, 0);
    assertThat(atDeadline.status()).isEqualTo(409);
    assertThat(atDeadline.errorCode()).isEqualTo("REVIEW_CLOSED");

    closeWindow(intake, NOW.minusSeconds(9 * 86_400), NOW.minusSeconds(1));
    assertThat(reject(third.id(), 1, "Muộn").errorCode()).isEqualTo("REVIEW_CLOSED");
    assertThat(reviews(other.id()) + reviews(third.id())).isZero();
  }

  @Test
  @Tag("AC-S2-F13-005-07")
  void aDecisionOnARevisionTheStudentHasChangedIsRefused() {
    Student student = eligibleStudent();
    Response s = submitted(student, openIntake());
    assertThat(edit(student, s.id(), editJson(1, STAY_START, STAY_END)).status()).isEqualTo(200);

    Response stale = approve(s.id(), 1, 0, 0);
    assertThat(stale.status()).isEqualTo(409);
    assertThat(stale.errorCode()).isEqualTo("APPLICATION_REVISION_CHANGED");

    Response withdrawn = submitted(eligibleStudent(), openIntake());
    Student owner = eligibleStudent();
    Response mine = submitted(owner, openIntake());
    assertThat(withdraw(owner, mine.id(), 1, null).status()).isEqualTo(200);
    assertThat(reject(mine.id(), 1, "Thiếu").errorCode()).isEqualTo("APPLICATION_REVISION_CHANGED");
    assertThat(reviews(s.id()) + reviews(mine.id()) + reviews(withdrawn.id())).isZero();
  }

  @Test
  @Tag("AC-S2-F13-005-01")
  void aDecisionOnADecidedOrWithdrawnApplicationIsAStateConflict() {
    Response approved = submitted(eligibleStudent(), openIntake());
    approve(approved.id(), 1, 0, 0);
    Response rejected = submitted(eligibleStudent(), openIntake());
    reject(rejected.id(), 1, "Thiếu");
    Student owner = eligibleStudent();
    Response withdrawn = submitted(owner, openIntake());
    withdraw(owner, withdrawn.id(), 1, null);

    assertThat(approve(approved.id(), 2, 0, 0).errorCode()).isEqualTo("APPLICATION_STATE_CONFLICT");
    assertThat(reject(rejected.id(), 2, "Lại").errorCode()).isEqualTo("APPLICATION_STATE_CONFLICT");
    assertThat(approve(withdrawn.id(), 2, 0, 0).errorCode())
        .isEqualTo("APPLICATION_STATE_CONFLICT");
  }

  @Test
  void anUnknownApplicationIs404() {
    assertThat(approve(UUID.randomUUID(), 1, 0, 0).status()).isEqualTo(404);
    assertThat(staffRead(UUID.randomUUID()).status()).isEqualTo(404);
  }
}
