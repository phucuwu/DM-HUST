package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.*;

public record ReadinessEvent(
    long position,
    String eventId,
    String kind,
    UUID studentAccountId,
    long financeRevision,
    Instant recordedAt,
    Optional<String> correctsEventId) {
  public ReadinessEvent {
    Objects.requireNonNull(eventId);
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(recordedAt);
    Objects.requireNonNull(correctsEventId);
    if (position < 1 || financeRevision < 1 || !"FINANCIAL_READINESS_CHANGED".equals(kind))
      throw new IllegalArgumentException("Invalid readiness event");
  }
}
