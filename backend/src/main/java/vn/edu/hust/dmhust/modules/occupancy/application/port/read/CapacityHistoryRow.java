package vn.edu.hust.dmhust.modules.occupancy.application.port.read;

import java.time.Instant;

/** Effective room capacity history row within caller scope. */
public record CapacityHistoryRow(
    String building,
    int floor,
    String roomNumber,
    String roomType,
    Instant effectiveFrom,
    int beds) {}
