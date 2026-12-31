package vn.edu.hust.dmhust.modules.housing.application.room;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleStatus;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeChangeRow;

/**
 * Every type of a room, by ascending date.
 *
 * @param nextEffectiveFrom when a new change would take effect; null while one is pending
 * @param latestBilledMonth the billed month that moved that date; null when none did
 * @param reservedBeds the most beds reserved at one time from that date on; null without a date
 */
public record RoomTypeChangesResult(
    List<Entry> entries,
    LocalDate nextEffectiveFrom,
    YearMonth latestBilledMonth,
    Integer reservedBeds) {

  public RoomTypeChangesResult {
    entries = List.copyOf(entries);
  }

  public record Entry(RoomTypeChangeRow type, ScheduleStatus status) {}
}
