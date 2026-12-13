package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigInteger;
import java.time.*;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssuePolicy.*;

class BillingIssuePolicyTest {
  private final ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
  private final YearMonth month = YearMonth.of(2028, 2);
  private final LocalDate due = LocalDate.of(2028, 3, 1);
  private final Instant issueAt = due.atStartOfDay(zone).toInstant();
  private final BillingIssuePolicy policy =
      new BillingIssuePolicy(Clock.fixed(issueAt, ZoneOffset.UTC), zone);

  private Pending pending(UUID student, String total, boolean complete, boolean fresh) {
    var amount = new BigInteger(total);
    return new Pending(month, student, UUID.randomUUID(), amount, List.of(amount), complete, fresh);
  }

  private Plan prepare(List<Selected> selected) {
    return policy.prepare(month, due, "reviewed-1", "reviewed-1", selected);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  void foreignMonthOrInvalidRevisionCannotAuthorizeAnOutputAndDecisionCannotForgeCompletion() {
    var foreign =
        new Completed(
            month.plusMonths(1),
            UUID.randomUUID(),
            UUID.randomUUID(),
            Optional.empty(),
            BigInteger.ZERO);
    var plan = prepare(List.of(foreign));
    assertThat(plan.ready()).isFalse();
    assertThat(plan.reason()).isEqualTo("SOURCE_IDENTITY_MISMATCH");
    assertThat(plan.decisions()).isEmpty();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.prepare(month, due, " ", "same", List.of(foreign)));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.prepare(month, due, "a".repeat(129), "same", List.of(foreign)));
    var zero = pending(UUID.randomUUID(), "0", true, true);
    assertThatIllegalArgumentException().isThrownBy(() -> new Decision(zero, Action.PRESERVE));
    assertThatIllegalArgumentException().isThrownBy(() -> new Decision(zero, Action.ISSUE));
    assertThatIllegalArgumentException().isThrownBy(() -> new Decision(foreign, Action.NO_CHARGE));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Plan(false, "FAIL", List.of(new Decision(zero, Action.NO_CHARGE))));
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void readyPositiveAndZeroCasesHaveStableImmutableDecisionsAndReconciledAmounts() {
    var low = UUID.fromString("00000000-0000-0000-0000-000000000001");
    var high = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
    var zero = pending(high, "0", true, true);
    var charged =
        new Pending(
            month,
            low,
            UUID.randomUUID(),
            new BigInteger("100000"),
            List.of(new BigInteger("33333"), new BigInteger("66667")),
            true,
            true);
    var plan = prepare(List.of(zero, charged));
    assertThat(plan.ready()).isTrue();
    assertThat(plan.reason()).isNull();
    assertThat(plan.decisions())
        .extracting(Decision::action)
        .containsExactly(Action.ISSUE, Action.NO_CHARGE);
    assertThat(plan.decisions()).extracting(Decision::selected).containsExactly(charged, zero);
    assertThatThrownBy(() -> plan.decisions().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  void incompleteFinalCaseAndStaleSourceOrBatchCannotReturnAnyNewDecision() {
    var first = pending(UUID.randomUUID(), "1", true, true);
    for (var last :
        List.of(
            pending(UUID.randomUUID(), "0", false, true),
            pending(UUID.randomUUID(), "2", true, false))) {
      var plan = prepare(List.of(first, last));
      assertThat(plan.ready()).isFalse();
      assertThat(plan.decisions()).isEmpty();
    }
    var stale = policy.prepare(month, due, "reviewed-1", "changed-2", List.of(first));
    assertThat(stale.ready()).isFalse();
    assertThat(stale.reason()).isEqualTo("STALE_BATCH");
    assertThat(stale.decisions()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void unknownZeroAndUnreconciledLinesCannotBecomeNoChargeOrPartialIssuance() {
    var unknownZero = pending(UUID.randomUUID(), "0", false, true);
    assertThat(prepare(List.of(unknownZero)).ready()).isFalse();
    var bad =
        new Pending(
            month,
            UUID.randomUUID(),
            UUID.randomUUID(),
            BigInteger.ZERO,
            List.of(BigInteger.ONE),
            true,
            true);
    var plan = prepare(List.of(pending(UUID.randomUUID(), "10", true, true), bad));
    assertThat(plan.ready()).isFalse();
    assertThat(plan.reason()).isEqualTo("UNRECONCILED_CHARGE");
    assertThat(plan.decisions()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  @Tag("BR-RT-03")
  @Tag("BR-RM-55")
  void completedInvoicesAndNoChargeIncludingHistoricalFutureObligationsArePreservedExactly() {
    var invoice =
        new Completed(
            month,
            UUID.randomUUID(),
            UUID.randomUUID(),
            Optional.of(UUID.randomUUID()),
            new BigInteger("9007199254740993"));
    var noCharge =
        new Completed(
            month, UUID.randomUUID(), UUID.randomUUID(), Optional.empty(), BigInteger.ZERO);
    var plan = prepare(List.of(invoice, noCharge, pending(UUID.randomUUID(), "1", true, true)));
    assertThat(plan.ready()).isTrue();
    assertThat(
            plan.decisions().stream()
                .filter(d -> d.action() == Action.PRESERVE)
                .map(Decision::selected))
        .containsExactlyInAnyOrder(invoice, noCharge);
    var futureInvoice =
        new Completed(
            month.plusYears(1),
            invoice.studentId(),
            invoice.resultId(),
            invoice.invoiceId(),
            invoice.originalTotal());
    var futureZero =
        new Completed(
            month.plusYears(1),
            noCharge.studentId(),
            noCharge.resultId(),
            noCharge.invoiceId(),
            noCharge.originalTotal());
    var legacy =
        policy.prepare(
            month.plusYears(1),
            due.minusDays(1),
            "same",
            "same",
            List.of(futureInvoice, futureZero));
    assertThat(legacy.ready()).isTrue();
    assertThat(legacy.decisions()).allMatch(d -> d.action() == Action.PRESERVE);
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  void issuanceWaitsForVietnamMonthEndAndAcceptsOnlyDueDateOnOrAfterActualIssuance() {
    var selected = List.<Selected>of(pending(UUID.randomUUID(), "1", true, true));
    var before = new BillingIssuePolicy(Clock.fixed(issueAt.minusNanos(1), ZoneOffset.UTC), zone);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> before.prepare(month, due, "r", "r", selected));
    assertThat(policy.prepare(month, due, "r", "r", selected).ready()).isTrue();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy.prepare(month, due.minusDays(1), "r", "r", selected));
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  void selectionRejectsEmptyDuplicateStudentsDuplicateResultsAndMoreThan250Cases() {
    assertThatIllegalArgumentException().isThrownBy(() -> prepare(List.of()));
    var one = pending(UUID.randomUUID(), "0", true, true);
    assertThatIllegalArgumentException().isThrownBy(() -> prepare(List.of(one, one)));
    var sameResult =
        new Pending(
            month, UUID.randomUUID(), one.resultId(), BigInteger.ZERO, List.of(), true, true);
    assertThatIllegalArgumentException().isThrownBy(() -> prepare(List.of(one, sameResult)));
    var maximum =
        IntStream.range(0, 250)
            .mapToObj(i -> (Selected) pending(UUID.randomUUID(), "0", true, true))
            .toList();
    assertThat(prepare(maximum).decisions()).hasSize(250);
    var overflow = new ArrayList<>(maximum);
    overflow.add(pending(UUID.randomUUID(), "0", true, true));
    assertThatIllegalArgumentException().isThrownBy(() -> prepare(overflow));
  }

  @Test
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  void impossibleCompletedFactsNegativeMoneyAndOverflowCannotPassAsTrustedInputs() {
    var student = UUID.randomUUID();
    var result = UUID.randomUUID();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Completed(month, student, result, Optional.empty(), BigInteger.ONE));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new Completed(month, student, result, Optional.of(UUID.randomUUID()), BigInteger.ZERO));
    assertThatIllegalArgumentException().isThrownBy(() -> pending(student, "-1", true, true));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> pending(student, "10000000000000000000000000000", true, true));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new Pending(
                month,
                student,
                result,
                BigInteger.ZERO,
                List.of(BigInteger.ONE.negate()),
                true,
                true));
  }
}
