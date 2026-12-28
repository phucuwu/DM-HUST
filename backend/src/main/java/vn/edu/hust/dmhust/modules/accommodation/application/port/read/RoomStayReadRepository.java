package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.contract.ResidencyOccupancyQuery.RoomStay;

/** The query behind contract C-18; {@code roomIds} is never empty. */
public interface RoomStayReadRepository {

  Map<UUID, List<RoomStay>> staysAt(Set<UUID> roomIds, Instant at);
}
