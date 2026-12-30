package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.HousingFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.RentSegment;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;

/**
 * FC-5: the monthly rent over D's real C-09 adapter ({@code ReadResidencyFactsHandler}), with
 * residency made by D's own allocation, check-in, transfer, checkout, correction and reversal on
 * PostgreSQL. Revisions are keyed by stay and coverage by student, as D delivers them.
 *
 * <p>Housing has no producer on {@code main} yet (FC-6), so a flat rate per room stands in for it:
 * 3,100 VND a month in the two-bed room and 6,200 in the one-bed room, so that a March night costs
 * 100 or 200.
 */
class MonthlyRentResidencyIT extends ResidencyIT {
  private static final YearMonth FEBRUARY = YearMonth.of(2027, 2);
  private static final YearMonth MARCH = YearMonth.of(2027, 3);
  private static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);

  @Autowired private ResidencyFactsPort residencyFacts;

  private UUID single;
  private final Map<UUID, BigInteger> rates = new HashMap<>();
  private final List<Set<UUID>> housingReads = new ArrayList<>();
  private ReadMonthlyRentHandler rent;

  @BeforeEach
  void handler() {
    single = room(1);
    rates.clear();
    rates.put(room, BigInteger.valueOf(3100));
    rates.put(single, BigInteger.valueOf(6200));
    housingReads.clear();
    EffectiveHousingFactsPort housing =
        (rooms, from, to, expected) -> {
          housingReads.add(Set.copyOf(rooms));
          var segments = new ArrayList<RentSegment>();
          var coverage = new HashMap<UUID, Coverage>();
          var revisions = new HashMap<UUID, String>();
          for (UUID id : rooms) {
            segments.add(
                new RentSegment(
                    id, UUID.randomUUID(), from, to, rates.get(id), from, "h1", "rate:" + id));
            coverage.put(id, new Coverage(true, Set.of(), from, to));
            revisions.put(id, "h1");
          }
          return new HousingFactsBatch(segments, coverage, revisions);
        };
    rent = new ReadMonthlyRentHandler(residencyFacts, housing);
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  void aStayWithAMidMonthArrivalAMidnightTransferAndACheckoutIsBilledPerNightAndRoom() {
    UUID first = allocated(room);
    clock.set(hanoi(LocalDate.of(2027, 3, 5), 9));
    checkIn(first, null);
    LocalDate mar11 = LocalDate.of(2027, 3, 11);
    clock.set(hanoi(mar11, 9));
    UUID moved = transfer(first, single, hanoi(mar11, 0)).created().assignment().id();
    clock.set(hanoi(APR_1, 9));
    checkOut(moved, hanoi(LocalDate.of(2027, 3, 21), 9));
    UUID student = studentOf(first);
    UUID stay = stayOf(first);
    assertThat(stayOf(moved)).as("a transfer keeps the stay").isEqualTo(stay);

    // 5 to 10 March in the two-bed room, 11 to 20 March in the one-bed room.
    var march = rent.read(student, MARCH, Map.of(stay, revision(stay)), Map.of());
    assertThat(march.lines()).containsExactly(BigInteger.valueOf(600), BigInteger.valueOf(2000));
    assertThat(march.total()).isEqualTo(BigInteger.valueOf(2600));
    assertThat(housingReads).containsExactly(Set.of(room, single));
    assertThat(rent.read(student, MARCH, Map.of(), Map.of(room, "h1", single, "h1")).total())
        .as("unpinned, the same current stay")
        .isEqualTo(BigInteger.valueOf(2600));
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  void aHeldOnlyMonthHasNoBillableNight() {
    UUID id = allocated(room);
    clock.set(hanoi(LocalDate.of(2027, 3, 5), 9));
    checkIn(id, null);
    clock.set(hanoi(APR_1, 9));
    UUID stay = stayOf(id);

    var february = rent.read(studentOf(id), FEBRUARY, Map.of(stay, revision(stay)), Map.of());
    assertThat(february.total()).isZero();
    assertThat(february.lines()).isEmpty();
    assertThat(housingReads).as("no billed night, no price needed").isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("AC-S2-F15-005-03")
  void twoStaysOfOneStudentInOneMonthArePinnedEachByItsOwnRevision() {
    UUID student = studying();
    UUID before = allocated(room, student, FEB_1, LocalDate.of(2027, 3, 10));
    UUID after = allocated(room, student, LocalDate.of(2027, 3, 20), JUN_30);
    clock.set(ARRIVAL);
    checkIn(before, null);
    clock.set(hanoi(LocalDate.of(2027, 3, 10), 10));
    checkOut(before, hanoi(LocalDate.of(2027, 3, 10), 9));
    clock.set(hanoi(LocalDate.of(2027, 3, 20), 9));
    checkIn(after, null);
    clock.set(hanoi(APR_1, 9));
    UUID first = stayOf(before);
    UUID second = stayOf(after);
    assertThat(second).isNotEqualTo(first);

    // 1 to 9 March in the first stay, 20 to 31 March in the second.
    var both = Map.of(first, revision(first), second, revision(second));
    var march = rent.read(student, MARCH, both, Map.of());
    assertThat(march.lines()).containsExactly(BigInteger.valueOf(900), BigInteger.valueOf(1200));
    assertThat(march.total()).isEqualTo(BigInteger.valueOf(2100));
    assertThat(rent.read(student, MARCH, Map.of(), Map.of()).total())
        .isEqualTo(BigInteger.valueOf(2100));

    assertThatIllegalStateException()
        .as("a pin that leaves out the second stay is a changed scope")
        .isThrownBy(() -> rent.read(student, MARCH, Map.of(first, revision(first)), Map.of()));
    assertThatIllegalStateException()
        .as("a revision keyed by student names no stay")
        .isThrownBy(() -> rent.read(student, MARCH, Map.of(student, revision(first)), Map.of()));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void aChangedCorrectedOrReversedStayRevisionIsRefused() {
    UUID mover = resident(room(2));
    clock.set(NOW);
    UUID id = resident(room);
    clock.set(hanoi(APR_1, 9));
    checkOut(id, hanoi(LocalDate.of(2027, 3, 21), 9));
    UUID student = studentOf(id);
    UUID stay = stayOf(id);
    String billed = revision(stay);
    assertThat(rent.read(student, MARCH, Map.of(stay, billed), Map.of()).total())
        .isEqualTo(BigInteger.valueOf(2000));

    assertThatIllegalStateException()
        .isThrownBy(() -> rent.read(student, MARCH, Map.of(stay, billed + "0"), Map.of()));

    clock.set(hanoi(APR_1, 10));
    correct(event(id, "CHECKED_OUT"), hanoi(LocalDate.of(2027, 3, 11), 9));
    assertThatIllegalStateException()
        .as("the late correction moved the checkout")
        .isThrownBy(() -> rent.read(student, MARCH, Map.of(stay, billed), Map.of()));
    String corrected = revision(stay);
    assertThat(rent.read(student, MARCH, Map.of(stay, corrected), Map.of()).total())
        .isEqualTo(BigInteger.valueOf(1000));

    UUID moverStudent = studentOf(mover);
    UUID moverStay = stayOf(mover);
    String lived = revision(moverStay);
    clock.set(hanoi(APR_1, 11));
    reverse(event(mover, "CHECKED_IN"));
    assertThatIllegalStateException()
        .as("the reversed arrival changed the stay")
        .isThrownBy(() -> rent.read(moverStudent, MARCH, Map.of(moverStay, lived), Map.of()));
    assertThat(rent.read(moverStudent, MARCH, Map.of(), Map.of()).total())
        .as("a reversed arrival leaves no billable night")
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void incompleteCoverageIsRefusedNeverZeroRent() {
    UUID id = resident(room);
    UUID student = studentOf(id);
    UUID stay = stayOf(id);
    clock.set(hanoi(LocalDate.of(2027, 3, 15), 9));
    String current = revision(stay);

    assertThatIllegalStateException()
        .as("March has not ended: C-09 covers it only up to now")
        .isThrownBy(() -> rent.read(student, MARCH, Map.of(stay, current), Map.of()));
    assertThatIllegalStateException()
        .as("April has not begun")
        .isThrownBy(() -> rent.read(student, YearMonth.of(2027, 4), Map.of(), Map.of()));
    clock.set(hanoi(APR_1, 9));
    assertThatIllegalStateException()
        .as("an unknown expected stay leaves the student MISSING")
        .isThrownBy(() -> rent.read(student, MARCH, Map.of(UUID.randomUUID(), "1"), Map.of()));
    assertThat(rent.read(student, MARCH, Map.of(stay, current), Map.of()).total())
        .isEqualTo(BigInteger.valueOf(3100));
    assertThat(housingReads).containsExactly(Set.of(room));
  }

  private UUID stayOf(UUID assignment) {
    return (UUID) row(assignment).get("stay_id");
  }

  private String revision(UUID stay) {
    return jdbc.queryForObject(
        "SELECT revision::text FROM residency_stay WHERE id = ?", String.class, stay);
  }
}
