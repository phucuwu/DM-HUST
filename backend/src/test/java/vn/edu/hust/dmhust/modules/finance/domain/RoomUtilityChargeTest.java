package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RoomUtilityChargeTest {
  @Test
  @Tag("AC-S2-F15-002-06")
  @Tag("AC-S2-F15-005-02")
  void pricesVerifiedFullRolloverWhenClosingRegisterExceedsOpening() {
    var wholeMonth =
        segment(
            assignment,
            meter,
            open,
            null,
            List.of(read(open, "1", null), read(close, "2", receipt)),
            List.of(rate(assignment, "1")));
    var result = policy.calculate(room, Meter.Utility.WATER, month, List.of(wholeMonth));
    assertThat(result.chargeVnd()).isEqualTo(BigInteger.valueOf(11));
    assertThat(result.segments().getFirst().quantity()).isEqualByComparingTo("11");
  }

  private final YearMonth month = YearMonth.of(2024, 2);
  private final Instant open = Instant.parse("2024-01-31T17:00:00Z");
  private final Instant swap = Instant.parse("2024-02-15T05:15:00Z");
  private final Instant close = Instant.parse("2024-02-29T17:00:00Z");
  private final UUID room = UUID.randomUUID();
  private final UUID assignment = UUID.randomUUID();
  private final Meter meter =
      Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "W", BigDecimal.TEN);
  private final UUID receipt = UUID.randomUUID();
  private final RoomUtilityCharge policy = new RoomUtilityCharge();

  private RoomUtilityCharge.Observation read(Instant at, String value, UUID rollover) {
    return new RoomUtilityCharge.Observation(at, new BigDecimal(value), receipt, rollover);
  }

  private RoomUtilityCharge.Segment segment(
      UUID id,
      Meter register,
      Instant from,
      Instant to,
      List<RoomUtilityCharge.Observation> readings,
      List<UtilityTariff.Rate> rates) {
    return new RoomUtilityCharge.Segment(id, room, register, from, to, receipt, readings, rates);
  }

  private UtilityTariff.Rate rate(UUID id, String price) {
    return new UtilityTariff.Rate(
        id, Meter.Utility.WATER, month.atDay(1), new BigDecimal(price), 1, false);
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-002-06")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-005-02")
  void addsReplacementSegmentsAtTheirOwnTariffsBeforeRounding() {
    UUID newId = UUID.randomUUID();
    var replacement =
        Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "replacement", null);
    var old =
        segment(
            assignment,
            meter,
            open.minusSeconds(100),
            swap,
            List.of(read(open, "9", null), read(swap, "0", receipt)),
            List.of(rate(assignment, "0.25")));
    var next =
        segment(
            newId,
            replacement,
            swap,
            null,
            List.of(read(swap, "17", null), read(close, "18", null)),
            List.of(rate(newId, "0.35")));
    var result = policy.calculate(room, Meter.Utility.WATER, month, List.of(next, old));
    assertThat(result.chargeVnd()).isEqualTo(BigInteger.ONE);
    assertThat(result.segments())
        .extracting(RoomUtilityCharge.PricedSegment::assignmentId)
        .containsExactly(assignment, newId);
    assertThat(result.segments().getFirst().quantity()).isEqualByComparingTo("1");
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-002-06")
  void holdsMissingCutoffsGapOverlapAndUnverifiedIntermediateRollover() {
    var rates = List.of(rate(assignment, "0"));
    var readings = List.of(read(open, "1", null), read(swap, "0", null), read(close, "2", null));
    var gap =
        segment(
            assignment,
            meter,
            open,
            swap,
            List.of(read(open, "0", null), read(swap, "0", null)),
            rates);
    for (var invalid :
        List.of(
            List.<RoomUtilityCharge.Segment>of(),
            List.of(gap),
            List.of(gap, gap),
            List.of(segment(assignment, meter, open, null, readings, rates)),
            List.of(segment(assignment, meter, open, null, List.of(read(open, "0", null)), rates)),
            List.of(
                segment(
                    assignment,
                    meter,
                    open,
                    null,
                    List.of(read(open.plusSeconds(60), "0", null), read(close, "1", null)),
                    rates)))) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> policy.calculate(room, Meter.Utility.WATER, month, invalid));
    }
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void distinguishesFreeWaterFromAbsentOrCancelledAssignmentTariff() {
    var readings = List.of(read(open, "2", null), read(close, "3", null));
    var free = segment(assignment, meter, open, null, readings, List.of(rate(assignment, "0")));
    assertThat(policy.calculate(room, Meter.Utility.WATER, month, List.of(free)).chargeVnd())
        .isZero();
    var cancelled =
        new UtilityTariff.Rate(
            assignment, Meter.Utility.WATER, month.atDay(1), BigDecimal.ONE, 2, true);
    for (var rates : List.of(List.of(rate(UUID.randomUUID(), "0")), List.of(cancelled))) {
      var unavailable = segment(assignment, meter, open, null, readings, rates);
      assertThatIllegalArgumentException()
          .isThrownBy(
              () -> policy.calculate(room, Meter.Utility.WATER, month, List.of(unavailable)));
    }
  }
}
