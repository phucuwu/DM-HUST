package vn.edu.hust.dmhust.modules.housing.application;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

/** Where an effective-dated entry stands today. */
public enum ScheduleStatus {
  PAST,
  CURRENT,
  PENDING;

  /** The status of each date, in the ascending order given. */
  public static List<ScheduleStatus> of(List<LocalDate> effectiveFrom, LocalDate today) {
    long started = effectiveFrom.stream().filter(date -> !date.isAfter(today)).count();
    return IntStream.range(0, effectiveFrom.size())
        .mapToObj(i -> i >= started ? PENDING : i == started - 1 ? CURRENT : PAST)
        .toList();
  }
}
