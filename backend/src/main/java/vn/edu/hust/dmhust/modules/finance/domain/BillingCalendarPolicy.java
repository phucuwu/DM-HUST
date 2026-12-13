package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.time.*;
import java.util.*;

/** Injected business clock; no machine-local timezone or advance estimated issuance. */
public final class BillingCalendarPolicy {
  private final Clock clock;
  private final ZoneId zone;

  public BillingCalendarPolicy(Clock clock, ZoneId zone) {
    this.clock = Objects.requireNonNull(clock);
    this.zone = Objects.requireNonNull(zone);
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-01
  public void validateIssue(YearMonth month, LocalDate due) {
    Objects.requireNonNull(month);
    Objects.requireNonNull(due);
    LocalDate today = clock.instant().atZone(zone).toLocalDate();
    if (!month.isBefore(YearMonth.from(today)))
      throw new IllegalArgumentException("Month has not ended");
    if (due.isBefore(today)) throw new IllegalArgumentException("Due date precedes issuance");
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-01
  public boolean isOverdue(LocalDate due) {
    return clock.instant().atZone(zone).toLocalDate().isAfter(Objects.requireNonNull(due));
  }
}
