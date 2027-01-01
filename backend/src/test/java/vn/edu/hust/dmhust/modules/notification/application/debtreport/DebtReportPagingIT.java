package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceQueryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.support.RandomLedger;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * A long report is read in pages (US-S2-F17-006). On random small ledgers on C's own SQL, a report
 * read in pages of a few rows must equal the same report read as one page.
 */
class DebtReportPagingIT {
  private static final Instant NOW = Instant.parse("2031-01-01T00:00:00Z");
  private static final int LEDGERS = 20;
  private static final int REPORTS = 2;

  private PostedBalanceQuery balances;

  /** What happens after the first page of a report. */
  private interface AfterFirstPage {
    void run() throws Exception;
  }

  @Test
  @Tag("AC-S2-F17-006-02")
  @Tag("AC-S2-F17-006-05")
  @Tag("AC-S2-F17-006-06")
  void aReportReadInSmallPagesEqualsTheReportReadAsOnePage() throws Exception {
    String url = SharedPostgres.freshDatabase();
    try (Connection c = SharedPostgres.connect(url);
        var liquibase =
            new Liquibase(
                "db/changelog/db.changelog-master.xml",
                new ClassLoaderResourceAccessor(),
                new JdbcConnection(c))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
    int paged = 0;
    int incomplete = 0;
    int clean = 0;
    try (Connection writer = SharedPostgres.connect(url);
        Connection reader = SharedPostgres.connect(url)) {
      RandomLedger.allowSeveralInvoicesPerMonth(writer);
      balances =
          new PostedBalanceQueryAdapter(
              new PostedBalanceReadRepositoryAdapter(
                  new NamedParameterJdbcTemplate(
                      new JdbcTemplate(new SingleConnectionDataSource(reader, true))),
                  Clock.fixed(NOW, ZoneOffset.UTC)));
      for (int seed = 1; seed <= LEDGERS; seed++) {
        RandomLedger ledger = RandomLedger.load(writer, seed);
        for (int i = 0; i < REPORTS; i++) {
          DebtReportQuery query = query(ledger);
          int pageSize = 1 + ledger.random().nextInt(7);
          DebtReport whole = report(query, 15_000, () -> {});
          // The last report of a ledger also has postings arrive while it is read.
          DebtReport pages =
              report(query, pageSize, i < REPORTS - 1 ? () -> {} : ledger::publishMore);

          assertThat(pages)
              .as("ledger %d, %s, pages of %d", seed, query, pageSize)
              .isEqualTo(whole);
          if (whole.rows().size() > pageSize) {
            paged++;
            incomplete += whole.coverage().complete() ? 0 : 1;
            clean += whole.flags().isEmpty() ? 1 : 0;
          }
        }
      }
    }
    // The random ledgers must keep testing what this test is for.
    assertThat(paged).isGreaterThan(LEDGERS / 2);
    assertThat(incomplete).isGreaterThan(2);
    assertThat(clean).isGreaterThan(2);
  }

  private static DebtReportQuery query(RandomLedger ledger) {
    Random random = ledger.random();
    List<String> statuses = new ArrayList<>();
    for (String status : List.of("OUTSTANDING", "SETTLED", "CREDIT", "ALL")) {
      if (random.nextInt(3) == 0) {
        statuses.add(status);
      }
    }
    return new DebtReportQuery(
        ledger.reference(),
        random.nextInt(5) == 0
            ? ledger.students().get(random.nextInt(ledger.students().size()))
            : null,
        random.nextInt(5) == 0
            ? YearMonth.from(ledger.months().get(random.nextInt(ledger.months().size())))
            : null,
        statuses);
  }

  /** The report when 2.06 gives at most {@code pageSize} rows a page. */
  private DebtReport report(DebtReportQuery query, int pageSize, AfterFirstPage afterFirstPage) {
    boolean[] read = {false};
    PostedBalanceQuery small =
        (PostedBalanceQuery)
            Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] {PostedBalanceQuery.class},
                (proxy, method, arguments) -> {
                  boolean page = method.getName().equals("readReportAt");
                  if (page) {
                    arguments[3] = Math.min((Integer) arguments[3], pageSize);
                  }
                  try {
                    Object result = method.invoke(balances, arguments);
                    if (page && !read[0]) {
                      read[0] = true;
                      afterFirstPage.run();
                    }
                    return result;
                  } catch (InvocationTargetException e) {
                    throw e.getCause();
                  }
                });
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    return new ReadDebtReportHandler(
            small, mock(Permissions.class), clock, new BusinessCalendar(clock), ids -> Map.of())
        .report(query);
  }
}
