package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceF1500502Test {

  @Test
  @Tag("AC-S2-F15-005-02")
  void provesAc00502() {
    var first = new UUID(0, 1);
    var second = UUID.fromString("7fffffff-ffff-ffff-ffff-ffffffffffff");
    var last = UUID.fromString("80000000-0000-0000-0000-000000000000");
    var policy = new UtilitySharePolicy();
    var residents = new LinkedHashMap<UUID, Integer>();
    residents.put(last, 10);
    residents.put(second, 10);
    residents.put(first, 10);
    assertThat(policy.allocate(new BigInteger("100000"), residents).shares())
        .containsEntry(first, new BigInteger("33334"))
        .containsEntry(second, new BigInteger("33333"))
        .containsEntry(last, new BigInteger("33333"));
    var reverse = new LinkedHashMap<UUID, Integer>();
    reverse.put(first, 10);
    reverse.put(second, 10);
    reverse.put(last, 10);
    assertThat(policy.allocate(new BigInteger("100000"), reverse))
        .isEqualTo(policy.allocate(new BigInteger("100000"), residents));
  }

  @Test
  @Tag("AC-S2-F15-005-02")
  void roundsRoomTotalHalfUpBeforeSharing() {
    var p = new UtilitySharePolicy();
    assertThat(p.roomCharge(new BigDecimal("1.5"), new BigDecimal("3")))
        .isEqualTo(BigInteger.valueOf(5));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> p.roomCharge(new BigDecimal("1.0000001"), BigDecimal.ONE));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> p.roomCharge(new BigDecimal("1000000000000"), BigDecimal.ONE));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> p.allocate(BigInteger.ONE, Map.of(new UUID(0, 1), -1)));
  }

  @Test
  @Tag("AC-S2-F15-005-02")
  void rentRemainderPrefersEarlierSegmentAndReconcilesTotal() {
    var p = new BillableNightPolicy(ZoneId.of("Asia/Ho_Chi_Minh"));
    var result =
        p.rent(
            YearMonth.of(2026, 4),
            List.of(
                new BillableNightPolicy.RentSegment(
                    LocalDate.of(2026, 4, 2), BigInteger.valueOf(10), 1),
                new BillableNightPolicy.RentSegment(
                    LocalDate.of(2026, 4, 1), BigInteger.valueOf(10), 1)));
    assertThat(result.total()).isEqualTo(BigInteger.ONE);
    assertThat(result.lines()).containsExactly(BigInteger.ONE, BigInteger.ZERO);
  }

  @Test
  @Tag("AC-S2-F15-005-02")
  void exactMoneyHandlesLargeValuesAndAllRemainders() {
    var p = new UtilitySharePolicy();
    var amount = new BigInteger("9007199254740993");
    for (int n = 1; n <= 40; n++) {
      var nights = new LinkedHashMap<UUID, Integer>();
      for (int i = 1; i <= n; i++) nights.put(new UUID(0, i), i);
      assertThat(
              p.allocate(amount, nights).shares().values().stream()
                  .reduce(BigInteger.ZERO, BigInteger::add))
          .isEqualTo(amount);
    }
    assertThatIllegalArgumentException()
        .isThrownBy(() -> p.allocate(BigInteger.TEN.pow(28), Map.of(new UUID(0, 1), 1)));
  }
}
