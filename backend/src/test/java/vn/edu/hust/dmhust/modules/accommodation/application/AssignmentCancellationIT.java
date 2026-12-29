package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ReadStaffRequestHandler;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** US-S2-F14-004 (decisions) and US-S2-F14-005 on a real PostgreSQL. */
class AssignmentCancellationIT extends ResidencyIT {

  private static final String CANCEL = "ASSIGNMENT_CANCELLED";
  private static final String APPROVE = "CANCELLATION_REQUEST_APPROVED";
  private static final String REJECT = "CANCELLATION_REQUEST_REJECTED";

  @Autowired private ReadStaffRequestHandler staffRequests;

  @Test
  @Tag("AC-S2-F14-004-04")
  @Tag("AC-S2-F14-004-05")
  @Tag("AC-S2-F14-009-03")
  @Tag("BR-RM-40")
  void anApprovalCancelsTheAssignmentFreesTheBedAndLeavesTheApplicationAllocated() {
    UUID single = room(1);
    UUID id = allocated(single);
    UUID request = request(id);
    Map<String, Object> application = application(id);
    clock.advance(Duration.ofHours(1));

    var decided = asStaff(staff, () -> cancellations.approve(request, " Fine "));

    assertThat(decided.row().request().status()).isEqualTo(CancellationRequestStatus.APPROVED);
    Map<String, Object> stored =
        jdbc.queryForMap("SELECT * FROM cancellation_request WHERE id = ?", request);
    assertThat(stored.get("status")).isEqualTo("APPROVED");
    assertThat(stored.get("decided_by")).isEqualTo(staff);
    assertThat(stored.get("decision_reason")).isEqualTo("Fine");
    assertThat(stored.get("decided_at"))
        .isEqualTo(java.sql.Timestamp.from(NOW.plus(Duration.ofHours(1))));
    assertThat(status(id)).isEqualTo("CANCELLED");
    assertThat(row(id).get("cancellation_kind")).isEqualTo("STUDENT_REQUEST");
    assertThat(time(id, "reserved_until")).as("nothing is reserved").isEqualTo(hanoi(FEB_1, 0));
    assertThat(events(id)).containsExactly("ALLOCATED", "CANCELLED");
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CANCELLATION_DECIDED");
    assertThat(decision(request)).isEqualTo("APPROVED");
    assertThat(fixtures.auditRows(APPROVE, request, "SUCCESS")).hasSize(1);
    assertThat(application(id)).as("the application keeps its allocation").isEqualTo(application);
    assertThat(queue.rankedCandidates(clock.instant())).as("and is not queued again").isEmpty();
    allocated(single);
  }

  @Test
  @Tag("AC-S2-F14-004-04")
  void aRejectionKeepsTheAssignmentAndLetsTheStudentAskAgain() {
    UUID id = allocated(room);
    UUID request = request(id);
    Map<String, Object> assignment = row(id);

    asStaff(staff, () -> cancellations.reject(request, null));

    assertThat(row(id)).isEqualTo(assignment);
    assertThat(events(id)).containsExactly("ALLOCATED");
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CANCELLATION_DECIDED");
    assertThat(decision(request)).isEqualTo("REJECTED");
    assertThat(fixtures.auditRows(REJECT, request, "SUCCESS")).hasSize(1);
    UUID again = request(id);
    assertThat(again).isNotEqualTo(request);
    assertRefusal(
        APPROVE,
        request,
        "CANCELLATION_REQUEST_STATE_CONFLICT",
        () -> asStaff(staff, () -> cancellations.approve(request, null)));
  }

  @Test
  @Tag("AC-S2-F14-004-03")
  void aWithdrawnRequestCanNoLongerBeDecided() {
    UUID id = allocated(room);
    UUID request = request(id);
    Map<String, Object> assignment = row(id);
    asStudent(studentOf(id), () -> studentRequests.withdraw(request));

    assertRefusal(
        APPROVE,
        request,
        "CANCELLATION_REQUEST_STATE_CONFLICT",
        () -> asStaff(staff, () -> cancellations.approve(request, null)));
    assertRefusal(
        REJECT,
        request,
        "CANCELLATION_REQUEST_STATE_CONFLICT",
        () -> asStaff(staff, () -> cancellations.reject(request, "Too late")));

    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM cancellation_request WHERE id = ?", String.class, request))
        .isEqualTo("WITHDRAWN");
    assertThat(row(id)).isEqualTo(assignment);
  }

  @Test
  @Tag("AC-S2-F14-004-04")
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void requestsOfOtherBuildingsAreHidden() {
    UUID request = request(allocated(room));
    UUID stranger = staffOf(fixtures.housing().building(5));

    assertHidden(() -> asStaff(stranger, () -> cancellations.approve(request, null)));
    assertHidden(() -> asStaff(stranger, () -> cancellations.reject(request, null)));
    assertThat(asStaff(stranger, () -> staffRequests.list(null, PageRequest.of(0, 20)))).isEmpty();
    var mine =
        asStaff(
            staff,
            () -> staffRequests.list(CancellationRequestStatus.PENDING, PageRequest.of(0, 20)));
    assertThat(mine.getContent()).extracting(r -> r.row().request().id()).containsExactly(request);
    assertThat(
            asStaff(
                staff,
                () ->
                    staffRequests.list(CancellationRequestStatus.APPROVED, PageRequest.of(0, 20))))
        .isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-005-01")
  @Tag("BR-RM-40")
  void aNoShowStopsCountingAtItsCutoffAndIsListed() {
    UUID single = room(1);
    UUID id = allocated(single);
    UUID openEnded = fixtures.assignment(room, studying(), "ALLOCATED", FEB_1, null);
    clock.set(hanoi(JUL_1, 0).minusSeconds(1));
    assertThat(noShows(staff)).isEmpty();

    clock.set(hanoi(JUL_1, 0));

    assertThat(noShows(staff)).as("an open-ended one has no cutoff").containsExactly(id);
    assertThat(status(id)).isEqualTo("ALLOCATED");
    assertThat(status(openEnded)).isEqualTo("ALLOCATED");
    assertThat(noShows(staffOf(fixtures.housing().building(5)))).isEmpty();
    UUID mover = fixtures.assignment(room, studying(), "CHECKED_IN", FEB_1, DEC_31);
    transfer(mover, single, null);
    assertThat(status(mover)).as("the bed is free again").isEqualTo("CHECKED_OUT");
  }

  private java.util.List<UUID> noShows(UUID account) {
    return asStaff(account, () -> staffReads.noShows(PageRequest.of(0, 20)))
        .map(r -> r.assignment().id())
        .getContent();
  }

  @Test
  @Tag("AC-S2-F14-005-02")
  @Tag("AC-S2-F14-009-03")
  void staffCancelANoShowWithAReasonAndBothTimes() {
    UUID id = allocated(room);
    var effective = hanoi(JUL_1, 0);
    clock.set(effective.plus(Duration.ofHours(9)));

    asStaff(staff, () -> cancellations.cancel(id, "Never came", effective));

    assertThat(status(id)).isEqualTo("CANCELLED");
    assertThat(row(id).get("cancellation_kind")).isEqualTo("STAFF");
    assertThat(time(id, "cancelled_at")).isEqualTo(effective);
    Map<String, Object> event =
        jdbc.queryForMap("SELECT * FROM residency_event WHERE id = ?", event(id, "CANCELLED"));
    assertThat(event.get("reason")).isEqualTo("Never came");
    assertThat(event.get("recorded_at")).isEqualTo(java.sql.Timestamp.from(clock.instant()));
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CANCELLED");
    assertThat(fixtures.auditRows(CANCEL, id, "SUCCESS")).hasSize(1);
    assertThat(noShows(staff)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-005-02")
  void aCancellationWaitsForAPendingRequestAndNeedsAReason() {
    UUID id = allocated(room);
    UUID request = request(id);
    assertRefusal(CANCEL, id, "CANCELLATION_REQUEST_PENDING", () -> cancel(id));
    asStaff(staff, () -> cancellations.reject(request, null));

    assertThatThrownBy(() -> asStaff(staff, () -> cancellations.cancel(id, " ", null)))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("VALIDATION_FAILED"));
    assertRefusal(
        CANCEL,
        id,
        "EFFECTIVE_TIME_IN_FUTURE",
        () -> asStaff(staff, () -> cancellations.cancel(id, "x", NOW.plusSeconds(1))));
    cancel(id);
    assertThat(status(id)).isEqualTo("CANCELLED");
    assertRefusal(CANCEL, id, "ASSIGNMENT_STATE_CONFLICT", () -> cancel(id));
  }

  @Test
  @Tag("AC-S2-F14-005-03")
  @Tag("BR-RM-09")
  void nothingEndsAStayImplicitly() {
    UUID allocated = allocated(room);
    UUID resident = resident(room);
    long invoices = count("finance_invoice");
    roomStatus(room, "UNDER_MAINTENANCE");
    clock.set(hanoi(JUL_1, 9));

    assertRefusal(CANCEL, resident, "ASSIGNMENT_STATE_CONFLICT", () -> cancel(resident));
    assertThat(status(resident)).isEqualTo("CHECKED_IN");
    assertThat(status(allocated)).isEqualTo("ALLOCATED");
    cancel(allocated);
    assertThat(count("finance_invoice")).as("no no-show fee").isEqualTo(invoices);
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void anotherBuildingsAssignmentCannotBeCancelled() {
    UUID id = allocated(room);
    UUID stranger = staffOf(fixtures.housing().building(5));

    assertHidden(() -> asStaff(stranger, () -> cancellations.cancel(id, "x", null)));
  }

  private Map<String, Object> application(UUID assignment) {
    return jdbc.queryForMap(
        "SELECT * FROM accommodation_application WHERE id = ?",
        row(assignment).get("application_id"));
  }

  private String decision(UUID request) {
    return jdbc.queryForObject(
        "SELECT decision FROM assignment_outcome WHERE cancellation_request_id = ?",
        String.class,
        request);
  }
}
