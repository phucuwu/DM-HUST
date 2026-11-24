package vn.edu.hust.dmhust.modules.occupancy.domain.repository.read;

import java.util.List;
import vn.edu.hust.dmhust.modules.occupancy.domain.Occupancy.Stay;

/** A scoped room and the facts applicable to the report reference. */
public record RoomFacts(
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
  public RoomFacts {
    stays = List.copyOf(stays);
  }
}
