package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** Prices one room and utility from accepted, revision-selected observations. */
public final class RoomUtilityCharge {
  private static final ZoneId VIETNAM = BusinessCalendar.defaultZone();

  /** Rollover evidence, when present, documents the crossing since the previous observation. */
  public record Observation(
      Instant at, BigDecimal value, UUID readingRevision, UUID rolloverEvidence) {
    public Observation {
      Objects.requireNonNull(at);
      ExactMoney.quantity(value);
      Objects.requireNonNull(readingRevision);
    }
  }

  public record Segment(
      UUID assignmentId,
      UUID roomId,
      Meter meter,
      Instant from,
      Instant to,
      UUID assignmentRevision,
      List<Observation> observations,
      List<UtilityTariff.Rate> rates) {
    public Segment {
      Objects.requireNonNull(assignmentId);
      Objects.requireNonNull(roomId);
      Objects.requireNonNull(meter);
      Objects.requireNonNull(from);
      if (to != null && !to.isAfter(from))
        throw new IllegalArgumentException("Invalid assignment interval");
      Objects.requireNonNull(assignmentRevision);
      observations = List.copyOf(observations);
      rates = List.copyOf(rates);
    }
  }

  public record PricedSegment(
      UUID assignmentId,
      UUID assignmentRevision,
      Instant from,
      Instant to,
      BigDecimal quantity,
      UtilityTariff.Rate rate,
      List<Observation> observations) {
    public PricedSegment {
      observations = List.copyOf(observations);
    }
  }

  public record Result(BigInteger chargeVnd, List<PricedSegment> segments) {
    public Result {
      segments = List.copyOf(segments);
    }
  }

  // US-S2-F15-002 and US-S2-F15-003 supply the quantities and tariffs.
  // TRACE: US-S2-F15-005 AC-S2-F15-002-05 AC-S2-F15-002-06 AC-S2-F15-003-02 AC-S2-F15-005-02
  public Result calculate(
      UUID room, Meter.Utility utility, YearMonth month, List<Segment> segments) {
    Objects.requireNonNull(room);
    Objects.requireNonNull(utility);
    Instant opening = month.atDay(1).atStartOfDay(VIETNAM).toInstant();
    Instant closing = month.plusMonths(1).atDay(1).atStartOfDay(VIETNAM).toInstant();
    Instant expected = opening;
    var amounts = new ArrayList<PricedSegment>();
    BigDecimal total = BigDecimal.ZERO;
    var ordered = segments.stream().sorted(Comparator.comparing(Segment::from)).toList();
    for (var segment : ordered) {
      if (!room.equals(segment.roomId()) || segment.meter().utility() != utility)
        throw new IllegalArgumentException("Assignment belongs to a different room or utility");
      if (!segment.from().isBefore(closing)
          || (segment.to() != null && !segment.to().isAfter(opening))) continue;
      Instant from = segment.from().isBefore(opening) ? opening : segment.from();
      Instant to = segment.to() == null || segment.to().isAfter(closing) ? closing : segment.to();
      if (!expected.equals(from))
        throw new IllegalArgumentException("Gap or overlap between meter assignments");
      var observations =
          segment.observations().stream()
              .filter(r -> !r.at().isBefore(from) && !r.at().isAfter(to))
              .sorted(Comparator.comparing(Observation::at))
              .toList();
      if (observations.size() < 2
          || !observations.getFirst().at().equals(from)
          || !observations.getLast().at().equals(to))
        throw new IllegalArgumentException("Missing observed opening or closing");
      BigDecimal quantity = consumption(segment.meter(), observations);
      var rate =
          UtilityTariff.applicable(segment.assignmentId(), utility, month, segment.rates())
              .orElseThrow(() -> new IllegalArgumentException("Missing assignment tariff"));
      amounts.add(
          new PricedSegment(
              segment.assignmentId(),
              segment.assignmentRevision(),
              from,
              to,
              quantity,
              rate,
              observations));
      total = total.add(quantity.multiply(rate.price()));
      expected = to;
    }
    if (!expected.equals(closing))
      throw new IllegalArgumentException("Incomplete monthly meter coverage");
    return new Result(
        ExactMoney.unsigned(total.setScale(0, RoundingMode.HALF_UP).toBigIntegerExact()), amounts);
  }

  private BigDecimal consumption(Meter meter, List<Observation> observations) {
    var policy = new MeterReadingPolicy();
    BigDecimal quantity = BigDecimal.ZERO;
    for (int i = 1; i < observations.size(); i++) {
      var previous = observations.get(i - 1);
      var next = observations.get(i);
      if (previous.at().equals(next.at()))
        throw new IllegalArgumentException("Ambiguous accepted observation");
      quantity =
          quantity.add(
              policy.consumption(
                  previous.value(),
                  next.value(),
                  meter.registerLimit(),
                  next.rolloverEvidence() != null));
    }
    return quantity;
  }
}
