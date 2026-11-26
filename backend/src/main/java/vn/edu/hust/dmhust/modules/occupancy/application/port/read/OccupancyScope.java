package vn.edu.hust.dmhust.modules.occupancy.application.port.read;

import java.util.UUID;

/** Authenticated caller scope for occupancy and room-history queries. */
public record OccupancyScope(UUID accountId, boolean campus) {}
