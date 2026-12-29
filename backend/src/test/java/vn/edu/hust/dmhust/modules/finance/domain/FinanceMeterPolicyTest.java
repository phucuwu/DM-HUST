package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceMeterPolicyTest {
  @Test
  @Tag("AC-S2-F15-002-01")
  void configuredRegisterLimitsMustBePositiveWhileUnknownLimitsStayNull() {
    for (var utility : Meter.Utility.values()) {
      var unit = utility == Meter.Utility.ELECTRICITY ? "kWh" : "m3";
      for (var zero : List.of(BigDecimal.ZERO, new BigDecimal("0.000000"))) {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> Meter.create(UUID.randomUUID(), utility, unit, "M", zero));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new Meter(UUID.randomUUID(), utility, unit, "M", "m", zero));
      }
      assertThat(Meter.create(UUID.randomUUID(), utility, unit, "M", null).registerLimit())
          .isNull();
      assertThat(
              Meter.create(UUID.randomUUID(), utility, unit, "M", new BigDecimal("0.000001"))
                  .registerLimit())
          .isEqualByComparingTo("0.000001");
    }
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void normalizesIdentityWithoutDefaultLocaleOrUtf16LengthRules() {
    var m =
        Meter.create(UUID.randomUUID(), Meter.Utility.ELECTRICITY, "kWh", "  E\u0301-01  ", null);
    assertThat(m.identifier()).isEqualTo("É-01");
    assertThat(m.normalizedIdentity()).isEqualTo("é-01");
    assertThat(
            Meter.create(
                    UUID.randomUUID(), Meter.Utility.WATER, "m3", "😀".repeat(128), BigDecimal.ONE)
                .identifier()
                .codePointCount(0, 256))
        .isEqualTo(128);
    assertThat(
            Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "İ".repeat(128), null)
                .normalizedIdentity()
                .codePointCount(0, 256))
        .isEqualTo(256);
    assertThatThrownBy(() -> Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "kWh", "M", null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "x".repeat(129), null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void halfOpenReplacementDoesNotOverlapButEitherMeterCardinalityConflictDoes() {
    var meter = UUID.randomUUID();
    var otherMeter = UUID.randomUUID();
    var room = UUID.randomUUID();
    var otherRoom = UUID.randomUUID();
    var start = Instant.parse("2026-01-01T00:00:00Z");
    var split = start.plusSeconds(86400);
    var p = new MeterAssignmentPolicy();
    var old =
        new MeterAssignmentPolicy.Assignment(meter, room, Meter.Utility.ELECTRICITY, start, split);
    p.validate(
        new MeterAssignmentPolicy.Assignment(
            otherMeter, room, Meter.Utility.ELECTRICITY, split, null),
        List.of(old));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            p.validate(
                new MeterAssignmentPolicy.Assignment(
                    otherMeter, room, Meter.Utility.ELECTRICITY, start, null),
                List.of(old)));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            p.validate(
                new MeterAssignmentPolicy.Assignment(
                    meter, otherRoom, Meter.Utility.ELECTRICITY, start, null),
                List.of(old)));
    p.validate(
        new MeterAssignmentPolicy.Assignment(otherMeter, room, Meter.Utility.WATER, start, null),
        List.of(old));
  }
}
