package vn.edu.hust.dmhust.modules.accommodation.application.occupancy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomStayReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.contract.ResidencyOccupancyQuery;

/** Contract C-18, with no permission check of its own. */
@Service
public class ReadRoomStayHandler implements ResidencyOccupancyQuery {

  private final RoomStayReadRepository stays;

  public ReadRoomStayHandler(RoomStayReadRepository stays) {
    this.stays = stays;
  }

  @Override
  @Transactional(readOnly = true)
  public Map<UUID, List<RoomStay>> staysAt(Set<UUID> roomIds, Instant at) {
    Objects.requireNonNull(at, "at");
    return roomIds.isEmpty() ? Map.of() : stays.staysAt(roomIds, at);
  }
}
