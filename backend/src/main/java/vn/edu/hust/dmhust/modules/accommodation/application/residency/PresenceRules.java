package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.PresenceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules.CapacityPeriod;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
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

  /** One candidate reservation to check in a batched {@link #blockedIds(List, Instant)} call. */
  public record ReservationCheck(UUID id, UUID roomId, UUID student, ReservationInterval added) {}

  /**
   * Returns the ids of checks that do not fit beside everyone else in their room, using at most one
   * occupant query and one room-capacity query across all rooms.
   */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-03 BR-RM-01 BR-RT-11
  public Set<UUID> blockedIds(List<ReservationCheck> checks, Instant now) {
    if (checks.isEmpty()) {
      return Set.of();
    }
    Set<UUID> roomIds = new HashSet<>();
    Instant minFrom = null;
    for (ReservationCheck check : checks) {
      roomIds.add(check.roomId());
      Instant from = check.added().from();
      if (minFrom == null || from.isBefore(minFrom)) {
        minFrom = from;
      }
    }
    Map<UUID, List<RoomReservation>> occupantsByRoom = presence.occupantsOf(roomIds, minFrom);

    List<PreparedCheck> active = new ArrayList<>(checks.size());
    Set<UUID> activeRooms = new HashSet<>();
    Instant rangeFrom = null;
    Instant rangeUntil = null;
    for (ReservationCheck check : checks) {
      List<RoomReservation> others = new ArrayList<>();
      for (RoomReservation candidate : occupantsByRoom.getOrDefault(check.roomId(), List.of())) {
        if (candidate.studentAccountId().equals(check.student())) {
          continue;
        }
        if (candidate.status() == AssignmentStatus.CHECKED_IN
            || candidate.interval().until() == null
            || candidate.interval().until().isAfter(check.added().from())) {
          others.add(candidate);
        }
      }
      Instant until =
          check.added().until() == null
              ? horizon(others, check.added().from(), now)
              : check.added().until();
      if (!until.isAfter(check.added().from())) {
        continue;
      }
      active.add(new PreparedCheck(check, until, others));
      activeRooms.add(check.roomId());
      if (rangeFrom == null || check.added().from().isBefore(rangeFrom)) {
        rangeFrom = check.added().from();
      }
      if (rangeUntil == null || until.isAfter(rangeUntil)) {
        rangeUntil = until;
      }
    }
    if (active.isEmpty()) {
      return Set.of();
    }
    Map<UUID, RoomFacts> roomFacts = rooms.read(activeRooms, rangeFrom, rangeUntil).rooms();
    Map<UUID, List<CapacityPeriod>> capacityByRoom = new HashMap<>();
    for (UUID roomId : activeRooms) {
      RoomFacts room = roomFacts.get(roomId);
      capacityByRoom.put(
          roomId,
          room == null
              ? List.of()
              : room.capacity().stream()
                  .map(c ->
                      new CapacityPeriod(c.beds(), new ReservationInterval(c.from(), c.until())))
                  .toList());
    }
    Set<UUID> blocked = new HashSet<>();
    for (PreparedCheck item : active) {
      ReservationCheck check = item.check();
      if (!AllocationRules.fits(
          new ReservationInterval(check.added().from(), item.until()),
          check.student(),
          now,
          item.others(),
          capacityByRoom.getOrDefault(check.roomId(), List.of()))) {
        blocked.add(check.id());
      }
    }
    return blocked;
  }

  private record PreparedCheck(
      ReservationCheck check, Instant until, List<RoomReservation> others) {}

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
