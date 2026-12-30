package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;

import java.math.BigInteger;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.contract.*;

class ReadMonthlyRentHandlerTest {
  private final UUID student = UUID.randomUUID(),
      stay = UUID.randomUUID(),
      room = UUID.randomUUID(),
      type = UUID.randomUUID();
  private final YearMonth month = YearMonth.of(2024, 2);
  private final Instant from = Instant.parse("2024-01-31T17:00:00Z"),
      end = Instant.parse("2024-02-29T17:00:00Z");
  private final Coverage complete = new Coverage(true, Set.of(), from, end);

  /**
   * C-09 as D delivers it (FC-5): coverage keyed by student, revisions keyed by stay, and a held
   * place only on an {@code Allocated} segment.
   */
  private ResidencyFactsBatch resident(UUID who, String state) {
    return new ResidencyFactsBatch(
        List.of(
            new ResidencySegment(
                who,
                stay,
                room,
                from,
                end,
                state,
                "Allocated".equals(state),
                from,
                "stay-1",
                "source-stay")),
        Map.of(student, complete),
        Map.of(stay, "stay-1"));
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("BR-RT-04")
  @Tag("BR-RT-09")
  @Tag("BR-RT-14")
  void consumesHistoricRoomRateAtTheLeftLimitOfMidnightAndReconcilesRent() {
    Instant change = Instant.parse("2024-02-14T17:00:00Z");
    var housing =
        new HousingFactsBatch(
            List.of(
                new RentSegment(
                    room, type, from, change, BigInteger.valueOf(2900), from, "rate1", "r1"),
                new RentSegment(
                    room, type, change, end, BigInteger.valueOf(5800), change, "rate2", "r2")),
            Map.of(room, complete),
            Map.of(room, "rooms-1"));
    var handler =
        new ReadMonthlyRentHandler(
            (ids, a, b, revs) -> resident(student, "CheckedIn"), (ids, a, b, revs) -> housing);
    var rent = handler.read(student, month, Map.of(stay, "stay-1"), Map.of(room, "rooms-1"));
    assertThat(rent.total()).isEqualTo(BigInteger.valueOf(4400));
    assertThat(rent.lines()).containsExactly(BigInteger.valueOf(1400), BigInteger.valueOf(3000));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void missingCoverageStaleSourceAndForeignStudentCannotBecomeZeroRent() {
    var missing = new ResidencyFactsBatch(List.of(), Map.of(), Map.of());
    for (var batch :
        List.of(
            missing, resident(UUID.randomUUID(), "CheckedIn"), resident(student, "unexpected"))) {
      var handler =
          new ReadMonthlyRentHandler(
              (ids, a, b, revs) -> batch,
              (ids, a, b, revs) -> {
                throw new AssertionError("Unexpected housing request");
              });
      assertThatIllegalStateException()
          .isThrownBy(() -> handler.read(student, month, Map.of(), Map.of()));
    }
    var stale =
        new ReadMonthlyRentHandler(
            (ids, a, b, revs) -> resident(student, "CheckedIn"),
            (ids, a, b, revs) -> {
              throw new AssertionError("Unexpected housing request");
            });
    assertThatIllegalStateException()
        .isThrownBy(() -> stale.read(student, month, Map.of(stay, "newer"), Map.of()));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void unpricedOrAmbiguousBilledNightBlocksEntireResult() {
    var rate = new RentSegment(room, type, from, end, BigInteger.ONE, from, "revision", "rate");
    for (var rates : List.of(List.<RentSegment>of(), List.of(rate, rate))) {
      var handler =
          new ReadMonthlyRentHandler(
              (ids, a, b, revs) -> resident(student, "CheckedIn"),
              (ids, a, b, revs) ->
                  new HousingFactsBatch(rates, Map.of(room, complete), Map.of(room, "h1")));
      assertThatIllegalStateException()
          .isThrownBy(() -> handler.read(student, month, Map.of(), Map.of()));
    }
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void revisionsAreKeyedByStayAndAStudentKeyOrAnUnpinnedStayIsRefused() {
    var noHousing =
        (EffectiveHousingFactsPort)
            (ids, a, b, revs) -> {
              throw new AssertionError("Unexpected housing request");
            };
    var held =
        new ReadMonthlyRentHandler((ids, a, b, revs) -> resident(student, "Allocated"), noHousing);
    assertThat(held.read(student, month, Map.of(stay, "stay-1"), Map.of()).total())
        .as("a held-only month has no billable night")
        .isZero();
    // The old student-keyed pin names no stay of the answer.
    assertThatIllegalStateException()
        .isThrownBy(() -> held.read(student, month, Map.of(student, "stay-1"), Map.of()));

    UUID second = UUID.randomUUID();
    var twoStays =
        new ResidencyFactsBatch(
            resident(student, "Allocated").facts(),
            Map.of(student, complete),
            Map.of(stay, "stay-1", second, "stay-2"));
    var grown = new ReadMonthlyRentHandler((ids, a, b, revs) -> twoStays, noHousing);
    assertThatIllegalStateException()
        .as("a stay the caller did not pin changes the scope")
        .isThrownBy(() -> grown.read(student, month, Map.of(stay, "stay-1"), Map.of()));

    for (var wrong :
        List.of(
            new ResidencySegment(
                student, stay, room, from, end, "CheckedIn", true, from, "stay-1", "s"),
            new ResidencySegment(
                student, stay, room, from, end, "Allocated", false, from, "stay-1", "s"),
            new ResidencySegment(
                student, stay, room, from, end, "CheckedOut", false, from, "stay-1", "s"),
            new ResidencySegment(
                student, second, room, from, end, "CheckedIn", false, from, "stay-1", "s"),
            new ResidencySegment(
                student, stay, room, from, end, "CheckedIn", false, from, "stay-0", "s"))) {
      var batch =
          new ResidencyFactsBatch(
              List.of(wrong), Map.of(student, complete), Map.of(stay, "stay-1"));
      var handler = new ReadMonthlyRentHandler((ids, a, b, revs) -> batch, noHousing);
      assertThatIllegalStateException()
          .isThrownBy(() -> handler.read(student, month, Map.of(), Map.of()));
    }
  }
}
