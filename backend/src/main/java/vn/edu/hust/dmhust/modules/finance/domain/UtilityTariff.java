package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/**
 * Assignment-scoped effective tariffs; missing source stays absent, including zero-priced
 * utilities.
 */
public final class UtilityTariff {
  private final Clock clock;
  private final ZoneId zone;

  public record Rate(
      UUID assignmentId,
      Meter.Utility utility,
      LocalDate effectiveMonth,
      BigDecimal price,
      long revision,
      boolean cancelled) {
    public Rate {
      Objects.requireNonNull(assignmentId);
      Objects.requireNonNull(utility);
      Objects.requireNonNull(effectiveMonth);
      ExactMoney.quantity(price);
      if (effectiveMonth.getDayOfMonth() != 1 || revision < 1)
        throw new IllegalArgumentException("Invalid tariff month/revision");
    }
  }

  public UtilityTariff(Clock clock, ZoneId zone) {
    this.clock = Objects.requireNonNull(clock);
    this.zone = Objects.requireNonNull(zone);
  }

  /** Validates exact tariff input without inventing a temporary source identity. */
  public static BigDecimal validatePrice(BigDecimal price) {
    return ExactMoney.quantity(price);
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-01
  public void validateSchedule(
      LocalDate effectiveMonth, LocalDate assignmentCreatedOn, boolean initial, boolean basisUsed) {
    Objects.requireNonNull(effectiveMonth);
    Objects.requireNonNull(assignmentCreatedOn);
    LocalDate today = clock.instant().atZone(zone).toLocalDate();
    YearMonth target = YearMonth.from(effectiveMonth),
        current = YearMonth.from(today),
        created = YearMonth.from(assignmentCreatedOn);
    if (effectiveMonth.getDayOfMonth() != 1
        || assignmentCreatedOn.isAfter(today)
        || target.isBefore(created)
        || basisUsed) throw new IllegalArgumentException("Invalid or protected tariff schedule");
    if (target.isAfter(current)) return;
    if (initial && target.equals(current) && target.equals(created)) return;
    throw new IllegalArgumentException("Past/effective tariff requires explicit correction");
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  public Optional<Rate> resolve(
      UUID assignmentId, Meter.Utility utility, YearMonth month, List<Rate> rates) {
    return applicable(assignmentId, utility, month, rates);
  }

  /** A future amendment retains the original effective month and identity. */
  // TRACE: US-S2-F15-003 AC-S2-F15-003-01 AC-S2-F15-003-02
  public Rate amendFuture(
      Rate current,
      long expectedRevision,
      BigDecimal replacementPrice,
      boolean cancel,
      boolean basisUsed) {
    Objects.requireNonNull(current);
    var currentMonth = YearMonth.from(clock.instant().atZone(zone));
    if (expectedRevision != current.revision()
        || current.revision() == Long.MAX_VALUE
        || current.cancelled()
        || basisUsed
        || !YearMonth.from(current.effectiveMonth()).isAfter(currentMonth)
        || cancel != (replacementPrice == null))
      throw new IllegalArgumentException(
          "Tariff is stale, protected or amendment action is invalid");
    if (!cancel) ExactMoney.quantity(replacementPrice);
    return new Rate(
        current.assignmentId(),
        current.utility(),
        current.effectiveMonth(),
        cancel ? current.price() : replacementPrice,
        current.revision() + 1,
        cancel);
  }

  static Optional<Rate> applicable(
      UUID assignmentId, Meter.Utility utility, YearMonth month, List<Rate> rates) {
    Objects.requireNonNull(assignmentId);
    Objects.requireNonNull(utility);
    Objects.requireNonNull(month);
    var seen = new HashSet<LocalDate>();
    Rate chosen = null;
    for (Rate rate : List.copyOf(rates)) {
      if (!rate.assignmentId().equals(assignmentId) || rate.utility() != utility) continue;
      if (!seen.add(rate.effectiveMonth()))
        throw new IllegalArgumentException("Multiple current tariffs for assignment/month");
      if (!rate.cancelled()
          && !YearMonth.from(rate.effectiveMonth()).isAfter(month)
          && (chosen == null || rate.effectiveMonth().isAfter(chosen.effectiveMonth())))
        chosen = rate;
    }
    return Optional.ofNullable(chosen);
  }
}
