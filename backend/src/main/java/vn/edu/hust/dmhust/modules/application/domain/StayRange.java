package vn.edu.hust.dmhust.modules.application.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Requested stay dates, both inclusive (contract r2). A one-day stay has equal start and end.
 *
 * @param start the first night's date
 * @param end the last date, not before {@code start}
 */
public record StayRange(LocalDate start, LocalDate end) {

  public StayRange {
    Objects.requireNonNull(start, "start");
    Objects.requireNonNull(end, "end");
    if (start.isAfter(end)) {
      throw DomainException.validation(
          List.of(new ValidationError("stayEnd", "INVALID", "Is before stayStart.")));
    }
  }

  /** Whether this range lies inside {@code outer}; equal ends count as inside (F13-BA-02). */
  public boolean within(StayRange outer) {
    return !start.isBefore(outer.start) && !end.isAfter(outer.end);
  }

  /** Whether the two ranges share at least one date. */
  public boolean overlaps(StayRange other) {
    return !start.isAfter(other.end) && !other.start.isAfter(end);
  }
}
