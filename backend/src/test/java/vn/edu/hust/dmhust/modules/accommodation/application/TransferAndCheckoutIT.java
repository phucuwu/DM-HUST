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
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;

/** US-S2-F14-003 and US-S2-F14-006 on a real PostgreSQL: moves and departures. */
class TransferAndCheckoutIT extends ResidencyIT {

  private static final String TRANSFER = "ROOM_TRANSFERRED";
  private static final String CHECK_OUT = "CHECK_OUT_RECORDED";
  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);

  @Autowired private RoomReservationProbe inactiveGuard;
  @Autowired private List<AccommodationAuditScope> scopes;

  @Test
  @Tag("AC-S2-F14-003-01")
  @Tag("AC-S2-F14-009-03")
  void aMoveClosesOneRoomAndOpensTheOtherAtTheSameInstant() {
    UUID source = resident(room);
    UUID target = room(1);
    Instant move = hanoi(MAR_1, 14);
    clock.set(move.plus(Duration.ofHours(1)));

    UUID created = transfer(source, target, move).created().assignment().id();

    assertThat(status(source)).isEqualTo("CHECKED_OUT");
    assertThat(row(source).get("end_reason")).isEqualTo("TRANSFER");
    assertThat(time(source, "checked_out_at")).isEqualTo(move);
    assertThat(time(source, "reserved_until")).isEqualTo(move);
    assertThat(status(created)).isEqualTo("CHECKED_IN");
    assertThat(time(created, "checked_in_at")).isEqualTo(move);
    assertThat(time(created, "effective_start_at")).as("not from midnight").isEqualTo(move);
    assertThat(time(created, "reserved_until")).isEqualTo(hanoi(JUL_1, 0));
    assertThat(row(created).get("previous_assignment_id")).isEqualTo(source);
    assertThat(row(created).get("application_id")).isNull();
    assertThat(row(created).get("stay_id")).isEqualTo(row(source).get("stay_id"));
    Map<String, Object> in =
        jdbc.queryForMap(
            "SELECT * FROM residency_event WHERE id = ?", event(created, "TRANSFERRED_IN"));
    assertThat(in.get("linked_event_id")).isEqualTo(event(source, "TRANSFERRED_OUT"));
    assertThat(in.get("reason")).isEqualTo("Broken heater");
    assertThat(in.get("stay_revision")).isEqualTo(3L);
    assertThat(outcomes(created)).containsExactly("TRANSFERRED");
    assertThat(outcomes(source)).containsExactly("ALLOCATED", "CHECKED_IN");
    assertThat(fixtures.auditRows(TRANSFER, in.get("id"), "SUCCESS")).hasSize(1);
    assertThat(count("clearance WHERE stay_id = '" + row(source).get("stay_id") + "'")).isZero();
  }

  @Test
  @Tag("AC-S2-F14-003-01")
  void aRevisedEndMayOnlyShortenTheStay() {
    UUID source = resident(room);
    UUID target = room(1);
    clock.set(hanoi(MAR_1, 14));
    for (LocalDate invalid : new LocalDate[] {JUL_1, MAR_1.minusDays(1)}) {
      assertRefusal(
          TRANSFER,
          source,
          "REVISED_END_INVALID",
          () -> asStaff(staff, () -> residency.transfer(source, target, null, "Move", invalid)));
    }

    UUID created =
        asStaff(staff, () -> residency.transfer(source, target, null, "Move", MAR_1))
            .created()
            .assignment()
            .id();

    assertThat(time(created, "reserved_until")).isEqualTo(hanoi(MAR_1.plusDays(1), 0));
  }

  @Test
  @Tag("AC-S2-F14-003-02")
  @Tag("BR-RM-01")
  @Tag("BR-RM-52")
  @Tag("BR-RT-22")
  void anUnusableTargetIsRefusedAndTheResidentStays() {
    UUID source = resident(room);
    clock.set(NOW);
    UUID full = room(1);
    allocated(full, studying(), LocalDate.of(2027, 5, 1), JUN_30);
    UUID closed = room(1);
    roomStatus(closed, "UNDER_MAINTENANCE");
    UUID inactiveType = fixtures.housing().room(building, "3", type(1, "INACTIVE"), SINCE);
    clock.set(hanoi(MAR_1, 14));

    refuseTransfer(source, full, "ROOM_CAPACITY_EXCEEDED");
    refuseTransfer(source, closed, "ROOM_NOT_ALLOCATABLE");
    refuseTransfer(source, inactiveType, "ROOM_NOT_ALLOCATABLE");
    refuseTransfer(source, room, "TRANSFER_TARGET_INVALID");
    assertThat(status(source)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-003-02")
  @Tag("BR-RM-01")
  @Tag("BR-RM-56")
  @Tag("BR-RT-11")
  void aTargetThatLosesABedLaterInTheStayIsRefused() {
    LocalDate may1 = LocalDate.of(2027, 5, 1);
    UUID target = room(2);
    fixtures.housing().association(target, type(1, "ACTIVE"), may1); // two beds, then one
    allocated(target);
    UUID source = resident(room);
    clock.set(hanoi(MAR_1, 14));

    refuseTransfer(source, target, "ROOM_CAPACITY_EXCEEDED");
    UUID created =
        asStaff(staff, () -> residency.transfer(source, target, null, "Move", may1.minusDays(1)))
            .created()
            .assignment()
            .id();

    assertThat(status(created)).as("two beds until then").isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-003-02")
  void aStudentStillLivingInAThirdRoomIsNotMoved() {
    UUID source = resident(room);
    LocalDate past = LocalDate.of(2027, 1, 1);
    // no command leaves a student in two rooms; the rule still holds on such legacy rows
    fixtures.assignment(room(1), studentOf(source), "CHECKED_IN", past, past.plusDays(5));
    clock.set(hanoi(MAR_1, 14));

    refuseTransfer(source, room(1), "STUDENT_ASSIGNMENT_OVERLAP");
  }

  private void refuseTransfer(UUID source, UUID target, String code) {
    assertRefusal(TRANSFER, source, code, () -> transfer(source, target, null));
  }

  @Test
  @Tag("AC-S2-F14-003-02")
  @Tag("BR-RM-01")
  void aMoveInThePastCountsWhoWasStillThere() {
    UUID single = room(1);
    UUID leaver = resident(single);
    clock.set(NOW);
    UUID source = allocated(room);
    clock.set(ARRIVAL);
    checkIn(source, null);
    clock.set(hanoi(MAR_1, 14));
    checkOut(leaver, hanoi(MAR_1, 10));

    assertRefusal(
        TRANSFER,
        source,
        "ROOM_CAPACITY_EXCEEDED",
        () -> transfer(source, single, hanoi(MAR_1, 9)));
    transfer(source, single, hanoi(MAR_1, 10));

    assertThat(peak(single)).as("one leaves at 10:00, the next arrives then").isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-003-03")
  void onlyAResidentCanBeMoved() {
    UUID target = room(4);
    UUID allocated = allocated(room);
    UUID cancelled = allocated(room);
    cancel(cancelled);
    clock.set(ARRIVAL);
    UUID left = fixtures.assignment(room, studying(), "CHECKED_OUT", SINCE, FEB_1);

    for (UUID id : List.of(allocated, cancelled, left)) {
      refuseTransfer(id, target, "ASSIGNMENT_STATE_CONFLICT");
    }
  }

  @Test
  @Tag("AC-S2-F14-003-04")
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void aMoveNeedsScopeOverBothRooms() {
    UUID source = resident(room);
    UUID elsewhere = fixtures.housing().building(5);
    UUID far =
        fixtures.housing().room(elsewhere, "3", fixtures.housing().roomType(1, SINCE), SINCE);
    UUID farOnly = staffOf(elsewhere);

    assertHidden(() -> transfer(source, far, null));
    assertHidden(() -> transfer(source, UUID.randomUUID(), null));
    assertHidden(() -> asStaff(farOnly, () -> residency.transfer(source, far, null, "Move", null)));
    inScope(staff, elsewhere);
    transfer(source, far, null);
    assertThat(status(source)).isEqualTo("CHECKED_OUT");
  }

  @Test
  @Tag("AC-S2-F14-003-04")
  @Tag("AC-S2-F14-009-06")
  void staffOfEitherBuildingSeeTheMovesAuditEntryAndOthersDoNot() {
    UUID source = resident(room);
    UUID elsewhere = fixtures.housing().building(5);
    UUID far =
        fixtures.housing().room(elsewhere, "3", fixtures.housing().roomType(1, SINCE), SINCE);
    inScope(staff, elsewhere);
    UUID created = transfer(source, far, null).created().assignment().id();
    UUID entry =
        (UUID)
            fixtures
                .auditRows(TRANSFER, event(created, "TRANSFERRED_IN"), "SUCCESS")
                .getFirst()
                .get("id");
    AccommodationAuditScope scope =
        scopes.stream().filter(s -> s.domain().equals("RESIDENCY")).findFirst().orElseThrow();

    assertThat(scope.inScope(staffOf(building), List.of(entry))).containsExactly(entry);
    assertThat(scope.inScope(staffOf(elsewhere), List.of(entry))).containsExactly(entry);
    assertThat(scope.inScope(staffOf(fixtures.housing().building(5)), List.of(entry))).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-003-01")
  void timesOutOfOrderAreRefused() {
    UUID source = resident(room);
    UUID target = room(1);

    assertRefusal(
        TRANSFER,
        source,
        "EFFECTIVE_TIME_IN_FUTURE",
        () -> transfer(source, target, ARRIVAL.plusSeconds(1)));
    assertRefusal(
        TRANSFER,
        source,
        "EFFECTIVE_TIME_OUT_OF_ORDER",
        () -> transfer(source, target, ARRIVAL.minusSeconds(1)));
    assertRefusal(
        CHECK_OUT,
        source,
        "EFFECTIVE_TIME_OUT_OF_ORDER",
        () -> checkOut(source, ARRIVAL.minusSeconds(1)));
  }

  @Test
  @Tag("AC-S2-F14-006-01")
  @Tag("AC-S2-F14-006-02")
  @Tag("AC-S2-F14-009-03")
  @Tag("BR-RM-40")
  void aDepartureFreesTheBedAtItsOwnTimeAndOpensAPendingClearance() {
    UUID single = room(1);
    UUID id = resident(single);
    clock.set(NOW);
    UUID source = allocated(room);
    clock.set(ARRIVAL);
    checkIn(source, null);
    roomStatus(single, "UNDER_MAINTENANCE");
    Instant departure = hanoi(MAR_1, 9);
    Instant recorded = hanoi(MAR_1, 11);
    clock.set(recorded);

    var result = checkOut(id, departure);

    assertThat(status(id)).isEqualTo("CHECKED_OUT");
    assertThat(row(id).get("end_reason")).isEqualTo("DEPARTURE");
    assertThat(time(id, "checked_out_at")).isEqualTo(departure);
    assertThat(time(id, "reserved_until")).isEqualTo(departure);
    assertThat(
            jdbc.queryForObject(
                "SELECT recorded_at FROM residency_event WHERE id = ?",
                java.sql.Timestamp.class,
                event(id, "CHECKED_OUT")))
        .isEqualTo(java.sql.Timestamp.from(recorded));
    Map<String, Object> clearance =
        jdbc.queryForMap("SELECT * FROM clearance WHERE id = ?", result.clearance().id());
    assertThat(clearance.get("status")).isEqualTo("PENDING");
    assertThat(clearance.get("departure_event_id")).isEqualTo(event(id, "CHECKED_OUT"));
    assertThat(clearance.get("stay_id")).isEqualTo(row(id).get("stay_id"));
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM residency_stay WHERE id = ?",
                String.class,
                row(id).get("stay_id")))
        .isEqualTo("CLOSED");
    assertThat(outcomes(id)).containsExactly("ALLOCATED", "CHECKED_IN", "CHECKED_OUT");
    assertThat(fixtures.auditRows(CHECK_OUT, id, "SUCCESS")).hasSize(1);
    roomStatus(single, "AVAILABLE");
    transfer(source, single, departure);
    assertThat(peak(single)).as("free from the departure, not the recording").isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-006-01")
  void onlyAnEarlyDepartureNeedsAReason() {
    UUID id = resident(room);
    clock.set(hanoi(JUN_30.minusDays(1), 23));
    assertRefusal(
        CHECK_OUT,
        id,
        "CHECKOUT_REASON_REQUIRED",
        () -> asStaff(staff, () -> residency.checkOut(id, null, "  ")));

    clock.set(hanoi(JUN_30, 8));
    asStaff(staff, () -> residency.checkOut(id, null, null));

    assertThat(status(id)).isEqualTo("CHECKED_OUT");
    assertRefusal(CHECK_OUT, id, "ASSIGNMENT_STATE_CONFLICT", () -> checkOut(id, null));
  }

  @Test
  @Tag("AC-S2-F14-006-06")
  void noCommandWritesAFinanceRecord() {
    UUID source = resident(room);
    List<String> tables =
        jdbc.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'"
                + " AND table_name LIKE 'finance%' AND table_name <> 'finance_student_guard'"
                + " ORDER BY 1",
            String.class);
    assertThat(tables).contains("finance_invoice");
    List<Long> before = tables.stream().map(this::count).toList();

    clock.set(hanoi(MAR_1, 9));
    UUID created = transfer(source, room(1), null).created().assignment().id();
    checkOut(created, null);

    assertThat(tables.stream().map(this::count).toList()).isEqualTo(before);
    assertThat(
            count("finance_student_guard WHERE student_account_id = '" + studentOf(created) + "'"))
        .as("the residency writes took the billing guard")
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-009-05")
  @Tag("BR-RM-06")
  @Tag("BR-RM-49")
  void theInactiveGuardReadsRowsWrittenByCommands() {
    UUID allocatedRoom = room(1);
    allocated(allocatedRoom);
    UUID cancelledRoom = room(1);
    cancel(allocated(cancelledRoom));
    UUID residentRoom = room(1);
    UUID movedTo = room(1);
    UUID resident = resident(residentRoom);

    assertThat(inactiveGuard.hasBlockingReservation(allocatedRoom, MAR_1)).isTrue();
    assertThat(inactiveGuard.hasBlockingReservation(allocatedRoom, JUL_1)).as("no-show").isFalse();
    assertThat(inactiveGuard.hasBlockingReservation(cancelledRoom, MAR_1)).isFalse();
    assertThat(inactiveGuard.hasBlockingReservation(residentRoom, JUL_1)).as("overstay").isTrue();

    UUID created = transfer(resident, movedTo, null).created().assignment().id();
    assertThat(inactiveGuard.hasBlockingReservation(residentRoom, MAR_1)).isFalse();
    assertThat(inactiveGuard.hasBlockingReservation(movedTo, MAR_1)).isTrue();
    checkOut(created, null);
    assertThat(inactiveGuard.hasBlockingReservation(movedTo, MAR_1)).isFalse();
  }
}
