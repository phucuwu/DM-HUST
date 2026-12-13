package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;

class MonthlyRoomUtilityPolicyTest {
  private final UUID room = UUID.randomUUID(), assignment = UUID.randomUUID();
  private final YearMonth month = YearMonth.of(2024, 2);
  private final Instant from = Instant.parse("2024-01-31T17:00:00Z");
  private final Instant to = Instant.parse("2024-02-29T17:00:00Z");
  private final MonthlyRoomUtilityPolicy policy = new MonthlyRoomUtilityPolicy();

  private List<RoomUtilityCharge.Segment> source() {
    var meter = Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "synthetic", null);
    return List.of(
        new RoomUtilityCharge.Segment(
            assignment,
            room,
            meter,
            from,
            to,
            UUID.randomUUID(),
            List.of(
                new RoomUtilityCharge.Observation(from, BigDecimal.ZERO, UUID.randomUUID(), null),
                new RoomUtilityCharge.Observation(to, BigDecimal.ONE, UUID.randomUUID(), null)),
            List.of(
                new UtilityTariff.Rate(
                    assignment,
                    Meter.Utility.WATER,
                    month.atDay(1),
                    new BigDecimal("100000"),
                    1,
                    false))));
  }

  @Test
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-02")
  void fullRoomDenominatorAndStableRemainderReconcileAtLeapMonthBoundary() {
    var a = UUID.fromString("00000000-0000-0000-0000-000000000001");
    var b = UUID.fromString("00000000-0000-0000-0000-000000000002");
    var c = UUID.fromString("00000000-0000-0000-0000-000000000003");
    var other = UUID.randomUUID();
    var result =
        policy.calculate(
            room,
            Meter.Utility.WATER,
            month,
            source(),
            List.of(
                new BillableNightPolicy.Stay(c, room, from, to, true),
                new BillableNightPolicy.Stay(a, room, from, to, true),
                new BillableNightPolicy.Stay(b, room, from, to, true),
                new BillableNightPolicy.Stay(other, UUID.randomUUID(), from, to, true)));
    assertThat(result.residentNights()).containsOnlyKeys(a, b, c).containsEntry(a, 29);
    assertThat(result.allocation().shares())
        .containsEntry(a, BigInteger.valueOf(33334))
        .containsEntry(b, BigInteger.valueOf(33333))
        .containsEntry(c, BigInteger.valueOf(33333));
    assertThat(result.allocation().deferred()).isZero();
  }

  @Test
  @Tag("AC-S2-F15-005-04")
  void vacantRoomChargeIsDeferredWithoutInventingResidents() {
    var result = policy.calculate(room, Meter.Utility.WATER, month, source(), List.of());
    assertThat(result.allocation().shares()).isEmpty();
    assertThat(result.allocation().deferred()).isEqualTo(BigInteger.valueOf(100000));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.calculate(room, Meter.Utility.WATER, month, List.of(), List.of()));
  }
}
