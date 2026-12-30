package vn.edu.hust.dmhust.modules.occupancy.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.contract.ResidencyOccupancyQuery;
import vn.edu.hust.dmhust.modules.accommodation.contract.ResidencyOccupancyQuery.RoomStay;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.InventoryRoom;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.Selection;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.CapacityHistoryRow;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.OccupancyReadRepository;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.OccupancyScope;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RentHistoryRow;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.RoomFactsRow;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Stay;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * The real source of the dashboard: rooms from housing and assignments from accommodation, by their
 * contracts (S2-F14 C-18). It is the source unless the synthetic fixture is asked for; where the
 * fixture is asked for but not allowed, there is no source at all, so demonstration records are
 * never served in its place.
 */
@Repository
@ConditionalOnProperty(
    name = "dms.occupancy.synthetic",
    havingValue = "false",
    matchIfMissing = true)
public class LiveOccupancyReadRepositoryAdapter implements OccupancyReadRepository {

  private final RoomInventoryQuery inventory;
  private final ResidencyOccupancyQuery residency;
  private final AccommodationScope staffScope;
  private final BusinessCalendar calendar;

  public LiveOccupancyReadRepositoryAdapter(
      RoomInventoryQuery inventory,
      ResidencyOccupancyQuery residency,
      AccommodationScope staffScope,
      BusinessCalendar calendar) {
    this.inventory = inventory;
    this.residency = residency;
    this.staffScope = staffScope;
    this.calendar = calendar;
  }

  @Override
  public String source() {
    return "LIVE";
  }

  // TRACE: US-S1-F05-001 AC-S1-F05-001-01 BR-RM-40 BR-RM-52 BR-RM-56
  // TRACE: US-S1-F05-001 AC-S1-F05-001-06 BR-RM-39 BR-RM-56 BR-RT-19
  // TRACE: US-S1-F05-002 AC-S1-F05-002-05 BR-AUTH-04 BR-AUTH-49
  @Override
  public List<RoomFactsRow> rooms(
      Instant reference, OccupancyScope scope, String building, String roomStatus) {
    LocalDate day = LocalDate.ofInstant(reference, calendar.zone());
    List<InventoryRoom> rooms = inventory.rooms(selection(scope, building), roomStatus, day);
    var stays =
        residency.staysAt(
            rooms.stream().map(InventoryRoom::roomId).collect(Collectors.toSet()), reference);
    return rooms.stream()
        .map(room ->
            new RoomFactsRow(
                room.roomId(),
                room.building(),
                room.floor(),
                room.roomNumber(),
                room.roomStatus(),
                room.roomType(),
                room.typeStatus(),
                room.beds(),
                true,
                true,
                stays.getOrDefault(room.roomId(), List.of()).stream()
                    .map(LiveOccupancyReadRepositoryAdapter::stay)
                    .toList()))
        .toList();
  }

  // TRACE: US-S1-F05-002 AC-S1-F05-002-02 BR-AUTH-04 BR-AUTH-49
  @Override
  public List<RentHistoryRow> rents(OccupancyScope scope, String building) {
    return inventory.rents(selection(scope, building)).stream()
        .map(rent ->
            new RentHistoryRow(
                rent.building(),
                rent.floor(),
                rent.roomNumber(),
                rent.roomType(),
                startOf(rent.effectiveFrom()),
                BigDecimal.valueOf(rent.monthlyRent())))
        .toList();
  }

  // TRACE: US-S1-F05-002 AC-S1-F05-002-03 BR-AUTH-04 BR-AUTH-49
  @Override
  public List<CapacityHistoryRow> capacities(OccupancyScope scope, String building) {
    return inventory.beds(selection(scope, building)).stream()
        .map(beds ->
            new CapacityHistoryRow(
                beds.building(),
                beds.floor(),
                beds.roomNumber(),
                beds.roomType(),
                startOf(beds.effectiveFrom()),
                beds.beds()))
        .toList();
  }

  private Selection selection(OccupancyScope scope, String building) {
    return scope.campus()
        ? Selection.campus(building)
        : Selection.within(staffScope.of(scope.accountId()).buildings(), building);
  }

  private Instant startOf(LocalDate day) {
    return day.atStartOfDay(calendar.zone()).toInstant();
  }

  private static Stay stay(RoomStay stay) {
    return new Stay(
        stay.start(), stay.expectedEnd(), stay.checkedIn(), stay.checkedOut(), stay.cancelled());
  }
}
