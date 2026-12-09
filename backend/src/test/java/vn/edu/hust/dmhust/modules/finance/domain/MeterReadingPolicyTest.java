package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MeterReadingPolicyTest {
  @Test
  @Tag("AC-S2-F15-002-06")
  void documentedRolloverRetainsFullCycleWhenClosingRegisterIsHigher() {
    assertThat(
            new MeterReadingPolicy()
                .consumption(
                    new BigDecimal("10"), new BigDecimal("20"), new BigDecimal("100"), true))
        .isEqualByComparingTo("110");
  }

  private final MeterReadingPolicy policy = new MeterReadingPolicy();
  private static final UUID METER = new UUID(0, 1);
  private static final Instant TIME = Instant.parse("2026-12-01T00:00:00Z");

  private static MeterReadingPolicy.Reading reading(String amount) {
    return new MeterReadingPolicy.Reading(METER, TIME, new BigDecimal(amount), "kWh");
  }

  @Test
  @Tag("AC-S2-F15-002-03")
  void identicalDuplicateHasOneEffect() {
    assertThat(policy.validate(List.of(reading("100.0"), reading("100.000000"))).readings())
        .hasSize(1);
  }

  @Test
  @Tag("AC-S2-F15-002-04")
  void conflictingWholeFileHasNoAcceptedSubset() {
    var input = List.of(reading("100"), reading("101"));
    var result = policy.validate(input);
    assertThat(result.ready()).isFalse();
    assertThat(result.readings()).isEmpty();
    assertThat(result.conflictingRows()).containsExactly(0, 1);
  }

  @Test
  @Tag("AC-S2-F15-002-04")
  void unitConflictIsNotAnIdenticalDuplicate() {
    var result =
        policy.validate(
            List.of(
                reading("100"),
                new MeterReadingPolicy.Reading(METER, TIME, new BigDecimal("100"), "m3")));
    assertThat(result.ready()).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void requiresEvidenceAndLimitForRollover() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.consumption(
                new BigDecimal("990"), new BigDecimal("10"), new BigDecimal("1000"), false));
    assertThat(
            policy.consumption(
                new BigDecimal("990"), new BigDecimal("10"), new BigDecimal("1000"), true))
        .isEqualByComparingTo("20");
    assertThat(policy.consumption(new BigDecimal("10"), new BigDecimal("20"), null, false))
        .isEqualByComparingTo("10");
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.consumption(
                new BigDecimal("1000"), new BigDecimal("10"), new BigDecimal("1000"), true));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.consumption(BigDecimal.ONE, new BigDecimal("0"), null, true));
  }
}
