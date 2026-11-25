package vn.edu.hust.dmhust.modules.occupancy.application.dashboard.query;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.occupancy.application.DashboardAccess;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy;
import vn.edu.hust.dmhust.modules.occupancy.domain.repository.read.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

@Service
public class ReadDashboardHandler {
  private final DashboardAccess access;
  private final Optional<OccupancySource> source;
  private final Clock clock;
  private final BusinessCalendar calendar;

  public ReadDashboardHandler(
      DashboardAccess access,
      Optional<OccupancySource> source,
      Clock clock,
      BusinessCalendar calendar) {
    this.access = access;
    this.source = source;
    this.clock = clock;
    this.calendar = calendar;
  }

  public record Room(
      @com.fasterxml.jackson.annotation.JsonInclude(
              com.fasterxml.jackson.annotation.JsonInclude.Include.ALWAYS)
          java.util.UUID roomId,
      String building,
      int floor,
      String roomNumber,
      String roomStatus,
      String roomType,
      String typeStatus,
      Integer totalBeds,
      Integer reserved,
      Integer physical,
      Integer freeCapacity,
      Boolean allocatableNow) {}

  public record Building(
      String building, Long totalBeds, Long reserved, Long physical, Long freeCapacity) {
    Building add(Occupancy.Counts room) {
      return new Building(
          building,
          sum(totalBeds, room.totalBeds()),
          sum(reserved, room.reserved()),
          sum(physical, room.physical()),
          sum(freeCapacity, room.freeCapacity()));
    }

    private static Long sum(Long total, Integer count) {
      return total == null || count == null ? null : total + count;
    }
  }

  public record Report(
      Instant reference, String source, List<Room> rooms, List<Building> buildings) {}

  // TRACE: US-S1-F05-001 AC-S1-F05-001-01 BR-RM-40 BR-RM-52 BR-RM-56
  // TRACE: US-S1-F05-001 AC-S1-F05-001-08 BR-RM-40 BR-RM-56
  // TRACE: US-S1-F05-001 AC-S1-F05-001-09 BR-RM-40 BR-RM-56
  public Report read(String building, String roomStatus) {
    var scope = access.current();
    Instant reference = clock.instant();
    if (source.isEmpty()) return unavailable(reference);
    List<RoomFacts> facts;
    try {
      facts =
          source.get().rooms(reference, scope.accountId(), scope.campus(), building, roomStatus);
    } catch (OccupancySource.Unavailable ex) {
      return unavailable(reference);
    }
    var rooms = new ArrayList<Room>();
    Map<String, Building> buildings = new LinkedHashMap<>();
    for (var fact : facts) {
      var counts =
          Occupancy.count(
              reference,
              calendar.zone(),
              fact.capacity(),
              fact.roomStatus(),
              fact.typeStatus(),
              fact.reservationsKnown(),
              fact.physicalKnown(),
              fact.stays());
      rooms.add(
          new Room(
              null,
              fact.building(),
              fact.floor(),
              fact.roomNumber(),
              fact.roomStatus(),
              fact.roomType(),
              fact.typeStatus(),
              counts.totalBeds(),
              counts.reserved(),
              counts.physical(),
              counts.freeCapacity(),
              counts.allocatableNow()));
      var total =
          buildings.getOrDefault(fact.building(), new Building(fact.building(), 0L, 0L, 0L, 0L));
      buildings.put(fact.building(), total.add(counts));
    }
    return new Report(
        reference, "SYNTHETIC_DEV_ONLY", List.copyOf(rooms), List.copyOf(buildings.values()));
  }

  private Report unavailable(Instant reference) {
    return new Report(reference, "UNAVAILABLE", List.of(), List.of());
  }
}
