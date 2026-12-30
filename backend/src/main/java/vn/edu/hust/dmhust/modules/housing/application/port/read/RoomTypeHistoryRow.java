package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One {@code room_type_association} row: from {@code effectiveFrom}, the room has this type. */
public record RoomTypeHistoryRow(
    UUID id, UUID roomId, UUID roomTypeId, LocalDate effectiveFrom, Instant recordedAt) {}
