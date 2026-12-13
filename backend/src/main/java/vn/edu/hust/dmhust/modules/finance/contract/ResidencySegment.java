package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.*;

public record ResidencySegment(
    UUID studentId,
    UUID stayId,
    UUID roomId,
    Instant from,
    Instant toExclusive,
    String status,
    boolean heldPlace,
    Instant recordedAt,
    String revision,
    String sourceRef) {
  public ResidencySegment {
    Objects.requireNonNull(studentId);
    Objects.requireNonNull(stayId);
    Objects.requireNonNull(roomId);
    Objects.requireNonNull(from);
    Objects.requireNonNull(recordedAt);
    if (!toExclusive.isAfter(from) || revision.isBlank() || sourceRef.isBlank())
      throw new IllegalArgumentException("Invalid effective interval or source identity");
    Objects.requireNonNull(status);
  }
}
