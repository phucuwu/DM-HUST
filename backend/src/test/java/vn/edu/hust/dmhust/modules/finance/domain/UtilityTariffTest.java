package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class UtilityTariffTest {
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
  private final UtilityTariff p =
      new UtilityTariff(Clock.fixed(Instant.parse("2026-03-14T17:00:00Z"), ZoneOffset.UTC), VN);

  @Test
  @Tag("AC-S2-F15-003-01")
  void ordinaryChangesAreFirstDayOfFutureMonthAndUsedBasisIsProtected() {
    p.validateSchedule(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 3, 1), false, false);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            p.validateSchedule(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 1), false, false));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            p.validateSchedule(LocalDate.of(2026, 4, 2), LocalDate.of(2026, 3, 1), false, false));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            p.validateSchedule(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 3, 1), false, true));
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  void initialCreationMonthExceptionDoesNotInventAPastRateOrOverwriteUsedBasis() {
    p.validateSchedule(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 15), true, false);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            p.validateSchedule(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 15), true, false));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            p.validateSchedule(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 15), true, true));
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void selectsOneEffectiveAssignmentTariffIncludingExplicitZeroWithoutCrossAssignmentFallback() {
    var a = UUID.randomUUID();
    var b = UUID.randomUUID();
    var old =
        new UtilityTariff.Rate(
            a, Meter.Utility.WATER, LocalDate.of(2026, 1, 1), BigDecimal.ONE, 1, false);
    var zero =
        new UtilityTariff.Rate(
            a, Meter.Utility.WATER, LocalDate.of(2026, 3, 1), BigDecimal.ZERO, 1, false);
    var future =
        new UtilityTariff.Rate(
            a, Meter.Utility.WATER, LocalDate.of(2026, 4, 1), BigDecimal.TEN, 1, false);
    assertThat(p.resolve(a, Meter.Utility.WATER, YearMonth.of(2026, 3), List.of(old, zero, future)))
        .contains(zero);
    assertThat(p.resolve(b, Meter.Utility.WATER, YearMonth.of(2026, 3), List.of(old, zero)))
        .isEmpty();
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> p.resolve(a, Meter.Utility.WATER, YearMonth.of(2026, 3), List.of(zero, zero)));
  }
}
