package vn.edu.hust.dmhust.modules.accommodation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules.CapacityPeriod;

/** S2-F14 T059: the skip reasons and the capacity of every interval of a stay. */
class AllocationRulesTest {

  private static final ZoneId HANOI = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final Instant NOW = Instant.parse("2027-01-10T05:00:00Z");
  private static final UUID CANDIDATE = UUID.randomUUID();
  private static final ReservationInterval STAY = days("2027-02-01", "2027-06-30");

  private static ReservationInterval days(String start, String end) {
    return ReservationInterval.ofStay(
        LocalDate.parse(start), end == null ? null : LocalDate.parse(end), HANOI);
  }

  private static RoomReservation allocated(String start, String end) {
    return new RoomReservation(UUID.randomUUID(), AssignmentStatus.ALLOCATED, days(start, end));
  }

  private static List<CapacityPeriod> beds(int beds) {
    return List.of(new CapacityPeriod(beds, days("2026-01-01", null)));
  }

  private static boolean fits(List<RoomReservation> reservations, List<CapacityPeriod> capacity) {
    return AllocationRules.fits(STAY, CANDIDATE, NOW, reservations, capacity);
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void theFirstReasonInTheClosedOrderIsTheReason() {
    assertThat(AllocationRules.skipReason(false, false, true, false))
        .contains(SkipReason.NOT_STUDYING);
    assertThat(AllocationRules.skipReason(true, false, true, false))
        .contains(SkipReason.ACCOUNT_INACTIVE);
    assertThat(AllocationRules.skipReason(true, true, true, false))
        .contains(SkipReason.OVERLAPPING_ASSIGNMENT);
    assertThat(AllocationRules.skipReason(true, true, false, false))
        .contains(SkipReason.NO_CAPACITY_FOR_STAY);
    assertThat(AllocationRules.skipReason(true, true, false, true)).isEqualTo(Optional.empty());
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  @Tag("BR-RM-01")
  @Tag("BR-RM-40")
  void simultaneousReservationsAreCountedPerInterval() {
    // Two reservations that never coincide leave a bed of two; two that do take both.
    RoomReservation first = allocated("2027-01-01", "2027-03-31");
    RoomReservation second = allocated("2027-04-01", "2027-12-31");

    assertThat(fits(List.of(first, second), beds(2))).isTrue();
    assertThat(fits(List.of(first, second), beds(1))).isFalse();
    assertThat(fits(List.of(first, allocated("2027-03-31", "2027-04-30")), beds(2))).isFalse();
    assertThat(fits(List.of(allocated("2026-09-01", "2027-01-31")), beds(1)))
        .as("ends as the stay starts")
        .isTrue();
    assertThat(fits(List.of(allocated("2027-07-01", null)), beds(1)))
        .as("starts as the stay ends")
        .isTrue();
    assertThat(fits(List.of(allocated("2027-06-30", null)), beds(1))).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  @Tag("BR-RM-56")
  @Tag("BR-RT-11")
  void aCapacityChangeDuringTheStayIsCheckedInItsOwnInterval() {
    List<CapacityPeriod> shrinks =
        List.of(
            new CapacityPeriod(2, days("2026-01-01", "2027-04-30")),
            new CapacityPeriod(1, days("2027-05-01", null)));

    assertThat(fits(List.of(allocated("2027-01-01", "2027-04-30")), shrinks)).isTrue();
    assertThat(fits(List.of(allocated("2027-01-01", "2027-05-01")), shrinks)).isFalse();
    assertThat(fits(List.of(), List.of(new CapacityPeriod(2, days("2027-02-02", null)))))
        .as("no capacity is known for the first day")
        .isFalse();
    assertThat(fits(List.of(), List.of(new CapacityPeriod(2, days("2026-01-01", "2027-06-29")))))
        .as("no capacity is known for the last day")
        .isFalse();
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  @Tag("BR-RM-01")
  void aResidentCountsUntilTheExpectedEndUnlessTheyOverstay() {
    RoomReservation resident =
        new RoomReservation(
            UUID.randomUUID(), AssignmentStatus.CHECKED_IN, days("2026-09-01", "2027-01-31"));
    Instant end = days("2026-09-01", "2027-01-31").until();

    assertThat(AllocationRules.fits(STAY, CANDIDATE, NOW, List.of(resident), beds(1))).isTrue();
    assertThat(
            AllocationRules.fits(STAY, CANDIDATE, end.minusNanos(1000), List.of(resident), beds(1)))
        .isTrue();
    assertThat(AllocationRules.fits(STAY, CANDIDATE, end, List.of(resident), beds(1)))
        .as("still there after the expected end")
        .isFalse();
    assertThat(
            AllocationRules.fits(
                STAY, resident.studentAccountId(), end, List.of(resident), beds(1)))
        .as("their own next stay")
        .isTrue();
  }
}
