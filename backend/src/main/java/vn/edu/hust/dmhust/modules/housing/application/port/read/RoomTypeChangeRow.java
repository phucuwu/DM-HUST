package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.UUID;

/** One type of a room with its fixed capacity version, from {@code effectiveFrom} on. */
public record RoomTypeChangeRow(
    UUID roomTypeId,
    String roomTypeName,
    int capacityVersion,
    int bedCapacity,
    LocalDate effectiveFrom) {}
