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
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.InvoiceKey;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;
import vn.edu.hust.dmhust.modules.notification.support.FakePostedBalanceQuery;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** A report longer than one source page: how its pages are read and joined (US-S2-F17-006). */
class ReadDebtReportHandlerTest {
  private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");
  private static final YearMonth OCTOBER = YearMonth.of(2026, 10);
  private static final int PAGE = DebtReportReading.SOURCE_BATCH;

  /** Notes the months of each read and can change what a later page returns. */
  private static final class Source extends FakePostedBalanceQuery {
    final List<String> reads = new ArrayList<>();
    boolean loseOneRow;
    UUID damageAfterFirstPage;

    @Override
    public synchronized BalancePage readReportAt(
        BalanceReference reference, BalanceFilter filter, Optional<InvoiceKey> after, int limit) {
      String from = filter.billingMonthFrom().map(Source::month).orElse("");
      String to = filter.billingMonthTo().map(Source::month).orElse("");
      reads.add(from + ".." + to + (after.isPresent() ? " after" : ""));
      if (reads.size() == 2 && damageAfterFirstPage != null) {
        markIncomplete(damageAfterFirstPage, SourceProblem.INCONSISTENT);
      }
      BalancePage page = super.readReportAt(reference, filter, after, limit);
      if (reads.size() == 2 && loseOneRow) {
        return new BalancePage(
            page.rows().subList(1, page.rows().size()),
            page.totals(),
            page.complete(),
            page.completenessReasons(),
            page.reference(),
            page.nextKey());
      }
      return page;
    }

    private static String month(LocalDate date) {
      return YearMonth.from(date).toString();
    }
  }

  private final Source source = new Source();
  private ReadDebtReportHandler reports;

  @BeforeEach
  void handler() {
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    reports =
        new ReadDebtReportHandler(
            source, mock(Permissions.class), clock, new BusinessCalendar(clock), ids -> Map.of());
  }

  @Test
  @Tag("AC-S2-F17-006-05")
  void rowsAfterTheFirstPageAreReadMonthByMonthAndReconcileWithItsTotals() {
    issue(OCTOBER, PAGE - 1);
    issue(OCTOBER.plusMonths(1), 3);
    issue(OCTOBER.plusMonths(3), 2);

    DebtReport report = report(null);

    assertThat(source.reads)
        .containsExactly(
            "..", "2026-11..2026-11 after", "2026-12..2026-12", "2027-01..2027-01", "2027-02..");
    assertThat(report.flags()).isEmpty();
    assertThat(report.coverage().complete()).isTrue();
    assertThat(report.rows())
        .hasSize(PAGE + 4)
        .doesNotHaveDuplicates()
        .extracting(DebtReportLine::billingMonth)
        .isSorted();
    assertThat(report.totals().outstanding()).isEqualTo(BigInteger.valueOf(PAGE + 4));
  }

  @Test
  @Tag("AC-S2-F17-006-05")
  void rowsAfterMoreThanAYearWithoutInvoicesAreStillRead() {
    issue(OCTOBER, PAGE + 1);
    issue(OCTOBER.plusYears(3), 2);

    DebtReport report = report(null);

    assertThat(source.reads)
        .hasSize(2 + DebtReportReading.EMPTY_MONTHS + 1)
        .endsWith("2027-10..2027-10", "2027-11..");
    assertThat(report.flags()).isEmpty();
    assertThat(report.rows()).hasSize(PAGE + 3);
  }

  @Test
  @Tag("AC-S2-F17-006-05")
  void aLongReportOfOneMonthReadsOnlyThatMonth() {
    issue(OCTOBER, PAGE + 2);
    issue(OCTOBER.plusMonths(1), 1);
    source.loseOneRow = true;

    DebtReport report = report(OCTOBER);

    assertThat(source.reads).containsExactly("2026-10..2026-10", "2026-10..2026-10 after");
    assertThat(report.rows()).hasSize(PAGE + 1);
    assertThat(report.flags()).extracting(DebtReportFlag::problem).containsExactly("UNRECONCILED");
  }

  @Test
  @Tag("AC-S2-F17-006-05")
  @Tag("AC-S2-F17-006-06")
  void aRowMissingFromALaterPageLeavesTheReportUnreconciled() {
    issue(OCTOBER, PAGE + 2);
    issue(OCTOBER.plusMonths(1), 1);
    source.loseOneRow = true;

    DebtReport report = report(null);

    assertThat(report.rows()).hasSize(PAGE + 2);
    assertThat(report.flags()).extracting(DebtReportFlag::problem).containsExactly("UNRECONCILED");
    assertThat(report.totals()).isEqualTo(DebtReportTotals.withheld());
  }

  @Test
  @Tag("AC-S2-F17-006-06")
  void damageThatArrivesAfterTheFirstPageMakesTheReportIncomplete() {
    issue(OCTOBER, PAGE + 1);
    source.damageAfterFirstPage = issue(OCTOBER.plusMonths(1), 1);

    DebtReport report = report(null);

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
  void anIncompleteInvoiceOnALaterPageIsReadAndFlagged() {
    issue(OCTOBER, PAGE + 1);
    source.markIncomplete(issue(OCTOBER.plusMonths(1), 2), SourceProblem.MISSING);

    DebtReport report = report(null);

    assertThat(report.rows()).hasSize(PAGE + 3);
    assertThat(report.coverage().reasons()).containsExactly("MISSING");
    assertThat(report.flags()).hasSize(2);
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

    assertThat(source.reads).containsExactly("2026-11..2026-11", "2026-11..2026-11");
    assertThat(report.rows())
        .extracting(DebtReportLine::invoiceRef)
        .containsExactly("CREDIT", "DAMAGED", "OWED");
    assertThat(report.flags())
        .extracting(DebtReportFlag::scope, DebtReportFlag::reasons)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("REPORT", List.of("MISSING")),
            org.assertj.core.groups.Tuple.tuple("INVOICE", List.of("MISSING")));
  }

  /** Issues {@code count} unpaid invoices of 1 VND and returns the id of the last. */
  private UUID issue(YearMonth month, int count) {
    UUID last = null;
    for (int i = 1; i <= count; i++) {
      last =
          source.issue(
              "INV-" + month + "-" + i,
              new UUID(0, i),
              month,
              month.atDay(15),
              1,
              NOW.minusSeconds(60));
    }
    return last;
  }

  private DebtReport report(YearMonth month) {
    return reports.report(new DebtReportQuery(null, null, month, List.of()));
  }
}
