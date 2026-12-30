package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import vn.edu.hust.dmhust.modules.accommodation.application.auditscope.ReadAuditScopeHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.OwnRoomAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;

/** US-S2-F14-007 on a real PostgreSQL: corrections and reversals of recorded events. */
class ResidencyCorrectionIT extends ResidencyIT {

  private static final String CORRECTED = "RESIDENCY_EVENT_CORRECTED";
  private static final String REVERSED = "RESIDENCY_EVENT_REVERSED";
  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);

  @Autowired private ReadRoomAssignmentHandler ownReads;
  @Autowired private ReadAuditScopeHandler auditScope;

  // --- Corrections -----------------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F14-007-01")
  @Tag("AC-S2-F14-007-02")
  @Tag("AC-S2-F14-009-03")
  void aCorrectedDepartureKeepsBothValuesAndGivesOneOutcome() {
    UUID id = resident(room);
    clock.set(hanoi(MAR_1, 12));
    checkOut(id, hanoi(MAR_1, 11));
    UUID original = event(id, "CHECKED_OUT");
    long revision = stayRevision(id);

    ResidencyEvent corrected = correct(original, hanoi(MAR_1, 9));

    assertThat(time(id, "checked_out_at")).isEqualTo(hanoi(MAR_1, 9));
    assertThat(time(id, "reserved_until")).isEqualTo(hanoi(MAR_1, 9));
    assertThat(stay(id).get("closed_at")).isEqualTo(java.sql.Timestamp.from(hanoi(MAR_1, 9)));
    assertThat(stayRevision(id)).isEqualTo(revision + 1);
    assertThat(corrected.targetEventId()).isEqualTo(original);
    assertThat(corrected.oldValues())
        .containsEntry("effectiveAt", hanoi(MAR_1, 11).toString())
        .containsEntry("status", "CHECKED_OUT");
    assertThat(corrected.newValues()).containsEntry("effectiveAt", hanoi(MAR_1, 9).toString());
    assertThat(corrected.reason()).isEqualTo("Typed wrongly");
    assertThat(corrected.actorAccountId()).isEqualTo(staff);
    assertThat(eventTime(original)).as("the original is untouched").isEqualTo(hanoi(MAR_1, 11));
    assertThat(events(id)).containsExactly("ALLOCATED", "CHECKED_IN", "CHECKED_OUT", "CORRECTED");
    Map<String, Object> outcome = outcome(corrected);
    assertThat(outcome.get("outcome_type")).isEqualTo("CORRECTED");
    assertThat(outcome.get("corrects_event_id")).isEqualTo(original);
    assertThat(outcome.get("stay_revision")).isEqualTo(revision + 1);
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CHECKED_IN", "CHECKED_OUT", "CORRECTED");
    assertThat(fixtures.auditRows(CORRECTED, corrected.id(), "SUCCESS")).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  @Tag("BR-RM-01")
  void aLaterDepartureMustNotOverlapTheNextResident() {
    UUID single = room(1);
    UUID leaver = resident(single);
    UUID mover = residentToo(room);
    clock.set(hanoi(MAR_1, 14));
    checkOut(leaver, hanoi(MAR_1, 9));
    transfer(mover, single, hanoi(MAR_1, 11));
    UUID departure = event(leaver, "CHECKED_OUT");

    assertRefusal(
        CORRECTED, departure, "ROOM_CAPACITY_EXCEEDED", () -> correct(departure, hanoi(MAR_1, 12)));
    correct(departure, hanoi(MAR_1, 11));

    assertThat(peak(single)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  void anArrivalIsCorrectedWithinItsReservationAndItsStay() {
    UUID id = resident(room);
    UUID arrival = event(id, "CHECKED_IN");
    clock.set(hanoi(MAR_1, 14));

    refuseCorrection(arrival, hanoi(FEB_1, 0).minusSeconds(1), "ARRIVAL_OUTSIDE_RESERVATION");
    refuseCorrection(arrival, hanoi(MAR_1, 15), "EFFECTIVE_TIME_IN_FUTURE");
    refuseCorrection(arrival, ARRIVAL, "CORRECTION_UNCHANGED");
    correct(arrival, hanoi(FEB_1, 7));
    assertThat(time(id, "checked_in_at")).isEqualTo(hanoi(FEB_1, 7));
    assertThat(stay(id).get("opened_at")).isEqualTo(java.sql.Timestamp.from(hanoi(FEB_1, 7)));
    assertThat(time(id, "effective_start_at"))
        .as("the bed was reserved")
        .isEqualTo(hanoi(FEB_1, 0));

    checkOut(id, hanoi(MAR_1, 9));
    refuseCorrection(arrival, hanoi(MAR_1, 10), "EFFECTIVE_TIME_OUT_OF_ORDER");
    refuseCorrection(event(id, "CHECKED_OUT"), hanoi(FEB_1, 6), "EFFECTIVE_TIME_OUT_OF_ORDER");
    ResidencyEvent again = correct(arrival, hanoi(FEB_1, 8));
    assertThat(again.oldValues()).containsEntry("effectiveAt", hanoi(FEB_1, 7).toString());
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  @Tag("AC-S2-F14-003-01")
  void aCorrectedMoveChangesBothSidesWhicheverSideIsNamed() {
    UUID source = resident(room);
    UUID target = room(1);
    clock.set(hanoi(MAR_1, 14));
    UUID created = transfer(source, target, hanoi(MAR_1, 10)).created().assignment().id();
    UUID in = event(created, "TRANSFERRED_IN");

    for (Instant at : List.of(hanoi(MAR_1, 8), hanoi(MAR_1, 12))) {
      ResidencyEvent corrected = correct(event(source, "TRANSFERRED_OUT"), at);

      assertThat(corrected.targetEventId()).isEqualTo(in);
      assertThat(time(source, "checked_out_at")).isEqualTo(at);
      assertThat(time(source, "reserved_until")).isEqualTo(at);
      assertThat(time(created, "checked_in_at")).isEqualTo(at);
      assertThat(time(created, "effective_start_at")).isEqualTo(at);
      assertThat(time(created, "reserved_until")).isEqualTo(hanoi(JUL_1, 0));
    }
    refuseCorrection(in, ARRIVAL.minusSeconds(1), "EFFECTIVE_TIME_OUT_OF_ORDER");
    assertThat(historyTypes(source)).as("shown on both sides").endsWith("CORRECTED", "CORRECTED");
    assertThat(historyTypes(created)).endsWith("CORRECTED", "CORRECTED");
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  @Tag("BR-RM-01")
  void anEarlierMoveMustFitTheRoomItEnters() {
    UUID single = room(1);
    UUID leaver = resident(single);
    UUID mover = residentToo(room);
    clock.set(hanoi(MAR_1, 14));
    checkOut(leaver, hanoi(MAR_1, 9));
    UUID created = transfer(mover, single, hanoi(MAR_1, 11)).created().assignment().id();

    refuseCorrection(event(created, "TRANSFERRED_IN"), hanoi(MAR_1, 8), "ROOM_CAPACITY_EXCEEDED");
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  @Tag("AC-S2-F14-007-05")
  void onlyStandingEventsCanBeAmended() {
    UUID id = resident(room);
    UUID arrival = event(id, "CHECKED_IN");
    clock.set(hanoi(MAR_1, 14));
    UUID correction = correct(arrival, hanoi(FEB_1, 8)).id();
    UUID reversal = reverse(arrival).id();

    for (UUID event : List.of(event(id, "ALLOCATED"), correction, arrival, reversal)) {
      refuseCorrection(event, hanoi(FEB_1, 10), "RESIDENCY_EVENT_NOT_CORRECTABLE");
      refuseReversal(event, "RESIDENCY_EVENT_NOT_CORRECTABLE");
    }
    cancel(id);
    refuseCorrection(event(id, "CANCELLED"), hanoi(FEB_1, 10), "RESIDENCY_EVENT_NOT_CORRECTABLE");
  }

  // --- Reversals -------------------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F14-007-04")
  @Tag("AC-S2-F14-007-02")
  void aReversedArrivalLeavesAnAllocatedAssignmentThatCanArriveAgain() {
    UUID id = resident(room);
    UUID arrival = event(id, "CHECKED_IN");
    Object firstStay = row(id).get("stay_id");

    ResidencyEvent reversed = reverse(arrival);

    assertThat(status(id)).isEqualTo("ALLOCATED");
    assertThat(row(id).get("stay_id")).isNull();
    assertThat(time(id, "checked_in_at")).isNull();
    assertThat(time(id, "reserved_until")).isEqualTo(hanoi(JUL_1, 0));
    assertThat(count("residency_stay WHERE id = '" + firstStay + "' AND status = 'CLOSED'"))
        .isEqualTo(1);
    assertThat(reversed.effectiveAt()).isEqualTo(ARRIVAL);
    assertThat(outcome(reversed).get("corrects_event_id")).isEqualTo(arrival);
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CHECKED_IN", "REVERSED");

    clock.advance(Duration.ofHours(1));
    checkIn(id, null);
    assertThat(row(id).get("stay_id")).as("a new stay").isNotEqualTo(firstStay);
  }

  @Test
  @Tag("AC-S2-F14-007-04")
  @Tag("AC-S2-F14-006-02")
  void aReversedDepartureReopensTheStayAndVoidsItsClearance() {
    UUID id = resident(room);
    clock.set(hanoi(MAR_1, 9));
    checkOut(id, null);
    UUID stayId = (UUID) row(id).get("stay_id");

    reverse(event(id, "CHECKED_OUT"));

    assertThat(status(id)).isEqualTo("CHECKED_IN");
    assertThat(row(id).get("end_reason")).isNull();
    assertThat(time(id, "reserved_until")).isEqualTo(hanoi(JUL_1, 0));
    assertThat(stay(id).get("closed_at")).isNull();
    assertThat(
            jdbc.queryForList(
                "SELECT status || ' ' || void_reason FROM clearance WHERE stay_id = ?",
                String.class,
                stayId))
        .containsExactly("VOID Recorded by mistake");

    checkOut(id, null);
    assertThat(
            jdbc.queryForList(
                "SELECT status FROM clearance WHERE stay_id = ? ORDER BY status",
                String.class,
                stayId))
        .containsExactly("PENDING", "VOID");
  }

  @Test
  @Tag("AC-S2-F14-007-04")
  @Tag("BR-RM-01")
  void aDepartureWhoseBedWasGivenAwayStays() {
    UUID single = room(1);
    UUID leaver = resident(single);
    UUID mover = residentToo(room);
    clock.set(hanoi(MAR_1, 14));
    checkOut(leaver, hanoi(MAR_1, 9));
    transfer(mover, single, hanoi(MAR_1, 11));

    refuseReversal(event(leaver, "CHECKED_OUT"), "ROOM_CAPACITY_EXCEEDED");
  }

  @Test
  @Tag("AC-S2-F14-007-04")
  @Tag("AC-S2-F14-007-03")
  void aResidentPutBackPastTheirEndCountsUntilTheyLeave() {
    UUID single = room(1);
    UUID leaver = allocated(single);
    allocated(single, studying(), JUL_1.plusDays(5), DEC_31);
    clock.set(ARRIVAL);
    checkIn(leaver, null);
    clock.set(hanoi(JUL_1.plusDays(1), 9));
    checkOut(leaver, null);

    refuseReversal(event(leaver, "CHECKED_OUT"), "ROOM_CAPACITY_EXCEEDED");
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  @Tag("AC-S2-F14-007-04")
  void aDepartureStaysBeforeTheStudentsNextStay() {
    UUID id = resident(room);
    clock.set(hanoi(MAR_1.plusDays(3), 9));
    checkOut(id, hanoi(MAR_1, 9));
    fixtures.assignment(room(1), studentOf(id), "ALLOCATED", MAR_1.plusDays(1), JUN_30);
    UUID departure = event(id, "CHECKED_OUT");

    refuseCorrection(departure, hanoi(MAR_1.plusDays(2), 9), "STUDENT_ASSIGNMENT_OVERLAP");
    refuseReversal(departure, "STUDENT_ASSIGNMENT_OVERLAP");
    correct(departure, hanoi(MAR_1.plusDays(1), 0));

    assertThat(status(id)).isEqualTo("CHECKED_OUT");
  }

  @Test
  @Tag("AC-S2-F14-007-05")
  void aReversedCancellationRestoresTheReservationAndKeepsTheDecision() {
    UUID id = allocated(room);
    UUID request = request(id);
    asStaff(staff, () -> cancellations.approve(request, null));
    UUID cancellation = event(id, "CANCELLED");

    ResidencyEvent reversed = reverse(cancellation);

    assertThat(status(id)).isEqualTo("ALLOCATED");
    assertThat(time(id, "effective_start_at")).isEqualTo(hanoi(FEB_1, 0));
    assertThat(time(id, "reserved_until")).isEqualTo(hanoi(JUL_1, 0));
    assertThat(row(id).get("cancelled_at")).isNull();
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM cancellation_request WHERE id = ?", String.class, request))
        .isEqualTo("APPROVED");
    assertThat(
            count(
                "accommodation_application WHERE allocated_at IS NOT NULL AND id = '"
                    + row(id).get("application_id")
                    + "'"))
        .isEqualTo(1);
    assertThat(outcome(reversed).get("corrects_event_id")).isEqualTo(cancellation);
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CANCELLATION_DECIDED", "REVERSED");
  }

  @Test
  @Tag("AC-S2-F14-007-05")
  @Tag("BR-RM-01")
  void aCancelledReservationWhoseBedOrTimeIsTakenStaysCancelled() {
    UUID single = room(1);
    UUID first = allocated(single);
    cancel(first);
    UUID other = allocated(single);
    refuseReversal(event(first, "CANCELLED"), "ROOM_CAPACITY_EXCEEDED");
    cancel(other);

    allocated(room, studentOf(first), FEB_1, JUN_30);
    refuseReversal(event(first, "CANCELLED"), "STUDENT_ASSIGNMENT_OVERLAP");
  }

  @Test
  @Tag("AC-S2-F14-007-06")
  @Tag("AC-S2-F14-008-04")
  void aReversedTransferPutsTheResidentBackAndIsShownAsReversed() {
    UUID source = resident(room);
    UUID target = room(1);
    clock.set(hanoi(MAR_1, 14));
    UUID created =
        asStaff(staff, () -> residency.transfer(source, target, null, "Move", MAR_1.plusDays(9)))
            .created()
            .assignment()
            .id();
    UUID in = event(created, "TRANSFERRED_IN");

    ResidencyEvent reversed = reverse(event(source, "TRANSFERRED_OUT"));

    assertThat(status(source)).isEqualTo("CHECKED_IN");
    assertThat(time(source, "reserved_until")).as("its own end").isEqualTo(hanoi(JUL_1, 0));
    assertThat(status(created)).isEqualTo("REVERSED");
    assertThat(peak(target)).as("the bed is free").isZero();
    assertThat(outcome(reversed).get("corrects_event_id")).isEqualTo(in);
    assertThat(outcomes(created)).containsExactly("TRANSFERRED", "REVERSED");

    List<OwnRoomAssignmentResult> own =
        asStudent(studentOf(source), () -> ownReads.listOwn(PageRequest.of(0, 20)).getContent());
    assertThat(own)
        .extracting(r -> r.assignment().id(), r -> r.assignment().status(), r -> r.upcoming())
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple(source, AssignmentStatus.CHECKED_IN, false),
            org.assertj.core.groups.Tuple.tuple(created, AssignmentStatus.REVERSED, false));

    UUID again = transfer(source, target, null).created().assignment().id();
    assertThat(row(again).get("previous_assignment_id")).isEqualTo(source);
    allocationStillSeesOneReservation(source);
  }

  private void allocationStillSeesOneReservation(UUID resident) {
    assertThat(
            count(
                "room_assignment WHERE status = 'CHECKED_IN' AND student_account_id = '"
                    + studentOf(resident)
                    + "'"))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-007-06")
  @Tag("BR-RM-01")
  void aTransferWhoseFormerBedIsTakenStays() {
    UUID single = room(1);
    UUID moved = resident(single);
    UUID mover = residentToo(room);
    clock.set(hanoi(MAR_1, 14));
    UUID created = transfer(moved, room(1), hanoi(MAR_1, 9)).created().assignment().id();
    transfer(mover, single, hanoi(MAR_1, 11));

    refuseReversal(event(created, "TRANSFERRED_IN"), "ROOM_CAPACITY_EXCEEDED");
  }

  @Test
  @Tag("AC-S2-F14-007-04")
  @Tag("AC-S2-F14-007-06")
  void laterEventsAreReversedFirst() {
    UUID source = resident(room);
    clock.set(hanoi(MAR_1, 9));
    UUID created = transfer(source, room(1), null).created().assignment().id();
    clock.set(hanoi(MAR_1, 14));
    checkOut(created, null);
    UUID move = event(created, "TRANSFERRED_IN");
    UUID arrival = event(source, "CHECKED_IN");

    refuseReversal(arrival, "REVERSAL_BLOCKED_BY_LATER_EVENT");
    refuseReversal(move, "REVERSAL_BLOCKED_BY_LATER_EVENT");
    correct(move, hanoi(MAR_1, 10));
    reverse(event(created, "CHECKED_OUT"));
    refuseReversal(arrival, "REVERSAL_BLOCKED_BY_LATER_EVENT");
    reverse(move);
    reverse(arrival);

    assertThat(status(source)).isEqualTo("ALLOCATED");
    assertThat(status(created)).isEqualTo("REVERSED");
  }

  @Test
  @Tag("AC-S2-F14-007-07")
  @Tag("AC-S2-F14-007-01")
  void aContinuationIsCorrectedAndReversed() {
    UUID student = studying();
    UUID current = allocated(room, student, FEB_1, JUN_30);
    UUID next = allocated(room(1), student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(current, null);
    clock.set(hanoi(JUL_1, 12));
    checkIn(next, hanoi(JUL_1, 10));
    UUID continuation = event(next, "CONTINUED_IN");

    refuseCorrection(continuation, hanoi(JUN_30, 23), "ARRIVAL_OUTSIDE_RESERVATION");
    correct(continuation, hanoi(JUL_1, 11));
    assertThat(time(current, "checked_out_at")).isEqualTo(hanoi(JUL_1, 11));
    assertThat(time(current, "reserved_until")).isEqualTo(hanoi(JUL_1, 0));
    correct(continuation, hanoi(JUL_1, 8));
    assertThat(time(next, "checked_in_at")).isEqualTo(hanoi(JUL_1, 8));
    assertThat(time(next, "effective_start_at")).isEqualTo(hanoi(JUL_1, 0));

    ResidencyEvent reversed = reverse(continuation);

    assertThat(status(current)).isEqualTo("CHECKED_IN");
    assertThat(time(current, "reserved_until")).isEqualTo(hanoi(JUL_1, 0));
    assertThat(status(next)).isEqualTo("ALLOCATED");
    assertThat(row(next).get("stay_id")).isNull();
    assertThat(row(next).get("previous_assignment_id")).isNull();
    assertThat(stay(current).get("closed_at")).isNull();
    assertThat(outcome(reversed).get("outcome_type")).isEqualTo("REVERSED");
    checkIn(next, null);
    assertThat(row(next).get("previous_assignment_id")).isEqualTo(current);
  }

  @Test
  @Tag("AC-S2-F14-007-07")
  void aContinuationStaysWhenItsFormerBedIsTakenOrTheStudentHasLeft() {
    UUID single = room(1);
    UUID student = studying();
    UUID current = allocated(single, student, FEB_1, JUN_30);
    UUID next = allocated(room(1), student, JUL_1, DEC_31);
    UUID mover = allocated(room, studying(), FEB_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(current, null);
    checkIn(mover, null);
    clock.set(hanoi(JUL_1, 12));
    checkIn(next, hanoi(JUL_1, 10));
    UUID continuation = event(next, "CONTINUED_IN");
    UUID moved = transfer(mover, single, hanoi(JUL_1, 11)).created().assignment().id();

    refuseReversal(continuation, "ROOM_CAPACITY_EXCEEDED");

    reverse(event(moved, "TRANSFERRED_IN"));
    checkOut(next, null);
    refuseReversal(continuation, "REVERSAL_BLOCKED_BY_LATER_EVENT");
    assertThat(status(current)).isEqualTo("CHECKED_OUT");
  }

  // --- Scope -----------------------------------------------------------------------------------

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("AC-S2-F14-007-06")
  @Tag("BR-AUTH-04")
  void anEventIsHiddenUnlessEveryRoomItIsAboutIsInScope() {
    UUID source = resident(room);
    UUID elsewhere = fixtures.housing().building(5);
    UUID far =
        fixtures.housing().room(elsewhere, "3", fixtures.housing().roomType(1, SINCE), SINCE);
    UUID both = staffOf(building, elsewhere);
    clock.set(hanoi(MAR_1, 14));
    UUID created =
        asStaff(both, () -> residency.transfer(source, far, null, "Move", null))
            .created()
            .assignment()
            .id();
    UUID in = event(created, "TRANSFERRED_IN");
    UUID out = event(source, "TRANSFERRED_OUT");

    for (UUID one : List.of(staff, staffOf(elsewhere))) {
      for (UUID event : List.of(in, out)) {
        assertHidden(() -> asStaff(one, () -> events().reverse(event, "Mistake")));
        assertHidden(() -> asStaff(one, () -> events().correct(event, hanoi(MAR_1, 9), "Mistake")));
      }
    }
    assertHidden(() -> reverse(UUID.randomUUID()));
    UUID correction = asStaff(both, () -> events().correct(in, hanoi(MAR_1, 9), "Mistake")).id();
    assertHidden(() -> asStaff(staff, () -> events().reverse(correction, "Mistake")));
    UUID reversal = asStaff(both, () -> events().reverse(in, "Mistake")).id();
    // Its audit history belongs to both buildings, and to no third one.
    for (UUID entry : List.of(auditEntry(CORRECTED, correction), auditEntry(REVERSED, reversal))) {
      for (UUID one : List.of(staff, staffOf(elsewhere))) {
        assertThat(auditScope.inScope(one, List.of(entry))).containsExactly(entry);
      }
      UUID third = staffOf(fixtures.housing().building(5));
      assertThat(auditScope.inScope(third, List.of(entry))).isEmpty();
    }
    assertThat(status(source)).isEqualTo("CHECKED_IN");
  }

  private UUID auditEntry(String type, UUID event) {
    return (UUID) fixtures.auditRows(type, event, "SUCCESS").getFirst().get("id");
  }

  // --- Helpers ---------------------------------------------------------------------------------

  /** A second resident since {@link #ARRIVAL}, allocated before the intake closed. */
  private UUID residentToo(UUID roomId) {
    clock.set(NOW);
    return resident(roomId);
  }

  private void refuseCorrection(UUID event, Instant at, String code) {
    assertRefusal(CORRECTED, event, code, () -> correct(event, at));
  }

  private void refuseReversal(UUID event, String code) {
    assertRefusal(REVERSED, event, code, () -> reverse(event));
  }

  private Map<String, Object> stay(UUID assignment) {
    return jdbc.queryForMap(
        "SELECT * FROM residency_stay WHERE id = ?", row(assignment).get("stay_id"));
  }

  private long stayRevision(UUID assignment) {
    return (Long) stay(assignment).get("revision");
  }

  private Instant eventTime(UUID event) {
    return jdbc.queryForObject(
            "SELECT effective_at FROM residency_event WHERE id = ?",
            java.sql.Timestamp.class,
            event)
        .toInstant();
  }

  private Map<String, Object> outcome(ResidencyEvent event) {
    return jdbc.queryForMap("SELECT * FROM assignment_outcome WHERE event_id = ?", event.id());
  }

  private List<String> historyTypes(UUID assignment) {
    return asStaff(staff, () -> staffReads.read(assignment)).events().stream()
        .map(e -> e.type().name())
        .toList();
  }
}
