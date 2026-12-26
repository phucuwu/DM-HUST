package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.util.Objects;
import java.util.UUID;

/** A higher-ranked candidate passed over for a room, with the reason (AC-S2-F14-001-02). */
public record AllocationSkip(UUID applicationId, int queuePosition, SkipReason reason) {
  public AllocationSkip {
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(reason, "reason");
  }
}
