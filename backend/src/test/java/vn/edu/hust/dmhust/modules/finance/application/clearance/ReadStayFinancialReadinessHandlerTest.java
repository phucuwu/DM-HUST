package vn.edu.hust.dmhust.modules.finance.application.clearance;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessSourceRow;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessSourceRow.MonthRow;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceTotals;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadiness;
import vn.edu.hust.dmhust.modules.finance.contract.KnownBalanceTotals;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;

/** How C-10 establishes the stay's months from C-09 facts, before any Finance read. */
class ReadStayFinancialReadinessHandlerTest {
  private static final UUID STUDENT = UUID.randomUUID();
  private static final UUID STAY = UUID.randomUUID();
  private static final UUID ROOM = UUID.randomUUID();
  private static final String REVISION = "4";
  private static final LocalDate JAN = LocalDate.of(2027, 1, 1);
  private static final LocalDate FEB = LocalDate.of(2027, 2, 1);

  /** The window D passes: from the held place's start to the final departure. */
  private static final Instant FROM = hanoi(2027, 1, 25, 0);

  private static final Instant ARRIVAL = hanoi(2027, 2, 1, 9);
  private static final Instant DEPARTURE = hanoi(2027, 3, 1, 0);
  private static final BalanceReference REF = new BalanceReference(hanoi(2027, 3, 2, 0), 9);

  private final ResidencyFactsPort residency = mock(ResidencyFactsPort.class);
  private final PostedBalanceQuery balances = mock(PostedBalanceQuery.class);
  private final FinancialReadinessReadRepository sources =
      mock(FinancialReadinessReadRepository.class);
  private final ReadStayFinancialReadinessHandler handler =
      new ReadStayFinancialReadinessHandler(residency, balances, sources);

  @Test
  @Tag("AC-S2-F15-009-02")
  void aHeldOnlyMonthIsRequiredAndMonthsAreVietnamMonths() {
    assertThat(
            ReadStayFinancialReadinessHandler.stayMonths(
                facts(complete(), held(FROM, ARRIVAL), resident(ARRIVAL, DEPARTURE)),
                STUDENT,
                STAY,
                REVISION,
                FROM,
                DEPARTURE))
        .as("January has only the held bed; 1 March 00:00 in Hanoi touches no March night")
        .contains(Set.of(JAN, FEB));
    // 17:00 UTC on 31 January is midnight of 1 February in Hanoi.
    assertThat(
            ReadStayFinancialReadinessHandler.monthsOf(
                Instant.parse("2027-01-31T16:59:59Z"), Instant.parse("2027-01-31T17:00:00Z")))
        .containsExactly(JAN);
    assertThat(
            ReadStayFinancialReadinessHandler.monthsOf(
                Instant.parse("2027-01-31T17:00:00Z"), Instant.parse("2027-01-31T17:00:01Z")))
        .containsExactly(FEB);
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void aVerifiedStayAsksFinanceForEveryMonthAndCoversTheExpectedRevision() {
    stubFacts(facts(complete(), held(FROM, ARRIVAL), resident(ARRIVAL, DEPARTURE)));
    stubFinance(
        List.of(
            new MonthRow(JAN, "NO_CHARGE", false, true), new MonthRow(FEB, "ISSUED", true, true)));

    FinancialReadiness answer = evaluate();

    verify(residency).readFacts(Set.of(STUDENT), FROM, DEPARTURE, Map.of(STAY, REVISION));
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Set<LocalDate>> months = ArgumentCaptor.forClass(Set.class);
    verify(sources).read(eq(STUDENT), months.capture(), eq(REF.ledgerRevision()), eq(REF.asOf()));
    assertThat(months.getValue()).containsExactlyInAnyOrder(JAN, FEB);
    assertThat(answer.blockingCategories()).isEmpty();
    assertThat(answer.coveredStayRevision()).contains(REVISION);
    assertThat(answer.hasPositivePostedDebt()).contains(false);
    assertThat(answer.readyFor(REVISION)).isTrue();
    assertThat(answer.readyFor("5")).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void aHeldOnlyMonthWithoutAFinalResultBlocks() {
    stubFacts(facts(complete(), held(FROM, ARRIVAL), resident(ARRIVAL, DEPARTURE)));
    stubFinance(List.of(new MonthRow(FEB, "ISSUED", true, true)));

    FinancialReadiness answer = evaluate();

    assertThat(answer.blockingCategories())
        .containsExactly(ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
    assertThat(answer.readyFor(REVISION)).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void aStayCIsNotSureOfCoversNoRevisionAndReadsNoFinance() {
    var mismatch =
        new ResidencyFactsBatch(
            List.of(resident(ARRIVAL, DEPARTURE)),
            Map.of(
                STUDENT,
                new Coverage(false, Set.of(SourceProblem.REVISION_MISMATCH), FROM, DEPARTURE)),
            Map.of(STAY, "5"));
    var endsNow =
        facts(
            new Coverage(true, Set.of(), FROM, hanoi(2027, 2, 15, 0)),
            resident(ARRIVAL, hanoi(2027, 2, 15, 0)));
    var otherRevision =
        new ResidencyFactsBatch(
            List.of(segment(ARRIVAL, DEPARTURE, "CheckedIn", false, "3")),
            Map.of(STUDENT, complete()),
            Map.of(STAY, REVISION));
    var unknownStatus = facts(complete(), segment(ARRIVAL, DEPARTURE, "Reversed", false, REVISION));
    var heldButBilled = facts(complete(), segment(FROM, ARRIVAL, "Allocated", false, REVISION));

    for (var facts : List.of(mismatch, endsNow, otherRevision, unknownStatus, heldButBilled)) {
      stubFacts(facts);
      FinancialReadiness answer = evaluate();
      assertThat(answer.coveredStayRevision()).isEmpty();
      assertThat(answer.sourceComplete()).isFalse();
      assertThat(answer.hasPositivePostedDebt()).isEmpty();
      assertThat(answer.blockingCategories())
          .containsExactlyInAnyOrder(
              ReadinessBlock.FINANCE_INCOMPLETE, ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
      assertThat(answer.readyFor(REVISION)).isFalse();
    }
    verifyNoInteractions(balances, sources);
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void aVerifiedStayWithoutASegmentAndAnEmptyWindowAreRefused() {
    stubFacts(facts(complete()));
    assertThatIllegalArgumentException().isThrownBy(this::evaluate);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.evaluate(STUDENT, STAY, REVISION, DEPARTURE, DEPARTURE, REF));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.evaluate(STUDENT, STAY, " ", FROM, DEPARTURE, REF));
    verifyNoInteractions(balances, sources);
  }

  private FinancialReadiness evaluate() {
    return handler.evaluate(STUDENT, STAY, REVISION, FROM, DEPARTURE, REF);
  }

  private void stubFacts(ResidencyFactsBatch facts) {
    when(residency.readFacts(anySet(), any(), any(), anyMap())).thenReturn(facts);
  }

  private void stubFinance(List<MonthRow> months) {
    var zero = BigInteger.ZERO;
    var totals =
        new BalanceTotals(
            0, zero, zero, zero, zero, zero, zero, new KnownBalanceTotals(zero, zero, zero), true);
    when(balances.readAt(eq(REF), any(), any(), anyInt()))
        .thenReturn(new BalancePage(List.of(), totals, true, Set.of(), REF, Optional.empty()));
    when(sources.read(eq(STUDENT), anySet(), anyLong(), any()))
        .thenReturn(new FinancialReadinessSourceRow(9, 8, 8, false, months));
  }

  private static Coverage complete() {
    return new Coverage(true, EnumSet.noneOf(SourceProblem.class), FROM, DEPARTURE);
  }

  private static ResidencyFactsBatch facts(Coverage coverage, ResidencySegment... segments) {
    return new ResidencyFactsBatch(
        List.of(segments), Map.of(STUDENT, coverage), Map.of(STAY, REVISION));
  }

  private static ResidencySegment held(Instant from, Instant to) {
    return segment(from, to, "Allocated", true, REVISION);
  }

  private static ResidencySegment resident(Instant from, Instant to) {
    return segment(from, to, "CheckedIn", false, REVISION);
  }

  private static ResidencySegment segment(
      Instant from, Instant to, String status, boolean held, String revision) {
    return new ResidencySegment(
        STUDENT, STAY, ROOM, from, to, status, held, from, revision, "ROOM_ASSIGNMENT:x");
  }

  private static Instant hanoi(int year, int month, int day, int hour) {
    return LocalDateTime.of(year, month, day, hour, 0)
        .atZone(ReadStayFinancialReadinessHandler.VIETNAM)
        .toInstant();
  }
}
