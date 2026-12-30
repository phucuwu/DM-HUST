package vn.edu.hust.dmhust.modules.finance.contract;

import static org.assertj.core.api.Assertions.*;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinancialReadinessTest {
  private static final BalanceReference REF =
      new BalanceReference(Instant.parse("2026-12-09T00:00:00Z"), 7);
  private static final UUID STUDENT = UUID.randomUUID();
  private static final UUID STAY = UUID.randomUUID();

  @Test
  @Tag("AC-S2-F15-009-01")
  @Tag("AC-S2-F15-001-04")
  void theProjectionToDCarriesNoAmountOrInvoiceIdentity() {
    assertThat(FinancialReadiness.class.getRecordComponents())
        .extracting(RecordComponent::getName)
        .containsExactly(
            "studentId",
            "stayId",
            "hasPositivePostedDebt",
            "sourceComplete",
            "finalChargesComplete",
            "blockingCategories",
            "reference",
            "financeRevision",
            "coveredStayRevision");
    assertThat(FinancialReadiness.class.getRecordComponents())
        .extracting(RecordComponent::getType)
        .doesNotContain(BigInteger.class, BigDecimal.class);
  }

  @Test
  @Tag("AC-S2-F15-009-01")
  @Tag("AC-S2-F15-009-02")
  void readyOnlyForTheCoveredStayRevisionWithNoBlock() {
    var ready =
        new FinancialReadiness(
            STUDENT, STAY, Optional.of(false), true, true, Set.of(), REF, 7, Optional.of("4"));
    assertThat(ready.readyFor("4")).isTrue();
    assertThat(ready.readyFor("5")).isFalse();
    var debt =
        new FinancialReadiness(
            STUDENT,
            STAY,
            Optional.of(true),
            true,
            true,
            Set.of(ReadinessBlock.POSITIVE_POSTED_BALANCE),
            REF,
            7,
            Optional.of("4"));
    assertThat(debt.readyFor("4")).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void unknownDebtOrUnverifiedStayCanNeverBeSourceComplete() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new FinancialReadiness(
                STUDENT, STAY, Optional.empty(), true, true, Set.of(), REF, 7, Optional.of("4")));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new FinancialReadiness(
                STUDENT, STAY, Optional.of(false), true, true, Set.of(), REF, 7, Optional.empty()));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new FinancialReadiness(
                STUDENT,
                STAY,
                Optional.of(false),
                false,
                true,
                Set.of(),
                REF,
                7,
                Optional.empty()));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new FinancialReadiness(
                STUDENT, STAY, Optional.of(false), true, true, Set.of(), REF, 8, Optional.of("4")));
    var incomplete =
        new FinancialReadiness(
            STUDENT,
            STAY,
            Optional.empty(),
            false,
            false,
            Set.of(ReadinessBlock.FINANCE_INCOMPLETE, ReadinessBlock.UNRESOLVED_FINAL_CHARGES),
            REF,
            0,
            Optional.empty());
    assertThat(incomplete.readyFor("4")).isFalse();
  }
}
