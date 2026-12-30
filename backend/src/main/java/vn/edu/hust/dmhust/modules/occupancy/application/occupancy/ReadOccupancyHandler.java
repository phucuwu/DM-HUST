package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.occupancy.application.DashboardAccess;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.OccupancyReadRepository;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RoomFactsRow;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * One snapshot per report ({@code REPEATABLE READ}): the caller's buildings, the rooms with their
 * beds, and the assignments come from separate queries, and must describe the same moment.
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReadOccupancyHandler {

  private final DashboardAccess access;
  private final Optional<OccupancyReadRepository> repository;
  private final Clock clock;
  private final BusinessCalendar calendar;

  public ReadOccupancyHandler(
      DashboardAccess access,
      Optional<OccupancyReadRepository> repository,
      Clock clock,
      BusinessCalendar calendar) {
    this.access = access;
    this.repository = repository;
    this.clock = clock;
    this.calendar = calendar;
  }

  // TRACE: US-S1-F05-001 AC-S1-F05-001-01 BR-RM-40 BR-RM-52 BR-RM-56
  // TRACE: US-S1-F05-001 AC-S1-F05-001-08 BR-RM-40 BR-RM-56
  // TRACE: US-S1-F05-001 AC-S1-F05-001-09 BR-RM-40 BR-RM-56
  public OccupancyReportResult read(String building, String roomStatus) {
    var scope = access.current();
    Instant reference = clock.instant();
    if (repository.isEmpty()) {
      return unavailable(reference);
    }
    List<RoomFactsRow> facts;
    try {
      facts = repository.get().rooms(reference, scope, building, roomStatus);
    } catch (OccupancyReadRepository.Unavailable ex) {
      return unavailable(reference);
    }
    var rooms = new ArrayList<OccupancyRoomResult>();
    Map<String, OccupancyBuildingResult> buildings = new LinkedHashMap<>();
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
          new OccupancyRoomResult(
              fact.roomId(),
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
          buildings.getOrDefault(
              fact.building(), new OccupancyBuildingResult(fact.building(), 0L, 0L, 0L, 0L));
      buildings.put(fact.building(), total.add(counts));
    }
    return new OccupancyReportResult(
        reference, repository.get().source(), List.copyOf(rooms), List.copyOf(buildings.values()));
  }

  // TRACE: US-S1-F05-002 AC-S1-F05-002-02 BR-AUTH-04 BR-AUTH-49
  public RoomHistoryResult<RentHistoryResult> rents(String building) {
    var scope = access.current(Operation.ROOM_RENT_HISTORY_READ);
    return readHistory(
        source -> source.rents(scope, building).stream().map(RentHistoryResult::from).toList());
  }

  // TRACE: US-S1-F05-002 AC-S1-F05-002-03 BR-AUTH-04 BR-AUTH-49
  public RoomHistoryResult<CapacityHistoryResult> capacities(String building) {
    var scope = access.current(Operation.ROOM_CAPACITY_HISTORY_READ);
    return readHistory(source ->
        source.capacities(scope, building).stream().map(CapacityHistoryResult::from).toList());
  }

  private <T> RoomHistoryResult<T> readHistory(Function<OccupancyReadRepository, List<T>> query) {
    if (repository.isPresent()) {
      try {
        return new RoomHistoryResult<>(repository.get().source(), query.apply(repository.get()));
      } catch (OccupancyReadRepository.Unavailable unavailable) {
        return new RoomHistoryResult<>("UNAVAILABLE", List.of());
      }
    }
    return new RoomHistoryResult<>("UNAVAILABLE", List.of());
  }

  private OccupancyReportResult unavailable(Instant reference) {
    return new OccupancyReportResult(reference, "UNAVAILABLE", List.of(), List.of());
  }
}
