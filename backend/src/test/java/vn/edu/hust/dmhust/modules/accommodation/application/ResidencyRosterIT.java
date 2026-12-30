package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRoster;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRosterPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;

/** C-09's room roster (FC-5 full-room scope) on PostgreSQL, over D's own residency commands. */
class ResidencyRosterIT extends ResidencyIT {

  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);
  private static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);

  @Autowired private ResidencyRosterPort rosters;

  private ResidencyRoster march(UUID... rooms) {
    return rosters.readRoster(Set.of(rooms), hanoi(MAR_1, 0), hanoi(APR_1, 0));
  }

  @Test
  @Tag("AC-S2-F15-005-01")
  void everyResidentOfTheRoomIsListedWhoeverTheStudentIsAndAHeldBedIsNeverBilled() {
    UUID first = allocated(room);
    UUID second = allocated(room);
    UUID elsewhere = allocated(room(1));
    UUID empty = room(2);
    clock.set(ARRIVAL);
    checkIn(first, null);
    checkIn(elsewhere, null);
    clock.set(hanoi(LocalDate.of(2027, 3, 11), 9));
    checkIn(second, null);
    clock.set(hanoi(APR_1, 9));

    var roster = march(room, empty);

    assertThat(roster.segments())
        .extracting(
            ResidencySegment::studentId,
            ResidencySegment::status,
            ResidencySegment::heldPlace,
            ResidencySegment::from,
            ResidencySegment::toExclusive)
        .containsExactlyInAnyOrder(
            tuple(studentOf(first), "CheckedIn", false, hanoi(MAR_1, 0), hanoi(APR_1, 0)),
            tuple(
                studentOf(second),
                "Allocated",
                true,
                hanoi(MAR_1, 0),
                hanoi(LocalDate.of(2027, 3, 11), 9)),
            tuple(
                studentOf(second),
                "CheckedIn",
                false,
                hanoi(LocalDate.of(2027, 3, 11), 9),
                hanoi(APR_1, 0)));
    assertThat(roster.segments())
        .extracting(ResidencySegment::studentId)
        .doesNotContain(studentOf(elsewhere));
    assertThat(roster.coverage()).containsOnlyKeys(room, empty);
    assertThat(roster.coverage().values()).allSatisfy(c -> assertThat(c.complete()).isTrue());
    assertThat(roster.revisions().get(room)).startsWith("room-roster-v1:");
    assertThat(roster.revisions().get(empty))
        .as("an empty room is complete, with its own revision")
        .startsWith("room-roster-v1:")
        .isNotEqualTo(roster.revisions().get(room));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void theRoomRevisionMovesWithACheckoutACorrectionAndANewArrivalButNotWithAnotherRoom() {
    UUID first = allocated(room);
    UUID other = allocated(room(1));
    UUID second = allocated(room);
    clock.set(ARRIVAL);
    checkIn(first, null);
    checkIn(other, null);
    clock.set(hanoi(APR_1, 9));
    String initial = march(room).revisions().get(room);
    assertThat(march(room).revisions().get(room))
        .as("stable while nothing changes")
        .isEqualTo(initial);

    checkOut(other, hanoi(LocalDate.of(2027, 3, 15), 9));
    assertThat(march(room).revisions().get(room)).isEqualTo(initial);

    checkOut(first, hanoi(LocalDate.of(2027, 3, 21), 9));
    String afterCheckout = march(room).revisions().get(room);
    assertThat(afterCheckout).isNotEqualTo(initial);

    clock.set(hanoi(APR_1, 10));
    correct(event(first, "CHECKED_OUT"), hanoi(LocalDate.of(2027, 3, 11), 9));
    String afterCorrection = march(room).revisions().get(room);
    assertThat(afterCorrection).isNotEqualTo(afterCheckout);

    clock.set(hanoi(APR_1, 11));
    checkIn(second, hanoi(LocalDate.of(2027, 3, 25), 9));
    assertThat(march(room).revisions().get(room))
        .as("a stay that starts touching the room")
        .isNotEqualTo(afterCorrection);
  }

  @Test
  void aPeriodThatHasNotBegunIsMissingAndTheCoverageEndsNow() {
    resident(room);
    Instant now = hanoi(LocalDate.of(2027, 3, 15), 9);
    clock.set(now);

    var current = march(room);
    assertThat(current.coverage().get(room).complete()).isTrue();
    assertThat(current.coverage().get(room).toExclusive()).isEqualTo(now);

    var future =
        rosters.readRoster(Set.of(room), hanoi(APR_1, 0), hanoi(LocalDate.of(2027, 5, 1), 0));
    assertThat(future.coverage().get(room).complete()).isFalse();
    assertThat(future.coverage().get(room).reasons()).containsExactly(SourceProblem.MISSING);
    assertThat(future.segments()).isEmpty();
  }
}
