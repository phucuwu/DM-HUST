package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinancialReadinessPolicyTest {

  @Test
  @Tag("AC-S2-F15-009-01")
  @Tag("AC-S2-F15-009-02")
  void unknownSourceOrUnresolvedFinalChargesNeverClear() {
    var p = new FinancialReadinessPolicy();
    assertThat(p.evaluate(Optional.empty(), false, false).ready()).isFalse();
    assertThat(p.evaluate(Optional.of(BigInteger.ZERO), true, false).ready()).isFalse();
    assertThat(p.evaluate(Optional.of(BigInteger.ONE), true, true).ready()).isFalse();
    assertThat(p.evaluate(Optional.of(BigInteger.ZERO), true, true).ready()).isTrue();
    assertThat(p.evaluate(Optional.empty(), false, false).blockingCategories())
        .containsExactlyInAnyOrder(
            FinancialReadinessPolicy.Block.FINANCE_INCOMPLETE,
            FinancialReadinessPolicy.Block.UNRESOLVED_FINAL_CHARGES);
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void refusesInconsistentCompleteProjection() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new FinancialReadinessPolicy().evaluate(Optional.empty(), true, true));
  }
}
