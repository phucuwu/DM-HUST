package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T067: staff decide appeals once and finally. */
class AppealDecisionIT extends ApplicationWebIT {

  @Autowired private AllocationQueue queue;

  @Test
  @Tag("AC-S2-F13-008-04")
  void anyStaffMemberUpholdsOnceAndTheHistoryIsKept() {
    Appealed a = appealed(openIntake());
    var other = otherStaff();

    Response r = uphold(other, a.appeal(), 0, 1);

    assertThat(r.status()).isEqualTo(200);
    assertThat(r.data().get("status").asText()).isEqualTo("UPHELD");
    assertThat(r.data().get("decidedBy").asText()).isNotBlank();
    assertThat(r.data().get("decidedAt").asText()).isEqualTo("2026-11-21T03:00:00Z");
    assertThat(status(a.application())).isEqualTo("APPROVED");
    var reviews = staffRead(a.application()).data().get("reviews");
    assertThat(reviews).hasSize(2);
    assertThat(reviews.get(0).get("result").asText()).isEqualTo("REJECTED");
    assertThat(reviews.get(1).get("result").asText()).isEqualTo("APPROVED");
    assertThat(reviews.get(1).get("viaAppealId").asText()).isEqualTo(a.appeal().toString());
    assertThat(reviews.get(1).get("score").asInt()).isEqualTo(1);

    Response again = dismiss(HousingPrincipals.ACCOMMODATION_STAFF.auth(), a.appeal(), "Không");
    assertThat(again.status()).isEqualTo(409);
    assertThat(again.errorCode()).isEqualTo("APPEAL_DECIDED");
    assertThat(reviews(a.application())).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F13-008-04")
  void theOriginalReviewerMayDismissWithANote() {
    Appealed a = appealed(openIntake());
    var reviewer = HousingPrincipals.ACCOMMODATION_STAFF.auth();

    assertThat(dismiss(reviewer, a.appeal(), null).status()).isEqualTo(400);
    Response r = dismiss(reviewer, a.appeal(), "Không đủ căn cứ");

    assertThat(r.status()).isEqualTo(200);
    assertThat(r.data().get("status").asText()).isEqualTo("DISMISSED");
    assertThat(r.data().get("decisionNote").asText()).isEqualTo("Không đủ căn cứ");
    assertThat(status(a.application())).isEqualTo("REJECTED");
    assertThat(uphold(reviewer, a.appeal(), 0, 0).errorCode()).isEqualTo("APPEAL_DECIDED");
  }

  @Test
  @Tag("AC-S2-F13-008-06")
  void anUpholdWhileAllocationIsOpenEntersTheQueueAtItsPlace() {
    UUID intake = openIntake();
    Response lower = submitted(eligibleStudent(), intake);
    approve(lower.id(), 1, 0, 0);
    Appealed a = appealed(intake);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
    assertThat(queued(intake)).containsExactly(lower.id());

    Response r = uphold(HousingPrincipals.ACCOMMODATION_STAFF.auth(), a.appeal(), 0, 1);

    assertThat(r.status()).isEqualTo(200);
    assertThat(queued(intake)).containsExactly(a.application(), lower.id());
  }

  private List<UUID> queued(UUID intake) {
    return queue.rankedCandidates(NOW).stream()
        .filter(c -> c.intakeId().equals(intake))
        .map(AllocationQueue.RankedCandidate::applicationId)
        .toList();
  }

  @Test
  @Tag("AC-S2-F13-008-06")
  void anUpholdAfterAllocationClosesStillCorrectsTheRecord() {
    UUID intake = openIntake();
    Appealed a = appealed(intake);
    closeWindow(intake, NOW.minusSeconds(30 * 86_400), NOW.minusSeconds(20 * 86_400));

    Response r = uphold(HousingPrincipals.ACCOMMODATION_STAFF.auth(), a.appeal(), 0, 0);

    assertThat(r.status()).isEqualTo(200);
    assertThat(status(a.application())).isEqualTo("APPROVED");
    assertThat(
            count(
                "SELECT count(*) FROM accommodation_application WHERE id = ?"
                    + " AND allocated_at IS NOT NULL",
                a.application()))
        .isZero();
    assertThat(queued(intake)).isEmpty();
    assertThat(count("SELECT count(*) FROM queue_calculation WHERE intake_id = ?", intake))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F13-008-07")
  void aStudentNotStudyingIsNotUpheldButMayBeDismissed() {
    Appealed a = appealed(openIntake());
    setEnrollment(a.student().id(), "GRADUATED");
    var staff = HousingPrincipals.ACCOMMODATION_STAFF.auth();

    Response r = uphold(staff, a.appeal(), 0, 0);
    assertThat(r.status()).isEqualTo(409);
    assertThat(r.errorCode()).isEqualTo("STUDENT_NOT_STUDYING");
    assertThat(status(a.application())).isEqualTo("REJECTED");
    assertThat(scalar("SELECT status FROM application_appeal WHERE id = ?", a.appeal()))
        .isEqualTo("PENDING");
    assertThat(dismiss(staff, a.appeal(), "Đã tốt nghiệp").status()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F13-008-04")
  void theAppealListFiltersByStatusOldestFirst() {
    Appealed first = appealed(openIntake());
    Appealed second = appealed(openIntake());
    dismiss(HousingPrincipals.ACCOMMODATION_STAFF.auth(), second.appeal(), "Không");

    Response pending =
        call(
            HttpMethod.GET,
            "/api/appeals?status=PENDING&size=100",
            null,
            HousingPrincipals.ACCOMMODATION_STAFF.auth());

    assertThat(pending.status()).isEqualTo(200);
    List<String> ids = new ArrayList<>();
    pending.data().get("items").forEach(i -> ids.add(i.get("id").asText()));
    assertThat(ids).contains(first.appeal().toString()).doesNotContain(second.appeal().toString());
  }

  @Test
  @Tag("AC-S2-F13-008-05")
  void anUpholdMayUseLaterFilesAndMovesNoAllocation() {
    UUID intake = openIntake();
    Response allocated = submitted(eligibleStudent(), intake);
    approve(allocated.id(), 1, 0, 0);
    jdbc.update(
        "UPDATE accommodation_application SET allocated_at = ? WHERE id = ?",
        java.sql.Timestamp.from(NOW),
        allocated.id());
    Response waiting = submitted(eligibleStudent(), intake);
    approve(waiting.id(), 1, 0, 0);
    Appealed a = appealed(intake);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
    UUID later = addFile(a.student().id(), "hardship", NOW.minusSeconds(60));
    String other = allocation(allocated.id());

    var staff = HousingPrincipals.ACCOMMODATION_STAFF.auth();
    Response r = uphold(staff, a.appeal(), 0, 1, ref(later, 2));

    assertThat(r.status()).isEqualTo(200);
    var reviews = staffRead(a.application()).data().get("reviews");
    assertThat(reviews.get(0).get("result").asText()).isEqualTo("REJECTED");
    assertThat(reviews.get(0).get("evidenceRefs")).isEmpty();
    assertThat(reviews.get(1).get("evidenceRefs").get(0).get("fileId").asText())
        .isEqualTo(later.toString());
    assertThat(queued(intake)).containsExactly(a.application(), waiting.id());
    assertThat(allocation(allocated.id())).isEqualTo(other);
  }

  @Test
  @Tag("AC-S2-F13-008-05")
  void anUpholdWithAReplacedFileIsRefusedAndTheAppealStaysPending() {
    Appealed a = appealed(openIntake());
    UUID old = addFile(a.student().id(), "hardship", NOW.minusSeconds(60));
    addFile(a.student().id(), "hardship", NOW.minusSeconds(30));

    var staff = HousingPrincipals.ACCOMMODATION_STAFF.auth();
    Response r = uphold(staff, a.appeal(), 0, 1, ref(old, 2));

    assertThat(r.status()).isEqualTo(400);
    assertThat(r.detailFields()).containsExactly("evidenceRefs");
    assertThat(status(a.application())).isEqualTo("REJECTED");
    assertThat(reviews(a.application())).isEqualTo(1);
    assertThat(scalar("SELECT status FROM application_appeal WHERE id = ?", a.appeal()))
        .isEqualTo("PENDING");
  }

  private String allocation(UUID application) {
    return scalar(
        "SELECT status || ' ' || allocated_at || ' ' || revision FROM accommodation_application"
            + " WHERE id = ?",
        application);
  }
}
