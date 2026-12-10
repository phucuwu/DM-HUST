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
  void futureAmendmentClosesAtVietnamMonthBoundaryAndCannotOverflowRevision() {
    var rate =
        new UtilityTariff.Rate(
            UUID.randomUUID(),
            Meter.Utility.WATER,
            LocalDate.of(2026, 4, 1),
            BigDecimal.ONE,
            1,
            false);
    var midnight = Instant.parse("2026-03-31T17:00:00Z");
    var before = new UtilityTariff(Clock.fixed(midnight.minusNanos(1), ZoneOffset.UTC), VN);
    assertThat(before.amendFuture(rate, 1, BigDecimal.ZERO, false, false).price()).isZero();
    var at = new UtilityTariff(Clock.fixed(midnight, ZoneOffset.UTC), VN);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> at.amendFuture(rate, 1, null, true, false));
    var exhausted =
        new UtilityTariff.Rate(
            rate.assignmentId(),
            rate.utility(),
            rate.effectiveMonth(),
            rate.price(),
            Long.MAX_VALUE,
            false);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> before.amendFuture(exhausted, Long.MAX_VALUE, null, true, false));
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void futureAmendmentRetainsIdentityAndCancellationRestoresPriorApplicableRate() {
    UUID assignment = UUID.randomUUID();
    var old =
        new UtilityTariff.Rate(
            assignment, Meter.Utility.WATER, LocalDate.of(2026, 1, 1), BigDecimal.ONE, 1, false);
    var future =
        new UtilityTariff.Rate(
            assignment, Meter.Utility.WATER, LocalDate.of(2026, 4, 1), BigDecimal.TEN, 1, false);
    var changed = p.amendFuture(future, 1, BigDecimal.ZERO, false, false);
    assertThat(changed)
        .isEqualTo(
            new UtilityTariff.Rate(
                assignment,
                Meter.Utility.WATER,
                future.effectiveMonth(),
                BigDecimal.ZERO,
                2,
                false));
    var cancelled = p.amendFuture(changed, 2, null, true, false);
    assertThat(cancelled.cancelled()).isTrue();
    assertThat(cancelled.revision()).isEqualTo(3);
    assertThat(
            p.resolve(
                assignment, Meter.Utility.WATER, YearMonth.of(2026, 4), List.of(old, cancelled)))
        .contains(old);
    assertThat(future.price()).isEqualByComparingTo("10");
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  void futureAmendmentRejectsStaleUsedEffectiveCancelledAndAmbiguousActions() {
    UUID assignment = UUID.randomUUID();
    var future =
        new UtilityTariff.Rate(
            assignment, Meter.Utility.WATER, LocalDate.of(2026, 4, 1), BigDecimal.ONE, 1, false);
    for (var call :
        List.<Runnable>of(
            () -> p.amendFuture(future, 2, BigDecimal.TEN, false, false),
            () -> p.amendFuture(future, 1, BigDecimal.TEN, false, true),
            () -> p.amendFuture(future, 1, BigDecimal.TEN, true, false),
            () -> p.amendFuture(future, 1, null, false, false),
            () -> p.amendFuture(future, 1, new BigDecimal("-1"), false, false),
            () ->
                p.amendFuture(
                    new UtilityTariff.Rate(
                        assignment,
                        Meter.Utility.WATER,
                        LocalDate.of(2026, 3, 1),
                        BigDecimal.ONE,
                        1,
                        false),
                    1,
                    BigDecimal.TEN,
                    false,
                    false),
            () ->
                p.amendFuture(
                    new UtilityTariff.Rate(
                        assignment,
                        Meter.Utility.WATER,
                        LocalDate.of(2026, 4, 1),
                        BigDecimal.ONE,
                        2,
                        true),
                    2,
                    BigDecimal.TEN,
                    false,
                    false))) assertThatIllegalArgumentException().isThrownBy(call::run);
  }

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
