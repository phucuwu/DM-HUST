package vn.edu.hust.dmhust.modules.occupancy.application.port.read;

import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Stay;

/**
 * A scoped room and the facts applicable to the report reference. {@code roomId} is the housing
 * room, {@code null} for synthetic data.
 */
public record RoomFactsRow(
    UUID roomId,
    String building,
    int floor,
    String roomNumber,
    String roomStatus,
    String roomType,
    String typeStatus,
    Integer capacity,
    boolean reservationsKnown,
    boolean physicalKnown,
    List<Stay> stays) {
  public RoomFactsRow {
    stays = List.copyOf(stays);
  }
}
