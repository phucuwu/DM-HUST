package vn.edu.hust.dmhust.modules.housing.application.room;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomCapacityReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomCapacityRow;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Contract C-06: the rooms' locks and capacity facts for a reservation, with no permission check of
 * its own. The caller has already authorized the rooms.
 */
@Service
public class ReadRoomCapacityHandler implements RoomCapacityLock {

  private final RoomCapacityReadRepository rooms;
  private final BusinessCalendar calendar;

  public ReadRoomCapacityHandler(RoomCapacityReadRepository rooms, BusinessCalendar calendar) {
    this.rooms = rooms;
    this.calendar = calendar;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-06 AC-S2-F14-001-07 AC-S2-F14-001-08 BR-RM-01
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public RoomCapacityFacts lock(Set<UUID> roomIds, Instant from, Instant until) {
    Set<UUID> ids = checked(roomIds, from, until);
    rooms.lockBuildingsOf(ids);
    Set<UUID> types = typesOf(rows(ids, from, until));
    rooms.lockTypes(types);
    rooms.lockRooms(ids);
    List<RoomCapacityRow> current = rows(ids, from, until);
    if (!types.containsAll(typesOf(current))) {
      // A room type is an earlier tier than a room, so the new one cannot be locked now.
      throw new CannotAcquireLockException("A room's type changed while its lock was awaited");
    }
    return facts(current, from, until);
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-02 AC-S2-F14-001-07
  @Override
  @Transactional(readOnly = true)
  public RoomCapacityFacts read(Set<UUID> roomIds, Instant from, Instant until) {
    return facts(rows(checked(roomIds, from, until), from, until), from, until);
  }

  private static Set<UUID> checked(Set<UUID> roomIds, Instant from, Instant until) {
    Objects.requireNonNull(roomIds, "roomIds");
    if (!until.isAfter(from)) {
      throw new IllegalArgumentException("until must be after from");
    }
    return Set.copyOf(roomIds);
  }

  private List<RoomCapacityRow> rows(Set<UUID> ids, Instant from, Instant until) {
    return rooms.associations(ids, calendar.dateOf(from), calendar.dateOf(until.minusNanos(1_000)));
  }

  private static Set<UUID> typesOf(List<RoomCapacityRow> rows) {
    Set<UUID> types = new HashSet<>();
    for (RoomCapacityRow row : rows) {
      if (row.roomTypeId() != null) {
        types.add(row.roomTypeId());
      }
    }
    return types;
  }

  private RoomCapacityFacts facts(List<RoomCapacityRow> rows, Instant from, Instant until) {
    Map<UUID, List<RoomCapacityRow>> byRoom = new LinkedHashMap<>();
    rows.forEach(row -> byRoom.computeIfAbsent(row.roomId(), id -> new ArrayList<>()).add(row));
    Map<UUID, RoomFacts> facts = new HashMap<>();
    byRoom.forEach((id, associations) -> facts.put(id, room(associations, from, until)));
    return new RoomCapacityFacts(facts);
  }

  private RoomFacts room(List<RoomCapacityRow> rows, Instant from, Instant until) {
    List<TypeSegment> types = new ArrayList<>();
    List<CapacitySegment> capacity = new ArrayList<>();
    for (int i = 0; i < rows.size(); i++) {
      RoomCapacityRow row = rows.get(i);
      if (row.roomTypeId() == null) {
        continue;
      }
      Instant start = midnight(row.effectiveFrom());
      Instant end = i + 1 < rows.size() ? midnight(rows.get(i + 1).effectiveFrom()) : until;
      start = start.isBefore(from) ? from : start;
      types.add(new TypeSegment(row.roomTypeId(), row.typeStatus(), start, end));
      capacity.add(new CapacitySegment(row.bedCapacity(), start, end));
    }
    RoomCapacityRow first = rows.getFirst();
    return new RoomFacts(first.roomId(), first.buildingId(), first.roomStatus(), types, capacity);
  }

  private Instant midnight(LocalDate date) {
    return date.atStartOfDay(calendar.zone()).toInstant();
  }
}
