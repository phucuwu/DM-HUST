package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;

class MeterReplacementPolicyTest {
  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void finiteAssignmentReplacementRetainsItsEndAndAllowsTheActualNextAssignment() {
    var end = at.plusSeconds(60);
    var finite = new Assignment(oldMeter.id(), room, Meter.Utility.WATER, current.from(), end);
    var next = new Assignment(UUID.randomUUID(), room, Meter.Utility.WATER, end, null);
    var result =
        policy.validate(
            finite,
            oldMeter,
            newMeter,
            at,
            reading(oldMeter, at, "99"),
            reading(newMeter, at, "2"),
            List.of(next),
            true);
    assertThat(result.closed().to()).isEqualTo(at);
    assertThat(result.opened())
        .isEqualTo(new Assignment(newMeter.id(), room, Meter.Utility.WATER, at, end));
    assertThat(finite.to()).isEqualTo(end);
    var atEndPolicy = new MeterReplacementPolicy(Clock.fixed(end, ZoneOffset.UTC));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            atEndPolicy.validate(
                finite,
                oldMeter,
                newMeter,
                end,
                reading(oldMeter, end, "99"),
                reading(newMeter, end, "2"),
                List.of(next),
                true));
  }

  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");
  private final UUID room = UUID.randomUUID();
  private final Meter oldMeter =
      Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "Old", new BigDecimal("100"));
  private final Meter newMeter =
      Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "New", new BigDecimal("100"));
  private final Assignment current =
      new Assignment(oldMeter.id(), room, Meter.Utility.WATER, at.minusSeconds(60), null);
  private final MeterReplacementPolicy policy =
      new MeterReplacementPolicy(Clock.fixed(at, ZoneOffset.UTC));

  private MeterReadingPolicy.Reading reading(Meter meter, Instant time, String value) {
    return new MeterReadingPolicy.Reading(meter.id(), time, new BigDecimal(value), meter.unit());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void replacementKeepsIndependentRegistersAndExactlyAdjacentAssignments() {
    var result =
        policy.validate(
            current,
            oldMeter,
            newMeter,
            at,
            reading(oldMeter, at, "99"),
            reading(newMeter, at, "2"),
            List.of(),
            true);
    assertThat(result.closed())
        .isEqualTo(new Assignment(oldMeter.id(), room, Meter.Utility.WATER, current.from(), at));
    assertThat(result.opened())
        .isEqualTo(new Assignment(newMeter.id(), room, Meter.Utility.WATER, at, null));
    assertThat(current.to()).isNull();
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void missingEvidenceWrongBoundaryRegisterAndCompetingAssignmentCannotPass() {
    var finalReading = reading(oldMeter, at, "99");
    var opening = reading(newMeter, at, "2");
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.validate(
                current, oldMeter, newMeter, at, finalReading, opening, List.of(), false));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.validate(
                current,
                oldMeter,
                newMeter,
                at,
                finalReading,
                reading(newMeter, at.minusSeconds(1), "2"),
                List.of(),
                true));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.validate(
                current,
                oldMeter,
                newMeter,
                at,
                finalReading,
                reading(newMeter, at, "100"),
                List.of(),
                true));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.validate(
                current,
                oldMeter,
                newMeter,
                at,
                finalReading,
                opening,
                List.of(
                    new Assignment(
                        newMeter.id(),
                        UUID.randomUUID(),
                        Meter.Utility.WATER,
                        at.minusSeconds(1),
                        null)),
                true));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.validate(
                current, oldMeter, oldMeter, at, finalReading, finalReading, List.of(), true));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.validate(
                current,
                oldMeter,
                newMeter,
                at.plusNanos(1),
                finalReading,
                opening,
                List.of(),
                true));
  }
}
