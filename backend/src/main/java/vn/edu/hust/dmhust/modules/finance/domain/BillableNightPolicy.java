package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.time.*;
import java.util.*;

/** Pure calculation over supplied effective facts, not a residency or historical price producer. */
public final class BillableNightPolicy {
  private final ZoneId zone;

  public record Stay(UUID studentId, UUID roomId, Instant from, Instant until, boolean checkedIn) {
    public Stay {
      Objects.requireNonNull(studentId);
      Objects.requireNonNull(roomId);
      Objects.requireNonNull(from);
      if (until != null && !until.isAfter(from))
        throw new IllegalArgumentException("Stay interval must be positive");
    }
  }

  public record Night(LocalDate day, UUID studentId, UUID roomId) {}

  public record RentSegment(LocalDate from, BigInteger monthlyRent, int nights) {
    public RentSegment {
      Objects.requireNonNull(from);
      ExactMoney.unsigned(monthlyRent);
      if (nights < 0) throw new IllegalArgumentException("Negative nights");
    }
  }

  /** Lines are in ascending segment-start order, not caller iteration order. */
  public record Rent(BigInteger total, List<BigInteger> lines) {
    public Rent {
      lines = List.copyOf(lines);
    }
  }

  public BillableNightPolicy(ZoneId zone) {
    this.zone = Objects.requireNonNull(zone);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-01 AC-S2-F15-004-02 AC-S2-F15-004-03
  public List<Night> nights(YearMonth month, List<Stay> stays) {
    Objects.requireNonNull(month);
    var effective =
        stays.stream()
            .filter(Stay::checkedIn)
            .sorted(
                Comparator.comparing(Stay::studentId, UtilitySharePolicy.STUDENT_ORDER)
                    .thenComparing(Stay::from))
            .toList();
    Stay previous = null;
    for (Stay stay : effective) {
      if (previous != null
          && previous.studentId().equals(stay.studentId())
          && (previous.until() == null || stay.from().isBefore(previous.until())))
        throw new IllegalArgumentException("Overlapping CheckedIn facts");
      previous = stay;
    }
    var result = new ArrayList<Night>();
    for (int day = 1; day <= month.lengthOfMonth(); day++) {
      LocalDate date = month.atDay(day);
      Instant boundary = date.plusDays(1).atStartOfDay(zone).toInstant();
      // Left limit: arrival at boundary is excluded, departure exactly there is included.
      for (Stay stay : effective)
        if (stay.from().isBefore(boundary)
            && (stay.until() == null || !stay.until().isBefore(boundary)))
          result.add(new Night(date, stay.studentId(), stay.roomId()));
    }
    return List.copyOf(result);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14 US-S2-F15-005 AC-S2-F15-005-02
  public Rent rent(YearMonth month, List<RentSegment> segments) {
    Objects.requireNonNull(month);
    var sorted = segments.stream().sorted(Comparator.comparing(RentSegment::from)).toList();
    var amounts = new ArrayList<ExactMoney.Fraction>();
    var total = new ExactMoney.Fraction(BigInteger.ZERO, BigInteger.ONE);
    long nights = 0;
    LocalDate previous = null;
    for (var segment : sorted) {
      if (!YearMonth.from(segment.from()).equals(month) || segment.from().equals(previous))
        throw new IllegalArgumentException("Ambiguous or out-of-period rent segment");
      previous = segment.from();
      nights += segment.nights();
      if (nights > month.lengthOfMonth()) throw new IllegalArgumentException("Too many nights");
      var amount =
          new ExactMoney.Fraction(
              segment.monthlyRent().multiply(BigInteger.valueOf(segment.nights())),
              BigInteger.valueOf(month.lengthOfMonth()));
      amounts.add(amount);
      total = total.plus(amount);
    }
    BigInteger rounded = ExactMoney.unsigned(total.halfUp());
    return new Rent(rounded, ExactMoney.apportion(amounts, rounded));
  }
}
