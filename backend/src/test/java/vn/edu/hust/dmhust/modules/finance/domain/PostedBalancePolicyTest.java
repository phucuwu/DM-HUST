package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PostedBalancePolicyTest {

  private final PostedBalancePolicy policy = new PostedBalancePolicy();
  private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);
  private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

  private static PostedBalancePolicy.Event e(
      int id, UUID invoice, PostedBalancePolicy.Kind kind, long amount, long revision) {
    return new PostedBalancePolicy.Event(
        new UUID(1, id), invoice, kind, BigInteger.valueOf(amount), NOW, revision);
  }

  private static PostedBalancePolicy.Reference ref(long revision) {
    return new PostedBalancePolicy.Reference(NOW, revision);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("BR-S2-PAY-02")
  void countsOnlySuppliedVerifiedLedgerAndReversals() {
    var events =
        List.of(
            e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 100, 1),
            e(2, A, PostedBalancePolicy.Kind.RECEIPT, 60, 2),
            e(3, A, PostedBalancePolicy.Kind.REVERSAL, 20, 3));
    assertThat(policy.calculate(events, ref(3), true).positiveDebt())
        .contains(BigInteger.valueOf(60));
  }

  @Test
  @Tag("AC-S2-F15-008-02")
  @Tag("AC-S2-F15-009-01")
  void keepsOtherInvoiceCreditSeparateFromPositiveDebt() {
    var result =
        policy.calculate(
            List.of(
                e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 100, 1),
                e(2, A, PostedBalancePolicy.Kind.RECEIPT, 150, 2),
                e(3, B, PostedBalancePolicy.Kind.ORIGINAL, 80, 3)),
            ref(3),
            true);
    assertThat(result.positiveDebt()).contains(BigInteger.valueOf(80));
    assertThat(result.credit()).contains(BigInteger.valueOf(50));
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void correctedPostingDoesNotRewriteOriginalHistory() {
    var original = e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 100, 1);
    var events = List.of(original, e(2, A, PostedBalancePolicy.Kind.ADJUSTMENT, -30, 2));
    assertThat(policy.calculate(events, ref(1), true).positiveDebt())
        .contains(BigInteger.valueOf(100));
    assertThat(policy.calculate(events, ref(2), true).positiveDebt())
        .contains(BigInteger.valueOf(70));
    assertThat(original.amount()).isEqualTo(BigInteger.valueOf(100));
  }

  @Test
  @Tag("AC-S2-F15-008-04")
  void appliesBothPostingTimeAndImmutableRevisionCut() {
    var events =
        List.of(
            e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 100, 1),
            e(2, A, PostedBalancePolicy.Kind.RECEIPT, 100, 2));
    assertThat(policy.calculate(events, ref(1), true).positiveDebt())
        .contains(BigInteger.valueOf(100));
    assertThat(
            policy
                .calculate(events, new PostedBalancePolicy.Reference(NOW.minusNanos(1000), 2), true)
                .positiveDebt())
        .contains(BigInteger.ZERO);
    assertThat(policy.calculate(events, ref(2), true).positiveDebt()).contains(BigInteger.ZERO);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("BR-S2-PAY-02")
  @Tag("AC-S2-F15-009-02")
  void incompleteSourceIsNotZeroDebt() {
    var result = policy.calculate(List.of(), ref(0), false);
    assertThat(result.positiveDebt()).isEmpty();
    assertThat(result.credit()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void rejectsInvalidHistoryRatherThanClampingIt() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.calculate(
                List.of(
                    e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 100, 1),
                    e(2, A, PostedBalancePolicy.Kind.ADJUSTMENT, -101, 2)),
                ref(2),
                true));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.calculate(
                List.of(
                    e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 100, 1),
                    e(2, A, PostedBalancePolicy.Kind.REVERSAL, 1, 2)),
                ref(2),
                true));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            policy.calculate(
                List.of(
                    e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 100, 1),
                    e(1, A, PostedBalancePolicy.Kind.ORIGINAL, 101, 1)),
                ref(2),
                true));
  }
}
