package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.List;
import java.util.UUID;

/** The effective-dated prices of a type and types of a room, by ascending date; no lock. */
public interface ScheduleReadRepository {

  List<RentHistoryRow> rents(UUID roomTypeId);

  List<RoomTypeChangeRow> types(UUID roomId);
}
