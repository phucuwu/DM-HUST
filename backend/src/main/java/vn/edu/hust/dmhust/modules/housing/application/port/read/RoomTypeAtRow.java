package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.UUID;

/** A room's current type, capacity and rent (ERD v1 §8). */
public record RoomTypeAtRow(
    UUID roomTypeId, String roomTypeName, int capacityVersion, int bedCapacity, Long monthlyRent) {}
