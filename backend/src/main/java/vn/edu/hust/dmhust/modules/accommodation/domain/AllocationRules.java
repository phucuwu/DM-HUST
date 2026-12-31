package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Whether a candidate qualifies for a room (US-S2-F14-001). Preferences and gender are not inputs:
 * neither ever blocks an allocation (AC-S2-F14-001-03).
 */
public final class AllocationRules {

  /** The room's bed capacity during {@code interval}. */
  public record CapacityPeriod(int beds, ReservationInterval interval) {}

  private AllocationRules() {}

  /** The first reason, in the order of {@link SkipReason}, that disqualifies; empty when none. */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-02
  public static Optional<SkipReason> skipReason(
      boolean studying, boolean accountActive, boolean overlapping, boolean fits) {
    if (!studying) {
      return Optional.of(SkipReason.NOT_STUDYING);
    }
    if (!accountActive) {
      return Optional.of(SkipReason.ACCOUNT_INACTIVE);
    }
    if (overlapping) {
      return Optional.of(SkipReason.OVERLAPPING_ASSIGNMENT);
    }
    return fits ? Optional.empty() : Optional.of(SkipReason.NO_CAPACITY_FOR_STAY);
  }

  /**
   * Whether one more bed for {@code candidate} over {@code stay} stays within the capacity in every
   * interval where a reservation or the capacity changes. An instant without a known capacity has
   * no bed.
   */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-07 AC-S2-F14-001-11 BR-RM-01 BR-RM-40 BR-RM-56 BR-RT-11
  public static boolean fits(
      ReservationInterval stay,
      UUID candidate,
      Instant now,
      List<RoomReservation> reservations,
      List<CapacityPeriod> capacity) {
    List<ReservationInterval> taken =
        reservations.stream().map(r -> r.occupies(candidate, now)).toList();
    // The count grows only where a reservation starts, and the capacity changes only where a period
    // starts or ends, so these instants cover every interval.
    TreeSet<Instant> changes = new TreeSet<>();
    changes.add(stay.from());
    taken.forEach(t -> changes.add(t.from()));
    capacity.forEach(c -> {
      changes.add(c.interval().from());
      if (c.interval().until() != null) {
        changes.add(c.interval().until());
      }
    });
    return changes.stream()
        .filter(stay::contains)
        .allMatch(at -> taken.stream().filter(t -> t.contains(at)).count() < beds(capacity, at));
  }

  /** The most beds taken at one instant from {@code from} on, whoever asks. */
  // TRACE: US-S1-F04-009 AC-S1-F04-009-02 BR-RM-43
  public static int peak(Instant from, Instant now, List<RoomReservation> reservations) {
    List<ReservationInterval> taken =
        reservations.stream().map(r -> r.occupies(null, now)).toList();
    TreeSet<Instant> changes = new TreeSet<>();
    changes.add(from);
    taken.stream().map(ReservationInterval::from).filter(from::isBefore).forEach(changes::add);
    return changes.stream()
        .mapToInt(at -> (int) taken.stream().filter(t -> t.contains(at)).count())
        .max()
        .orElse(0);
  }

  private static int beds(List<CapacityPeriod> capacity, Instant at) {
    return capacity.stream()
        .filter(c -> c.interval().contains(at))
        .mapToInt(CapacityPeriod::beds)
        .findFirst()
        .orElse(0);
  }
}
