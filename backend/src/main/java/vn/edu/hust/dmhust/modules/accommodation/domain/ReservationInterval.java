package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * The half-open reservation interval {@code [from, until)} of an assignment (data-model §1). {@code
 * until} is null for an open-ended reservation; {@code from == until} is empty and overlaps
 * nothing.
 */
public record ReservationInterval(Instant from, Instant until) {

  public ReservationInterval {
    Objects.requireNonNull(from, "from");
    if (until != null && until.isBefore(from)) {
      throw new IllegalArgumentException("until is before from");
    }
  }

  /**
   * The interval of whole business days {@code [start, endInclusive]}: from 00:00 on the first day
   * to 00:00 after the last one. A null end is open.
   */
  public static ReservationInterval ofStay(
      LocalDate start, LocalDate endInclusive, ZoneId businessZone) {
    return new ReservationInterval(
        start.atStartOfDay(businessZone).toInstant(),
        endInclusive == null
            ? null
            : endInclusive.plusDays(1).atStartOfDay(businessZone).toInstant());
  }

  public boolean contains(Instant instant) {
    return !instant.isBefore(from) && (until == null || instant.isBefore(until));
  }

  /** Whether the two intervals share an instant; touching ends do not. */
  public boolean overlaps(ReservationInterval other) {
    return !isEmpty()
        && !other.isEmpty()
        && (other.until == null || from.isBefore(other.until))
        && (until == null || other.from.isBefore(until));
  }

  private boolean isEmpty() {
    return from.equals(until);
  }
}
