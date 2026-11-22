package vn.edu.hust.dmhust.modules.occupancy.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Point-in-time measures from effective facts supplied by the read source. */
public final class Occupancy {
  private Occupancy() {}

  public record Stay(
      Instant start,
      LocalDate expectedEnd,
      Instant checkedIn,
      Instant checkedOut,
      Instant cancelled) {
    private boolean ended(Instant reference) {
      return occurred(checkedOut, reference) || occurred(cancelled, reference);
    }

    private boolean physicallyPresent(Instant reference) {
      return occurred(checkedIn, reference) && !ended(reference);
    }

    private boolean reserves(Instant reference, LocalDate businessDate) {
      if (ended(reference)) return false;
      if (occurred(checkedIn, reference)) return true;
      return occurred(start, reference)
          && (expectedEnd == null || !businessDate.isAfter(expectedEnd));
    }

    private static boolean occurred(Instant event, Instant reference) {
      return event != null && !event.isAfter(reference);
    }
  }

  public record Counts(
      Integer totalBeds,
      Integer reserved,
      Integer physical,
      Integer freeCapacity,
      Boolean allocatableNow) {}

  // TRACE: US-S1-F05-001 AC-S1-F05-001-02 BR-RM-40
  // TRACE: US-S1-F05-001 AC-S1-F05-001-04 BR-RM-01 BR-RM-40 BR-RM-52
  // TRACE: US-S1-F05-001 AC-S1-F05-001-05 BR-RM-01 BR-RM-40
  // TRACE: US-S1-F05-001 AC-S1-F05-001-07 BR-RM-52 BR-RT-22
  // TRACE: US-S1-F05-001 AC-S1-F05-001-09 BR-RM-40 BR-RM-56
  public static Counts count(
      Instant reference,
      ZoneId zone,
      Integer capacity,
      String roomStatus,
      String typeStatus,
      boolean reservationsKnown,
      boolean physicalKnown,
      List<Stay> stays) {
    LocalDate businessDate = reference.atZone(zone).toLocalDate();
    int reserved = 0;
    int occupied = 0;
    for (Stay stay : stays) {
      if (stay.reserves(reference, businessDate)) reserved++;
      if (stay.physicallyPresent(reference)) occupied++;
    }
    Integer free = capacity != null && reservationsKnown ? Math.max(0, capacity - reserved) : null;
    Boolean eligible = null;
    if ((roomStatus != null && !"Available".equals(roomStatus))
        || (typeStatus != null && !"Active".equals(typeStatus))
        || Integer.valueOf(0).equals(free)) {
      eligible = false;
    } else if (free != null && roomStatus != null && typeStatus != null) {
      eligible = true;
    }
    return new Counts(
        capacity,
        reservationsKnown ? reserved : null,
        physicalKnown ? occupied : null,
        free,
        eligible);
  }
}
