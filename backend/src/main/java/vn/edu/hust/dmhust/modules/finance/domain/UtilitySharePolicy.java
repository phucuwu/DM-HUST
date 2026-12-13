package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.util.*;

/** Uses every supplied resident; no selected-student filtering can shrink the denominator. */
public final class UtilitySharePolicy {
  static final Comparator<UUID> STUDENT_ORDER =
      (a, b) -> {
        int first = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return first != 0
            ? first
            : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
      };

  public record Allocation(Map<UUID, BigInteger> shares, BigInteger deferred) {
    public Allocation {
      shares = Map.copyOf(shares);
      ExactMoney.unsigned(deferred);
    }
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-01 AC-S2-F15-005-02 AC-S2-F15-005-04
  public Allocation allocate(BigInteger roomCharge, Map<UUID, Integer> residentNights) {
    ExactMoney.unsigned(roomCharge);
    var snapshot = Map.copyOf(residentNights);
    BigInteger denominator = BigInteger.ZERO;
    for (int nights : snapshot.values()) {
      if (nights < 0) throw new IllegalArgumentException("Negative resident nights");
      denominator = denominator.add(BigInteger.valueOf(nights));
    }
    if (denominator.signum() == 0) return new Allocation(Map.of(), roomCharge);
    var ids = snapshot.keySet().stream().sorted(STUDENT_ORDER).toList();
    var exact = new ArrayList<ExactMoney.Fraction>();
    for (UUID id : ids)
      exact.add(
          new ExactMoney.Fraction(
              roomCharge.multiply(BigInteger.valueOf(snapshot.get(id))), denominator));
    var amounts = ExactMoney.apportion(exact, roomCharge);
    var shares = new LinkedHashMap<UUID, BigInteger>();
    for (int i = 0; i < ids.size(); i++) shares.put(ids.get(i), amounts.get(i));
    return new Allocation(shares, BigInteger.ZERO);
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-02
  public BigInteger roomCharge(BigDecimal quantity, BigDecimal tariff) {
    return ExactMoney.unsigned(
        ExactMoney.quantity(quantity)
            .multiply(ExactMoney.quantity(tariff))
            .setScale(0, RoundingMode.HALF_UP)
            .toBigIntegerExact());
  }
}
