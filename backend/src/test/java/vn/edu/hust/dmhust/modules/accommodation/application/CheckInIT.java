package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;

/** US-S2-F14-002 on a real PostgreSQL: arrivals and continuations. */
class CheckInIT extends ResidencyIT {

  private static final String CHECK_IN = "CHECK_IN_RECORDED";

  @Test
  @Tag("AC-S2-F14-002-01")
  @Tag("AC-S2-F14-009-03")
  @Tag("BR-RM-40")
  void anArrivalChecksInTheSameAssignmentAndKeepsItsReservation() {
    UUID id = allocated(room);
    Instant until = time(id, "reserved_until");
    Instant recorded = ARRIVAL.plus(Duration.ofHours(2));
    clock.set(recorded);

    var result = checkIn(id, ARRIVAL);

    assertThat(result.alreadyCompleted()).isFalse();
    assertThat(result.assignment().assignment().id()).isEqualTo(id);
    assertThat(status(id)).isEqualTo("CHECKED_IN");
    assertThat(time(id, "checked_in_at")).isEqualTo(ARRIVAL);
    assertThat(time(id, "reserved_until")).as("the reservation is unchanged").isEqualTo(until);
    assertThat(events(id)).containsExactly("ALLOCATED", "CHECKED_IN");
    Map<String, Object> event =
        jdbc.queryForMap("SELECT * FROM residency_event WHERE id = ?", event(id, "CHECKED_IN"));
    assertThat(((java.sql.Timestamp) event.get("effective_at")).toInstant()).isEqualTo(ARRIVAL);
    assertThat(((java.sql.Timestamp) event.get("recorded_at")).toInstant()).isEqualTo(recorded);
    assertThat(event.get("stay_revision")).isEqualTo(1L);
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM residency_stay WHERE id = ?",
                String.class,
                row(id).get("stay_id")))
        .isEqualTo("OPEN");
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CHECKED_IN");
    assertThat(fixtures.auditRows(CHECK_IN, id, "SUCCESS")).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F14-002-02")
  void aRepeatIsAlreadyCompletedAndAnotherTimeIsAConflict() {
    UUID id = resident(room);
    clock.advance(Duration.ofHours(3));
    Map<String, Object> before = state();
    long audits = count("audit_event");

    assertThat(checkIn(id, ARRIVAL).alreadyCompleted()).isTrue();
    assertThat(checkIn(id, null).alreadyCompleted()).as("no time stated").isTrue();

    assertThat(state()).isEqualTo(before);
    assertThat(count("audit_event")).isEqualTo(audits);
    assertRefusal(
        CHECK_IN, id, "CHECK_IN_TIME_CONFLICT", () -> checkIn(id, ARRIVAL.plusSeconds(60)));
  }

  @Test
  @Tag("AC-S2-F14-002-03")
  void aPendingCancellationBlocksUntilItIsWithdrawnOrRejected() {
    UUID id = allocated(room);
    UUID other = allocated(room);
    UUID withdrawn = request(id);
    UUID rejected = request(other);
    clock.set(ARRIVAL);
    assertRefusal(CHECK_IN, id, "CHECK_IN_PENDING_CANCELLATION", () -> checkIn(id, null));

    asStudent(studentOf(id), () -> studentRequests.withdraw(withdrawn));
    asStaff(staff, () -> cancellations.reject(rejected, null));

    checkIn(id, null);
    checkIn(other, null);
    assertThat(status(id)).isEqualTo("CHECKED_IN");
    assertThat(status(other)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-002-03")
  void anApprovedCancellationCannotBeCheckedIn() {
    UUID id = allocated(room);
    UUID request = request(id);
    asStaff(staff, () -> cancellations.approve(request, null));
    clock.set(ARRIVAL);

    assertRefusal(CHECK_IN, id, "ASSIGNMENT_STATE_CONFLICT", () -> checkIn(id, null));
  }

  @Test
  @Tag("AC-S2-F14-002-04")
  @Tag("BR-RM-09")
  @Tag("BR-RM-52")
  void aRoomOutOfServiceRefusesArrivalsButKeepsTheStay() {
    UUID id = allocated(room);
    clock.set(ARRIVAL);
    for (String status : new String[] {"UNDER_MAINTENANCE", "INACTIVE"}) {
      roomStatus(room, status);
      assertRefusal(CHECK_IN, id, "ROOM_UNAVAILABLE_FOR_ARRIVAL", () -> checkIn(id, null));
      assertThat(status(id)).isEqualTo("ALLOCATED");
    }
  }

  @Test
  @Tag("AC-S2-F14-002-04")
  @Tag("BR-RT-22")
  void aTypeThatBecameInactiveDoesNotStopTheArrival() {
    var type = type(2, "ACTIVE");
    UUID target = fixtures.housing().room(building, "3", type, SINCE);
    UUID id = allocated(target);
    jdbc.update("UPDATE room_type SET status = 'INACTIVE' WHERE id = ?", type.id());
    clock.set(ARRIVAL);

    checkIn(id, null);

    assertThat(status(id)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-002-05")
  void anArrivalMustFallInsideTheReservation() {
    UUID early = allocated(room);
    UUID late = allocated(room);
    Instant cutoff = hanoi(JUL_1, 0);
    clock.set(cutoff.plusSeconds(60));

    assertRefusal(
        CHECK_IN,
        early,
        "ARRIVAL_OUTSIDE_RESERVATION",
        () -> checkIn(early, hanoi(FEB_1, 0).minusSeconds(1)));
    assertRefusal(CHECK_IN, early, "ARRIVAL_OUTSIDE_RESERVATION", () -> checkIn(early, cutoff));
    checkIn(early, hanoi(FEB_1, 0));
    checkIn(late, cutoff.minusSeconds(1));

    assertThat(time(late, "checked_in_at")).isEqualTo(cutoff.minusSeconds(1));
    assertRefusal(
        CHECK_IN,
        allocatedInPast(),
        "EFFECTIVE_TIME_IN_FUTURE",
        () -> checkIn(inPast, cutoff.plusSeconds(61)));
  }

  @Test
  @Tag("AC-S2-F14-002-05")
  void anOpenEndedReservationHasNoArrivalCutoff() {
    UUID id = fixtures.assignment(room, studying(), "ALLOCATED", FEB_1, null);
    clock.set(hanoi(DEC_31.plusYears(1), 9));

    checkIn(id, null);

    assertThat(status(id)).isEqualTo("CHECKED_IN");
  }

  private UUID inPast;

  private UUID allocatedInPast() {
    inPast = fixtures.assignment(room(1), studying(), "ALLOCATED", JUL_1, DEC_31);
    return inPast;
  }

  @Test
  @Tag("AC-S2-F14-002-06")
  void aStudentNoLongerStudyingIsListedForReviewAndCanStillArrive() {
    UUID changed = allocated(room);
    UUID unchanged = allocated(room);
    enrollment(studentOf(changed), "ON_LEAVE");
    UUID stranger = staffOf(fixtures.housing().building(5));

    var list = asStaff(staff, () -> staffReads.enrollmentReview(PageRequest.of(0, 20)));

    assertThat(list.getContent()).extracting(r -> r.assignment().id()).containsExactly(changed);
    assertThat(list.getTotalElements()).isEqualTo(1);
    assertThat(asStaff(stranger, () -> staffReads.enrollmentReview(PageRequest.of(0, 20))))
        .as("out of scope")
        .isEmpty();
    clock.set(ARRIVAL);
    checkIn(changed, null);
    assertThat(status(changed)).isEqualTo("CHECKED_IN");
    assertThat(status(unchanged)).isEqualTo("ALLOCATED");
  }

  @Test
  @Tag("AC-S2-F14-002-07")
  @Tag("AC-S2-F14-002-08")
  void aContinuationEndsOneStayPeriodAndStartsTheNextAsOneMove() {
    UUID student = studying();
    UUID previous = allocated(room, student, FEB_1, JUN_30);
    UUID next = allocated(room(1), student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(previous, null);
    Instant move = hanoi(JUL_1, 8);
    clock.set(move);

    checkIn(next, null);

    assertThat(status(previous)).isEqualTo("CHECKED_OUT");
    assertThat(row(previous).get("end_reason")).isEqualTo("CONTINUATION");
    assertThat(time(previous, "checked_out_at")).isEqualTo(move);
    assertThat(status(next)).isEqualTo("CHECKED_IN");
    assertThat(time(next, "checked_in_at")).isEqualTo(move);
    assertThat(row(next).get("previous_assignment_id")).isEqualTo(previous);
    assertThat(row(next).get("stay_id")).as("one stay").isEqualTo(row(previous).get("stay_id"));
    assertThat(count("clearance WHERE stay_id = '" + row(next).get("stay_id") + "'")).isZero();
    assertThat(events(previous)).endsWith("CONTINUED_OUT");
    assertThat(events(next)).endsWith("CONTINUED_IN");
    assertThat(outcomes(previous)).containsExactly("ALLOCATED", "CHECKED_IN");
    assertThat(outcomes(next)).containsExactly("ALLOCATED", "CONTINUED");

    checkOut(next, null);

    assertThat(count("clearance WHERE stay_id = '" + row(next).get("stay_id") + "'"))
        .as("the clearance opens at the final departure")
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-002-07")
  void aContinuationInTheSameFullRoomKeepsTheBed() {
    UUID single = room(1);
    UUID student = studying();
    UUID previous = allocated(single, student, FEB_1, JUN_30);
    UUID next = allocated(single, student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(previous, null);
    clock.set(hanoi(JUL_1.plusDays(3), 8));

    checkIn(next, null);

    assertThat(status(next)).isEqualTo("CHECKED_IN");
    assertThat(peak(single)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-002-07")
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void aContinuationNeedsScopeOverBothRoomsAndChangesNeitherWithoutIt() {
    UUID elsewhere = fixtures.housing().building(5);
    UUID far =
        fixtures.housing().room(elsewhere, "3", fixtures.housing().roomType(1, SINCE), SINCE);
    inScope(staff, elsewhere);
    UUID student = studying();
    UUID previous = allocated(far, student, FEB_1, JUN_30);
    UUID next = allocated(room, student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(previous, null);
    clock.set(hanoi(JUL_1, 8));
    UUID nearOnly = staffOf(building);

    assertHidden(() -> asStaff(nearOnly, () -> residency.checkIn(next, null)));
    roomStatus(room, "UNDER_MAINTENANCE");
    assertRefusal(CHECK_IN, next, "ROOM_UNAVAILABLE_FOR_ARRIVAL", () -> checkIn(next, null));

    assertThat(status(previous)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-002-07")
  void anArrivalNeverOverlapsAnEarlierResidenceOfTheStudent() {
    UUID student = studying();
    UUID previous = allocated(room, student, FEB_1, JUN_30);
    UUID next = allocated(room(1), student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(previous, null);
    clock.set(hanoi(JUL_1, 12));
    asStaff(staff, () -> residency.checkOut(previous, null, null));

    assertRefusal(
        CHECK_IN, next, "STUDENT_ASSIGNMENT_OVERLAP", () -> checkIn(next, hanoi(JUL_1, 10)));
  }

  @Test
  @Tag("AC-S2-F14-007-03")
  void anOverstayBlocksTheNextStudentUntilItIsResolved() {
    UUID single = room(1);
    UUID overstaying = resident(single);
    clock.set(NOW);
    UUID next = allocated(single, studying(), JUL_1, DEC_31);
    clock.set(hanoi(JUL_1, 9));

    assertRefusal(CHECK_IN, next, "OVERSTAY_CONFLICT", () -> checkIn(next, null));
    var conflicts = asStaff(staff, () -> staffReads.overstayConflicts(PageRequest.of(0, 20)));
    assertThat(conflicts.getContent()).hasSize(1);
    assertThat(conflicts.getContent().getFirst().room().roomId()).isEqualTo(single);
    assertThat(conflicts.getContent().getFirst().overstaying())
        .extracting(r -> r.assignment().id())
        .containsExactly(overstaying);
    assertThat(conflicts.getContent().getFirst().conflicting())
        .extracting(r -> r.assignment().id())
        .containsExactly(next);
    assertThat(status(overstaying)).as("still present").isEqualTo("CHECKED_IN");
    UUID stranger = staffOf(fixtures.housing().building(5));
    assertThat(asStaff(stranger, () -> staffReads.overstayConflicts(PageRequest.of(0, 20))))
        .isEmpty();

    asStaff(staff, () -> residency.checkOut(overstaying, null, null));

    assertThat(asStaff(staff, () -> staffReads.overstayConflicts(PageRequest.of(0, 20)))).isEmpty();
    checkIn(next, null);
    assertThat(status(next)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-007-03")
  void anOverstayRefusesNewAllocationsAndEndsWhenTheLaterStayIsCancelled() {
    UUID single = room(1);
    LocalDate today = LocalDate.of(2027, 1, 10);
    UUID overstaying =
        fixtures.assignment(
            single, studying(), "CHECKED_IN", today.minusDays(40), today.minusDays(5));
    UUID later = fixtures.assignment(single, studying(), "ALLOCATED", today, JUN_30);
    assertThat(conflicts()).isEqualTo(1);
    Applied candidate = apply();
    assertRefused(single, candidate, "ROOM_CAPACITY_EXCEEDED");

    cancel(later);

    assertThat(conflicts()).isZero();
    assertRefused(single, candidate, "ROOM_CAPACITY_EXCEEDED");
    assertThat(status(overstaying)).as("still present").isEqualTo("CHECKED_IN");
  }

  private long conflicts() {
    return asStaff(staff, () -> staffReads.overstayConflicts(PageRequest.of(0, 20)))
        .getTotalElements();
  }

  @Test
  @Tag("AC-S2-F14-007-03")
  void anOverstayBesideAFreeBedOrBeforeTheStudentsOwnNextStayIsNoConflict() {
    UUID student = studying();
    UUID single = room(1);
    UUID own = allocated(single, student, FEB_1, JUN_30);
    allocated(single, student, JUL_1, DEC_31);
    UUID roomy = resident(room);
    clock.set(NOW);
    UUID next = allocated(room, studying(), JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(own, null);
    clock.set(hanoi(JUL_1, 9));

    assertThat(asStaff(staff, () -> staffReads.overstayConflicts(PageRequest.of(0, 20)))).isEmpty();
    checkIn(next, null);
    assertThat(status(roomy)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void anotherBuildingsAssignmentIsHidden() {
    UUID id = allocated(room);
    clock.set(ARRIVAL);
    UUID stranger = staffOf(fixtures.housing().building(5));

    assertHidden(() -> asStaff(stranger, () -> residency.checkIn(id, null)));
    assertHidden(() -> checkIn(UUID.randomUUID(), null));
  }
}
