package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.util.*;

/** Exact nonnegative fractions and bounded whole-VND rounding, without binary float. */
final class ExactMoney {
  private static final BigInteger LIMIT = BigInteger.TEN.pow(28);

  private ExactMoney() {}

  record Fraction(BigInteger numerator, BigInteger denominator) implements Comparable<Fraction> {
    Fraction {
      Objects.requireNonNull(numerator);
      Objects.requireNonNull(denominator);
      if (numerator.signum() < 0 || denominator.signum() <= 0)
        throw new IllegalArgumentException("Invalid nonnegative fraction");
      BigInteger gcd = numerator.gcd(denominator);
      numerator = numerator.divide(gcd);
      denominator = denominator.divide(gcd);
    }

    Fraction plus(Fraction other) {
      return new Fraction(
          numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),
          denominator.multiply(other.denominator));
    }

    BigInteger floor() {
      return numerator.divide(denominator);
    }

    Fraction remainder() {
      return new Fraction(numerator.remainder(denominator), denominator);
    }

    BigInteger halfUp() {
      return numerator
          .multiply(BigInteger.TWO)
          .add(denominator)
          .divide(denominator.multiply(BigInteger.TWO));
    }

    @Override
    public int compareTo(Fraction other) {
      return numerator.multiply(other.denominator).compareTo(other.numerator.multiply(denominator));
    }
  }

  static BigInteger unsigned(BigInteger value) {
    Objects.requireNonNull(value);
    if (value.signum() < 0 || value.compareTo(LIMIT) >= 0)
      throw new IllegalArgumentException("Money outside NUMERIC(28,0)");
    return value;
  }

  static BigDecimal quantity(BigDecimal value) {
    Objects.requireNonNull(value);
    if (value.signum() < 0
        || value.stripTrailingZeros().scale() > 6
        || value.compareTo(BigDecimal.TEN.pow(12)) >= 0)
      throw new IllegalArgumentException("Value outside NUMERIC(18,6)");
    return value;
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-02
  static List<BigInteger> apportion(List<Fraction> exact, BigInteger total) {
    unsigned(total);
    var result = new ArrayList<BigInteger>();
    var indices = new ArrayList<Integer>();
    BigInteger floors = BigInteger.ZERO;
    for (int i = 0; i < exact.size(); i++) {
      BigInteger floor = unsigned(exact.get(i).floor());
      result.add(floor);
      indices.add(i);
      floors = floors.add(floor);
    }
    int residual = total.subtract(floors).intValueExact();
    if (residual < 0 || residual > exact.size())
      throw new IllegalArgumentException("Total does not reconcile");
    indices.sort(
        Comparator.<Integer, Fraction>comparing(i -> exact.get(i).remainder())
            .reversed()
            .thenComparingInt(i -> i));
    for (int i = 0; i < residual; i++) {
      int at = indices.get(i);
      result.set(at, result.get(at).add(BigInteger.ONE));
    }
    return List.copyOf(result);
  }
}
