package vn.edu.hust.dmhust.modules.housing.application.room;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.BuildingRoomsQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;

/**
 * Contract C-17: room labels for other modules, with no permission check of its own. The caller has
 * already authorized the records it labels (for S2-F14, the student's own assignments).
 */
@Service
public class ReadRoomDirectoryHandler implements RoomDirectoryQuery, BuildingRoomsQuery {

  private final RoomReadRepository rooms;

  public ReadRoomDirectoryHandler(RoomReadRepository rooms) {
    this.rooms = rooms;
  }

  // TRACE: US-S2-F14-008 AC-S2-F14-008-01
  @Override
  @Transactional(readOnly = true)
  public Map<UUID, RoomLabel> labels(Set<UUID> roomIds) {
    Objects.requireNonNull(roomIds, "roomIds");
    roomIds.forEach(id -> Objects.requireNonNull(id, "roomIds element"));
    Map<UUID, RoomLabel> labels = new LinkedHashMap<>();
    if (roomIds.isEmpty()) {
      return labels;
    }
    rooms.labels(roomIds).forEach(label -> labels.put(label.roomId(), label));
    return labels;
  }

  // TRACE: US-S2-F14-009 AC-S2-F14-009-02 BR-AUTH-04
  @Override
  @Transactional(readOnly = true)
  public Set<UUID> roomsIn(Set<UUID> buildingIds) {
    Objects.requireNonNull(buildingIds, "buildingIds");
    buildingIds.forEach(id -> Objects.requireNonNull(id, "buildingIds element"));
    return buildingIds.isEmpty() ? Set.of() : rooms.roomIdsIn(buildingIds);
  }
}
