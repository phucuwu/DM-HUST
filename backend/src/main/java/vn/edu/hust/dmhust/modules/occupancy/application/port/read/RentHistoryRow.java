package vn.edu.hust.dmhust.modules.occupancy.application.port.read;

import java.math.BigDecimal;
import java.time.Instant;

/** Effective room rent history row within caller scope. */
public record RentHistoryRow(
    String building,
    int floor,
    String roomNumber,
    String roomType,
    Instant effectiveFrom,
    BigDecimal monthlyRentVnd) {}
