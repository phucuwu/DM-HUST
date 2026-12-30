package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One {@code room_type_rent_price} row: from {@code effectiveFrom}, the type has this rent. */
public record RentHistoryRow(
    UUID id, UUID roomTypeId, long monthlyRent, LocalDate effectiveFrom, Instant recordedAt) {}
