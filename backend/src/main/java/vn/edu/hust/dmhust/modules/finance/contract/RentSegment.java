package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.*;

public record RentSegment(
    UUID roomId,
    UUID roomTypeId,
    Instant from,
    Instant toExclusive,
    java.math.BigInteger monthlyRentVnd,
    Instant recordedAt,
    String revision,
    String sourceRef) {
  public RentSegment {
    Objects.requireNonNull(roomId);
    Objects.requireNonNull(roomTypeId);
    Objects.requireNonNull(from);
    Objects.requireNonNull(recordedAt);
    if (!toExclusive.isAfter(from) || revision.isBlank() || sourceRef.isBlank())
      throw new IllegalArgumentException("Invalid effective interval or source identity");
    if (monthlyRentVnd.signum() < 0) throw new IllegalArgumentException("Negative monthly rent");
  }
}
