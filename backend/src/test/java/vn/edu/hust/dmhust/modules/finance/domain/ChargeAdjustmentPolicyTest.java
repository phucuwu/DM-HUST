package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigInteger;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import vn.edu.hust.dmhust.modules.finance.domain.PostedBalancePolicy.*;

class ChargeAdjustmentPolicyTest {
  private final UUID invoice = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");
  private final ChargeAdjustmentPolicy policy = new ChargeAdjustmentPolicy();

  private Event event(UUID owner, Kind kind, String amount, long revision) {
    return new Event(UUID.randomUUID(), owner, kind, new BigInteger(amount), at, revision);
  }

  private Snapshot snapshot(List<Event> events) {
    return new PostedBalancePolicy().calculate(events, new Reference(at, 100), true);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void computesOnlyTheRemainingDifferenceAfterPriorAdjustmentsAndNoSecondDeltaOnRepeat() {
    var events =
        new ArrayList<Event>(
            List.of(
                event(invoice, Kind.ORIGINAL, "100", 1), event(invoice, Kind.ADJUSTMENT, "20", 2)));
    var proposal = policy.propose(invoice, new BigInteger("110"), snapshot(events));
    assertThat(proposal.previousCharges()).isEqualTo(new BigInteger("120"));
    assertThat(proposal.delta()).isEqualTo(new BigInteger("-10"));
    assertThat(events).hasSize(2);
    events.add(event(invoice, Kind.ADJUSTMENT, "-10", 3));
    assertThat(policy.propose(invoice, new BigInteger("110"), snapshot(events)).delta()).isZero();
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  void contradictoryCompleteTotalsDuplicateInvoicesAndUnreconciledBalancesCannotAuthorizeDelta() {
    var valid = snapshot(List.of(event(invoice, Kind.ORIGINAL, "100", 1)));
    var balance = valid.knownBalances().getFirst();
    for (var broken :
        List.of(
            new Snapshot(
                true, valid.knownBalances(), Optional.empty(), Optional.of(BigInteger.ZERO)),
            new Snapshot(
                true,
                List.of(balance, balance),
                Optional.of(new BigInteger("200")),
                Optional.of(BigInteger.ZERO)),
            new Snapshot(
                true,
                valid.knownBalances(),
                Optional.of(BigInteger.ZERO),
                Optional.of(BigInteger.ZERO)),
            new Snapshot(
                true,
                List.of(
                    new Balance(
                        invoice,
                        BigInteger.ONE,
                        BigInteger.ZERO,
                        BigInteger.ZERO,
                        BigInteger.ZERO)),
                Optional.of(BigInteger.ZERO),
                Optional.of(BigInteger.ZERO))))
      assertThatIllegalStateException()
          .isThrownBy(() -> policy.propose(invoice, BigInteger.ONE, broken));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ChargeAdjustmentPolicy.Proposal(
                invoice, BigInteger.ONE, BigInteger.TEN, BigInteger.ONE));
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  void receiptsReversalsAndOtherInvoiceCreditsDoNotChangeTheChargeCorrection() {
    var other = UUID.randomUUID();
    var facts =
        snapshot(
            List.of(
                event(invoice, Kind.ORIGINAL, "100", 1),
                event(invoice, Kind.RECEIPT, "90", 2),
                event(invoice, Kind.REVERSAL, "10", 3),
                event(other, Kind.ORIGINAL, "1", 4),
                event(other, Kind.RECEIPT, "1000", 5)));
    assertThat(policy.propose(invoice, new BigInteger("120"), facts).delta())
        .isEqualTo(new BigInteger("20"));
    assertThat(policy.propose(invoice, BigInteger.ZERO, facts).delta())
        .isEqualTo(new BigInteger("-100"));
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  void missingOrIncompleteFinancialSourceCannotBecomeZeroPostedCharges() {
    var events = List.of(event(invoice, Kind.ORIGINAL, "100", 1));
    var incomplete = new PostedBalancePolicy().calculate(events, new Reference(at, 100), false);
    assertThatIllegalStateException()
        .isThrownBy(() -> policy.propose(invoice, BigInteger.ZERO, incomplete));
    assertThatExceptionOfType(NoSuchElementException.class)
        .isThrownBy(() -> policy.propose(UUID.randomUUID(), BigInteger.ZERO, snapshot(events)));
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  void negativeAndOverflowTargetsAreRejectedWhileAmountsAboveDoublePrecisionStayExact() {
    var facts = snapshot(List.of(event(invoice, Kind.ORIGINAL, "9007199254740993", 1)));
    assertThat(policy.propose(invoice, new BigInteger("9007199254740994"), facts).delta())
        .isEqualTo(BigInteger.ONE);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.propose(invoice, BigInteger.ONE.negate(), facts));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> policy.propose(invoice, new BigInteger("10000000000000000000000000000"), facts));
  }
}
