package vn.edu.hust.dmhust.modules.accommodation.application.authorization;

import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.contract.BuildingRoomsQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** What a staff member may see: the rooms of their current buildings (contract C-04). */
@Component
public class StaffScope {

  private final AccommodationScope scopes;
  private final RoomDirectoryQuery directory;
  private final BuildingRoomsQuery buildingRooms;

  public StaffScope(
      AccommodationScope scopes, RoomDirectoryQuery directory, BuildingRoomsQuery buildingRooms) {
    this.scopes = scopes;
    this.directory = directory;
    this.buildingRooms = buildingRooms;
  }

  /** The room, or NOT_FOUND when it is missing or outside the member's buildings. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-02 BR-AUTH-04
  public RoomLabel room(UUID staff, UUID roomId) {
    RoomLabel room = directory.labels(Set.of(roomId)).get(roomId);
    if (room == null || !scopes.of(staff).includes(room.buildingId())) {
      throw DomainException.notFound();
    }
    return room;
  }

  /** Every room of the member's buildings, narrowed to {@code buildingId} unless it is null. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-02 BR-AUTH-04
  public Set<UUID> rooms(UUID staff, UUID buildingId) {
    AccommodationScope.Scope scope = scopes.of(staff);
    if (buildingId == null) {
      return buildingRooms.roomsIn(scope.buildings());
    }
    return scope.includes(buildingId) ? buildingRooms.roomsIn(Set.of(buildingId)) : Set.of();
  }
}
