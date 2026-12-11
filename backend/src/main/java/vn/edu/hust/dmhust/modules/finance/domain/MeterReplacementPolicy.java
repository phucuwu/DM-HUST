package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;

/** Pure boundary validation; caller supplies actual verified facts under complete source guards. */
public final class MeterReplacementPolicy {
  private final Clock clock;

  public MeterReplacementPolicy(Clock clock) {
    this.clock = Objects.requireNonNull(clock);
  }

  public record Replacement(Assignment closed, Assignment opened) {}

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06
  public Replacement validate(
      Assignment current,
      Meter oldMeter,
      Meter newMeter,
      Instant boundary,
      MeterReadingPolicy.Reading oldFinal,
      MeterReadingPolicy.Reading newOpening,
      List<Assignment> remaining,
      boolean evidenceVerified) {
    Objects.requireNonNull(current);
    Objects.requireNonNull(boundary);
    if (!evidenceVerified
        || !oldMeter.id().equals(current.meterId())
        || oldMeter.id().equals(newMeter.id())
        || oldMeter.utility() != current.utility()
        || newMeter.utility() != current.utility()
        || !oldMeter.unit().equals(newMeter.unit())
        || (current.to() != null && !boundary.isBefore(current.to()))
        || !boundary.isAfter(current.from())
        || boundary.isAfter(clock.instant())
        || boundary.getNano() % 1000 != 0)
      throw new IllegalArgumentException("Invalid or unverified replacement boundary/identity");
    observation(oldMeter, oldFinal, boundary);
    observation(newMeter, newOpening, boundary);
    var closed =
        new Assignment(
            current.meterId(), current.roomId(), current.utility(), current.from(), boundary);
    var opened =
        new Assignment(newMeter.id(), current.roomId(), current.utility(), boundary, current.to());
    var others = List.copyOf(remaining);
    var assignments = new MeterAssignmentPolicy();
    assignments.validate(closed, others);
    var withClosed = new ArrayList<>(others);
    withClosed.add(closed);
    assignments.validate(opened, withClosed);
    return new Replacement(closed, opened);
  }

  private void observation(Meter meter, MeterReadingPolicy.Reading reading, Instant boundary) {
    if (!meter.id().equals(reading.meterId())
        || !meter.unit().equals(reading.unit())
        || !boundary.equals(reading.observedAt())
        || (meter.registerLimit() != null
            && (meter.registerLimit().signum() == 0
                || reading.value().compareTo(meter.registerLimit()) >= 0)))
      throw new IllegalArgumentException(
          "Missing actual replacement observation or invalid register");
  }
}
