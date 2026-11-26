package vn.edu.hust.dmhust.modules.occupancy.application.occupancy;

import java.util.UUID;

public record OccupancyRoomResult(
    UUID roomId,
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
