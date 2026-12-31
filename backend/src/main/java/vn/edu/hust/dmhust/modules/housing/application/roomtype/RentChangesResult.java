package vn.edu.hust.dmhust.modules.housing.application.roomtype;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleStatus;

/**
 * Every rent of a type, by ascending date.
 *
 * @param nextEffectiveFrom when a new change would take effect; null while one is pending
 * @param latestBilledMonth the billed month that moved that date; null when none did
 */
public record RentChangesResult(
    List<Entry> entries, LocalDate nextEffectiveFrom, YearMonth latestBilledMonth) {

  public RentChangesResult {
    entries = List.copyOf(entries);
  }

  public record Entry(long monthlyRent, LocalDate effectiveFrom, ScheduleStatus status) {}
}
