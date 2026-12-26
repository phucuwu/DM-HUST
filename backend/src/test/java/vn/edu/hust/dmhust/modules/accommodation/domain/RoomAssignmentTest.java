package vn.edu.hust.dmhust.modules.accommodation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The lifecycle of one assignment (S2-F14 state machine, data-model.md §0b), without a database.
 */
class RoomAssignmentTest {

  private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate START = LocalDate.of(2027, 2, 1);
  private static final LocalDate END = LocalDate.of(2027, 6, 30);
  private static final Instant FROM = START.atStartOfDay(ZONE).toInstant();
  private static final Instant UNTIL = END.plusDays(1).atStartOfDay(ZONE).toInstant();
  private static final Instant ARRIVAL = FROM.plusSeconds(9 * 3600);
  private static final UUID STAY = UUID.randomUUID();

  @Test
  @Tag("AC-S2-F14-002-01")
  @Tag("AC-S2-F14-002-05")
  void arrivalIsAcceptedFromTheFirstInstantToBeforeTheLastOne() {
    assertThat(allocated().checkIn(FROM, STAY, null).checkedInAt()).isEqualTo(FROM);
    assertThat(allocated().checkIn(UNTIL.minusSeconds(1), STAY, null).status())
        .isEqualTo(AssignmentStatus.CHECKED_IN);
    refused("ARRIVAL_OUTSIDE_RESERVATION", () -> allocated().checkIn(UNTIL, STAY, null));
    refused(
        "ARRIVAL_OUTSIDE_RESERVATION", () -> allocated().checkIn(FROM.minusSeconds(1), STAY, null));
  }

  @Test
  @Tag("AC-S2-F14-002-01")
  void arrivalKeepsTheReservationAndJoinsTheStay() {
    RoomAssignment arrived = resident();

    assertThat(arrived.reservation()).isEqualTo(new ReservationInterval(FROM, UNTIL));
    assertThat(arrived.stayId()).isEqualTo(STAY);
    assertThat(arrived.previousAssignmentId()).isNull();
  }

  @Test
  @Tag("AC-S2-F14-002-07")
  void aContinuationNamesTheAssignmentItEndsAndKeepsItsApplication() {
    RoomAssignment next = allocated();
    UUID previous = UUID.randomUUID();

    RoomAssignment arrived = next.checkIn(ARRIVAL, STAY, previous);

    assertThat(arrived.previousAssignmentId()).isEqualTo(previous);
    assertThat(arrived.applicationId()).isEqualTo(next.applicationId());
  }

  @Test
  @Tag("AC-S2-F14-006-01")
  void leavingEarlyShortensTheReservationAndLeavingLateDoesNot() {
    Instant early = ARRIVAL.plusSeconds(86_400);
    RoomAssignment left = resident().leave(early, EndReason.DEPARTURE);
    assertThat(left.status()).isEqualTo(AssignmentStatus.CHECKED_OUT);
    assertThat(left.reservation().until()).isEqualTo(early);
    assertThat(left.endReason()).isEqualTo(EndReason.DEPARTURE);

    Instant late = UNTIL.plusSeconds(3600);
    RoomAssignment overstayed = resident().leave(late, EndReason.DEPARTURE);
    assertThat(overstayed.reservation().until()).isEqualTo(UNTIL);
    assertThat(overstayed.checkedOutAt()).isEqualTo(late);
  }

  @Test
  @Tag("AC-S2-F14-006-01")
  void nobodyLeavesBeforeArriving() {
    refused(
        "EFFECTIVE_TIME_OUT_OF_ORDER",
        () -> resident().leave(ARRIVAL.minusSeconds(1), EndReason.DEPARTURE));
    assertThat(resident().leave(ARRIVAL, EndReason.DEPARTURE).checkedOutAt()).isEqualTo(ARRIVAL);
  }

  @Test
  @Tag("AC-S2-F14-006-01")
  void theLastPlannedDayIsNotAnEarlyDeparture() {
    Instant lastDay = END.atStartOfDay(ZONE).toInstant();
    assertThat(resident().endsEarly(lastDay, ZONE)).isFalse();
    assertThat(resident().endsEarly(lastDay.minusSeconds(1), ZONE)).isTrue();
  }

  @Test
  @Tag("AC-S2-F14-003-01")
  void aMoveStartsAtItsInstantInTheSameStayAndHasNoApplication() {
    Instant at = ARRIVAL.plusSeconds(86_400);
    UUID target = UUID.randomUUID();
    RoomAssignment source = resident();

    RoomAssignment moved = source.moveTo(UUID.randomUUID(), target, at, null, ZONE);

    assertThat(moved.roomId()).isEqualTo(target);
    assertThat(moved.reservation()).isEqualTo(new ReservationInterval(at, UNTIL));
    assertThat(moved.previousAssignmentId()).isEqualTo(source.id());
    assertThat(moved.stayId()).isEqualTo(STAY);
    assertThat(moved.applicationId()).isNull();
  }

  @Test
  @Tag("AC-S2-F14-003-01")
  void aRevisedEndShortensButNeverLengthensTheStay() {
    LocalDate day = LocalDate.ofInstant(ARRIVAL, ZONE);
    RoomAssignment moved =
        resident().moveTo(UUID.randomUUID(), UUID.randomUUID(), ARRIVAL, day, ZONE);
    assertThat(moved.expectedEndDate()).isEqualTo(day);

    for (LocalDate invalid : new LocalDate[] {END.plusDays(1), day.minusDays(1)}) {
      refused(
          "REVISED_END_INVALID",
          () -> resident().moveTo(UUID.randomUUID(), UUID.randomUUID(), ARRIVAL, invalid, ZONE));
    }
    refused(
        "REVISED_END_INVALID",
        () -> resident().moveTo(UUID.randomUUID(), UUID.randomUUID(), UNTIL, null, ZONE));
  }

  @Test
  @Tag("AC-S2-F14-005-02")
  @Tag("AC-S2-F14-005-03")
  void aCancellationBeforeTheStartLeavesAnEmptyReservation() {
    RoomAssignment before = allocated().cancel(FROM.minusSeconds(60), CancellationKind.STAFF);
    assertThat(before.reservation()).isEqualTo(new ReservationInterval(FROM, FROM));
    assertThat(before.reservation().overlaps(new ReservationInterval(FROM, UNTIL))).isFalse();

    RoomAssignment noShow = allocated().cancel(ARRIVAL, CancellationKind.STAFF);
    assertThat(noShow.reservation().until()).isEqualTo(ARRIVAL);
    assertThat(noShow.cancelledAt()).isEqualTo(ARRIVAL);
  }

  @Test
  @Tag("AC-S2-F14-003-03")
  @Tag("AC-S2-F14-005-01")
  @Tag("BR-RM-40")
  void eachChangeStartsFromItsOwnStateOnly() {
    RoomAssignment left = resident().leave(ARRIVAL, EndReason.DEPARTURE);
    RoomAssignment cancelled = allocated().cancel(ARRIVAL, CancellationKind.STAFF);
    for (RoomAssignment notAllocated : new RoomAssignment[] {resident(), left, cancelled}) {
      refused("ASSIGNMENT_STATE_CONFLICT", () -> notAllocated.checkIn(ARRIVAL, STAY, null));
      refused(
          "ASSIGNMENT_STATE_CONFLICT", () -> notAllocated.cancel(ARRIVAL, CancellationKind.STAFF));
    }
    for (RoomAssignment notResident : new RoomAssignment[] {allocated(), left, cancelled}) {
      refused("ASSIGNMENT_STATE_CONFLICT", () -> notResident.leave(ARRIVAL, EndReason.DEPARTURE));
      refused(
          "ASSIGNMENT_STATE_CONFLICT",
          () -> notResident.moveTo(UUID.randomUUID(), UUID.randomUUID(), ARRIVAL, null, ZONE));
    }
  }

  @Test
  @Tag("AC-S2-F14-007-04")
  @Tag("AC-S2-F14-007-05")
  @Tag("AC-S2-F14-007-06")
  void undoingAChangeRestoresTheStateBeforeIt() {
    RoomAssignment allocated = allocated();
    RoomAssignment resident = allocated.checkIn(ARRIVAL, STAY, null);
    Instant later = ARRIVAL.plusSeconds(3600);

    assertThat(resident.undoArrival()).isEqualTo(allocated);
    assertThat(resident.leave(later, EndReason.DEPARTURE).undoDeparture(ZONE)).isEqualTo(resident);
    assertThat(
            allocated.cancel(FROM.minusSeconds(60), CancellationKind.STAFF).undoCancellation(ZONE))
        .isEqualTo(allocated);
    RoomAssignment moved =
        resident.moveTo(UUID.randomUUID(), UUID.randomUUID(), later, null, ZONE).undoMove();
    assertThat(moved.status()).isEqualTo(AssignmentStatus.REVERSED);
    assertThat(moved.stayId()).isEqualTo(STAY);
    refused("ASSIGNMENT_STATE_CONFLICT", moved::undoMove);
    refused("ASSIGNMENT_STATE_CONFLICT", allocated::undoArrival);
    refused("ASSIGNMENT_STATE_CONFLICT", () -> resident.undoDeparture(ZONE));
    refused("ASSIGNMENT_STATE_CONFLICT", () -> resident.undoCancellation(ZONE));
  }

  @Test
  @Tag("AC-S2-F14-007-01")
  void aCorrectedDepartureNeverReservesPastThePlannedEnd() {
    RoomAssignment left = resident().leave(ARRIVAL.plusSeconds(60), EndReason.DEPARTURE);

    assertThat(left.departedAt(UNTIL.plusSeconds(60), ZONE).reservation().until()).isEqualTo(UNTIL);
    assertThat(left.departedAt(ARRIVAL, ZONE).reservation().until()).isEqualTo(ARRIVAL);
    refused("EFFECTIVE_TIME_OUT_OF_ORDER", () -> left.departedAt(ARRIVAL.minusSeconds(1), ZONE));
    refused("ARRIVAL_OUTSIDE_RESERVATION", () -> left.arrivedAt(UNTIL, ZONE));
  }

  private static RoomAssignment allocated() {
    return RoomAssignment.allocate(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        START,
        END,
        ZONE);
  }

  private static RoomAssignment resident() {
    return allocated().checkIn(ARRIVAL, STAY, null);
  }

  private static void refused(String code, Runnable change) {
    assertThatThrownBy(change::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.code()).isEqualTo(code));
  }
}
