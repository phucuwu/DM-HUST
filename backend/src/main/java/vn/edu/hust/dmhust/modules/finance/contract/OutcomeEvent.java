package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.*;

public record OutcomeEvent(
    long position,
    String eventId,
    String kind,
    UUID studentAccountId,
    String recordType,
    String recordRef,
    Instant recordedAt,
    Optional<String> correctsEventId) {
  public OutcomeEvent {
    Objects.requireNonNull(eventId);
    Objects.requireNonNull(kind);
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(recordType);
    Objects.requireNonNull(recordRef);
    Objects.requireNonNull(recordedAt);
    Objects.requireNonNull(correctsEventId);
    if (position < 1) throw new IllegalArgumentException("Invalid outcome position");
  }
}
