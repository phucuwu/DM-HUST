package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.PresenceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules.CapacityPeriod;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;

/**
 * Whether a student's presence in a room fits beside everyone else's, and beside their own other
 * assignments. Every check is a fresh read under the caller's locks.
 */
@Component
public class PresenceRules {

  private final PresenceReadRepository presence;
  private final RoomCapacityLock rooms;

  public PresenceRules(PresenceReadRepository presence, RoomCapacityLock rooms) {
    this.presence = presence;
    this.rooms = rooms;
  }

  /**
   * Whether the room has a bed for {@code student} in every part of {@code added}, counting
   * residents past their expected end as still there (data-model §1). The student's own other rows
   * never compete with it: one student takes one bed.
   */
  // TRACE: US-S2-F14-003 AC-S2-F14-003-02 BR-RM-01 BR-RT-11
  // TRACE: US-S2-F14-007 AC-S2-F14-007-03
  public boolean fits(UUID roomId, UUID student, ReservationInterval added, Instant now) {
    List<RoomReservation> others = presence.othersIn(roomId, student, added.from());
    Instant until = added.until() == null ? horizon(others, added.from(), now) : added.until();
    if (!until.isAfter(added.from())) {
      return true;
    }
    RoomFacts room = rooms.read(Set.of(roomId), added.from(), until).rooms().get(roomId);
    List<CapacityPeriod> capacity =
        room == null
            ? List.of()
            : room.capacity().stream()
                .map(
                    c -> new CapacityPeriod(c.beds(), new ReservationInterval(c.from(), c.until())))
                .toList();
    return AllocationRules.fits(
        new ReservationInterval(added.from(), until), student, now, others, capacity);
  }

  /** Refuses {@code reservation} when another assignment of the student reserves part of it. */
  public void requireNoOtherReservation(
      UUID student, ReservationInterval reservation, Set<UUID> except) {
    if (presence.reservedElsewhere(student, reservation, except)) {
      throw AccommodationError.STUDENT_ASSIGNMENT_OVERLAP.exception();
    }
  }

  /** Refuses living in one room during {@code residence} while living in another. */
  // TRACE: US-S2-F14-002 AC-S2-F14-002-07
  public void requireNoOtherResidence(
      UUID student, ReservationInterval residence, Set<UUID> except) {
    if (presence.residentElsewhere(student, residence, except)) {
      throw AccommodationError.STUDENT_ASSIGNMENT_OVERLAP.exception();
    }
  }

  /** After the last known change, so that an open-ended presence is checked against all of them. */
  private static Instant horizon(List<RoomReservation> others, Instant from, Instant now) {
    return Stream.concat(
            Stream.of(from, now),
            others.stream()
                .map(RoomReservation::interval)
                .flatMap(
                    i -> i.until() == null ? Stream.of(i.from()) : Stream.of(i.from(), i.until())))
        .max(Instant::compareTo)
        .orElse(now)
        .plus(1, ChronoUnit.DAYS);
  }
}
