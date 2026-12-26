package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.UUID;

/** A room with one of its type associations; the last four are null for a room without any. */
public record RoomCapacityRow(
    UUID roomId,
    UUID buildingId,
    String roomStatus,
    UUID roomTypeId,
    String typeStatus,
    Integer bedCapacity,
    LocalDate effectiveFrom) {}
