package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;

/** {@code AllocationSkip}: a candidate skipped for this allocation. */
public record AllocationSkipResponse(UUID applicationId, int queuePosition, String reasonCode) {
  static AllocationSkipResponse from(AllocationSkip skip) {
    return new AllocationSkipResponse(
        skip.applicationId(), skip.queuePosition(), skip.reason().name());
  }
}
