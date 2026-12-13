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

  private ResidencyFactsBatch resident(UUID who, String state) {
    return new ResidencyFactsBatch(
        List.of(
            new ResidencySegment(
                who, stay, room, from, end, state, true, from, "stay-1", "source-stay")),
        Map.of(student, complete),
        Map.of(student, "res-1"));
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
    var rent = handler.read(student, month, Map.of(student, "res-1"), Map.of(room, "rooms-1"));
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
        .isThrownBy(() -> stale.read(student, month, Map.of(student, "newer"), Map.of()));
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
}
