package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceSlice;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.InvoiceKey;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;
import vn.edu.hust.dmhust.modules.notification.support.FakePostedBalanceQuery;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** A report longer than one source page: how its pages are read and joined (US-S2-F17-006). */
class ReadDebtReportHandlerTest {
  private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");
  private static final int ROWS = 2 * ReadDebtReportHandler.SOURCE_BATCH + 1;

  /** Counts the reads and can change what a rows-only page returns. */
  private static final class Source extends FakePostedBalanceQuery {
    final List<String> reads = new ArrayList<>();
    boolean loseOneRow;
    UUID damageBeforeRowsOnlyRead;

    @Override
    public synchronized BalancePage readReportAt(
        BalanceReference reference, BalanceFilter filter, Optional<InvoiceKey> after, int limit) {
      reads.add("page");
      return super.readReportAt(reference, filter, after, limit);
    }

    @Override
    public synchronized BalanceSlice reportRowsAfter(
        BalanceReference reference, BalanceFilter filter, InvoiceKey after, int limit) {
      reads.add("rows");
      if (damageBeforeRowsOnlyRead != null) {
        markIncomplete(damageBeforeRowsOnlyRead, SourceProblem.INCONSISTENT);
      }
      BalancePage page = super.readReportAt(reference, filter, Optional.of(after), limit);
      List<BalanceRow> rows = loseOneRow ? page.rows().subList(1, page.rows().size()) : page.rows();
      return new BalanceSlice(
          rows, page.reference(), rows.isEmpty() ? Optional.empty() : page.nextKey());
    }
  }

  private final Source source = new Source();
  private ReadDebtReportHandler reports;
  private UUID last;

  @BeforeEach
  void moreInvoicesThanTwoSourcePages() {
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    reports =
        new ReadDebtReportHandler(
            source, mock(Permissions.class), clock, new BusinessCalendar(clock), ids -> Map.of());
    for (int i = 1; i <= ROWS; i++) {
      last =
          source.issue(
              "INV-" + i,
              new UUID(0, i),
              YearMonth.of(2026, 10),
              LocalDate.of(2026, 10, 15),
              1,
              NOW.minusSeconds(60));
    }
  }

  @Test
  @Tag("AC-S2-F17-006-05")
  void laterPagesReadRowsOnlyAndReconcileWithTheTotalsOfTheFirst() {
    DebtReport report = report();

    assertThat(source.reads).containsExactly("page", "rows", "rows", "rows", "rows");
    assertThat(report.flags()).isEmpty();
    assertThat(report.coverage().complete()).isTrue();
    assertThat(report.rows())
        .hasSize(ROWS)
        .extracting(DebtReportLine::studentAccountId)
        .doesNotHaveDuplicates()
        .isSorted();
    assertThat(report.totals().outstanding()).isEqualTo(BigInteger.valueOf(ROWS));
  }

  @Test
  @Tag("AC-S2-F17-006-05")
  @Tag("AC-S2-F17-006-06")
  void aRowMissingFromALaterPageLeavesTheReportUnreconciled() {
    source.loseOneRow = true;

    DebtReport report = report();

    assertThat(report.flags()).extracting(DebtReportFlag::problem).containsExactly("UNRECONCILED");
    assertThat(report.totals()).isEqualTo(DebtReportTotals.withheld());
  }

  @Test
  @Tag("AC-S2-F17-006-06")
  void damageThatArrivesAfterTheFirstPageMakesTheReportIncomplete() {
    source.damageBeforeRowsOnlyRead = last;

    DebtReport report = report();

    assertThat(report.coverage().complete()).isFalse();
    assertThat(report.coverage().reasons()).containsExactly("INCONSISTENT");
    assertThat(report.flags())
        .extracting(DebtReportFlag::scope, DebtReportFlag::problem)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("REPORT", "INCOMPLETE"),
            org.assertj.core.groups.Tuple.tuple("INVOICE", "INCOMPLETE"));
    assertThat(report.totals()).isEqualTo(DebtReportTotals.withheld());
  }

  @Test
  @Tag("AC-S2-F17-006-06")
  void anIncompleteFirstPageKeepsReadingFullPages() {
    source.markIncomplete(last, SourceProblem.MISSING);

    DebtReport report = report();

    assertThat(source.reads).containsExactly("page", "page", "page");
    assertThat(report.rows()).hasSize(ROWS);
    assertThat(report.coverage().reasons()).containsExactly("MISSING");
    assertThat(report.totals()).isEqualTo(DebtReportTotals.withheld());
  }

  @Test
  @Tag("AC-S2-F17-006-06")
  void anIncompleteInvoiceFoundUnderTwoStatusesIsOneRowInReportOrder() {
    YearMonth month = YearMonth.of(2026, 11);
    LocalDate due = LocalDate.of(2026, 11, 15);
    Instant posted = NOW.minusSeconds(60);
    UUID credit = source.issue("CREDIT", new UUID(0, 1), month, due, 1, posted);
    source.receive(credit, 3, posted);
    UUID damaged = source.issue("DAMAGED", new UUID(0, 2), month, due, 1, posted);
    source.markIncomplete(damaged, SourceProblem.MISSING);
    source.issue("OWED", new UUID(0, 3), month, due, 1, posted);

    DebtReport report =
        reports.report(new DebtReportQuery(null, null, month, List.of("OUTSTANDING", "CREDIT")));

    assertThat(source.reads).containsExactly("page", "page");
    assertThat(report.rows())
        .extracting(DebtReportLine::invoiceRef)
        .containsExactly("CREDIT", "DAMAGED", "OWED");
    assertThat(report.flags())
        .extracting(DebtReportFlag::scope, DebtReportFlag::reasons)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("REPORT", List.of("MISSING")),
            org.assertj.core.groups.Tuple.tuple("INVOICE", List.of("MISSING")));
  }

  private DebtReport report() {
    return reports.report(new DebtReportQuery(null, null, null, List.of()));
  }
}
