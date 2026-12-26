package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;

/** The administrative clearance a departure opened; it carries no balance or invoice data. */
public record ClearanceResponse(UUID id, UUID stayId, String status, Instant openedAt) {

  static ClearanceResponse from(Clearance clearance) {
    return new ClearanceResponse(
        clearance.id(), clearance.stayId(), clearance.status().name(), clearance.openedAt());
  }
}
