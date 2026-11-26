package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

public record RoomRow(
    UUID id,
    UUID buildingId,
    String buildingCode,
    String floor,
    String roomNumber,
    RoomStatus status,
    UUID roomTypeId,
    String roomTypeName,
    int capacityVersion,
    int bedCapacity,
    Long monthlyRent,
    long version) {}
