package vn.edu.hust.dmhust.modules.finance.acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalancePage;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceQueryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReport;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.DebtReportQuery;
import vn.edu.hust.dmhust.modules.notification.application.debtreport.ReadDebtReportHandler;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * S2-F15 T141/T142 benchmark of C's {@link PostedBalanceQuery} at report size: 15,000 issued
 * invoices, 3,000 students, five months, posted adjustments, partial/over/reversed/late receipts
 * and a historical reference, on real PostgreSQL migrated by the production master.
 *
 * <p>It asserts correctness only: exact row-by-row and total reconciliation against an independent
 * oracle at the current and the historical reference, one financial cut per page, one producer call
 * and one SQL statement per report page (no per-invoice calls), no row/advisory locks and no
 * blocking behind an in-flight publisher. Timings, plans and the environment are measured and
 * written to {@code target/benchmark/}, never asserted: the three-second budget needs the reference
 * environment agreed by the lead and A (tasks.md T141, Q08). See {@code
 * specs/015-s2-metering-billing/benchmark-15k-procedure-and-results-20261229.md}.
 *
 * <p>Tagged {@code performance}, so the default {@code verify} (and CI) excludes it. Run it from
 * {@code backend/} with {@code ./mvnw test-compile failsafe:integration-test failsafe:verify
 * -Ddms.it.excludedGroups= -Dit.test=PostedBalanceQueryPerformanceIT}.
 */
@Tag("performance")
class PostedBalanceQueryPerformanceIT {
  private static final Instant NOW = Instant.parse("2027-01-15T00:00:00Z");
  private static final Instant CURRENT = Instant.parse("2026-12-28T00:00:00Z");
  private static final Instant HISTORICAL = Instant.parse("2026-11-21T00:00:00Z");
  private static final int WARMUPS = 5;
  private static final int SAMPLES = 20;
  private static final int INVOICES =
      PostedBalanceBenchmarkDataset.STUDENTS * PostedBalanceBenchmarkDataset.MONTHS.size();
  private static final Pattern LOCKING_SQL =
      Pattern.compile(
          "FOR\\s+(UPDATE|SHARE|KEY\\s+SHARE|NO\\s+KEY\\s+UPDATE)|PG_ADVISORY|LOCK\\s+TABLE",
          Pattern.CASE_INSENSITIVE);

  /** One JDBC call the producer made, kept to count statements and to EXPLAIN the exact SQL. */
  private record Call(String method, String sql, SqlParameterSource params) {}

  private final StringBuilder report = new StringBuilder();

  @Test
  void fifteenThousandInvoicesReconcileAtOneCutAndAreMeasured() throws Exception {
    String url = SharedPostgres.freshDatabase();
    try (Connection c = SharedPostgres.connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase =
            new Liquibase(
                "db/changelog/db.changelog-master.xml", resources, new JdbcConnection(c))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    // ---- Fixture ----
    BalanceReference historical;
    PostedBalanceBenchmarkDataset dataset;
    long loadStarted = System.nanoTime();
    try (var loader = pool(url, "bench-loader", null)) {
      var jdbc = new JdbcTemplate(loader);
      var tx = new TransactionTemplate(new DataSourceTransactionManager(loader));
      var capture =
          new PostedBalanceQueryAdapter(
              new PostedBalanceReadRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc), clock));
      dataset = new PostedBalanceBenchmarkDataset(jdbc, tx);
      var holder = new BalanceReference[1];
      dataset.build(m -> {
        if (m == 3) holder[0] = capture.captureReadReference(HISTORICAL);
      });
      historical = holder[0];
      jdbc.execute("ANALYZE");
      jdbc.execute("CHECKPOINT");
    }
    long loadMillis = (System.nanoTime() - loadStarted) / 1_000_000;
    assertThat(dataset.invoices).hasSize(INVOICES);

    try (var ds = pool(url, "bench-reader", null);
        var noJit = pool(url, "bench-reader-nojit", "SET jit = off")) {
      var jdbc = new JdbcTemplate(ds);
      var calls = Collections.synchronizedList(new ArrayList<Call>());
      PostedBalanceQuery query =
          new PostedBalanceQueryAdapter(
              new PostedBalanceReadRepositoryAdapter(
                  recording(new NamedParameterJdbcTemplate(jdbc), calls), clock));
      PostedBalanceQuery queryNoJit =
          new PostedBalanceQueryAdapter(
              new PostedBalanceReadRepositoryAdapter(
                  new NamedParameterJdbcTemplate(new JdbcTemplate(noJit)), clock));

      // ---- Cold: first statement on a fresh pool/backend (DB buffers stay warm from the load)
      // ----
      BalanceReference current = query.captureReadReference(CURRENT);
      calls.clear();
      long coldStart = System.nanoTime();
      BalancePage full = query.readReportAt(current, BalanceFilter.all(), Optional.empty(), 15_000);
      double coldMillis = (System.nanoTime() - coldStart) / 1e6;
      Call reportSql = calls.getLast();

      // ---- Correctness at the current reference ----
      assertThat(calls).as("one SQL statement for the whole 15,000-row page").hasSize(1);
      assertExact(full, dataset.expectedAt(current), current);
      assertThat(full.nextKey()).isEmpty();
      assertThat(LOCKING_SQL.matcher(reportSql.sql()).find()).isFalse();

      // ---- Correctness at the historical reference (later postings, old service months) ----
      calls.clear();
      BalancePage past =
          query.readReportAt(historical, BalanceFilter.all(), Optional.empty(), 15_000);
      Call historicalSql = calls.getLast();
      var expectedPast = dataset.expectedAt(historical);
      assertThat(expectedPast).hasSize(4 * PostedBalanceBenchmarkDataset.STUDENTS);
      assertExact(past, expectedPast, historical);
      Map<UUID, BigInteger> currentOutstanding = new LinkedHashMap<>();
      full.rows().forEach(r -> currentOutstanding.put(r.invoiceId(), r.positiveOutstanding()));
      long movedLater =
          past.rows().stream()
              .filter(r -> !currentOutstanding.get(r.invoiceId()).equals(r.positiveOutstanding()))
              .count();
      assertThat(movedLater)
          .as("late postings changed old invoices only after the cut")
          .isPositive();

      // ---- Paging keeps one cut and whole-filter totals ----
      calls.clear();
      BalancePage first = query.readAt(current, BalanceFilter.all(), Optional.empty(), 100);
      Call pageSql = calls.getLast();
      BalancePage second = query.readAt(current, BalanceFilter.all(), first.nextKey(), 100);
      assertThat(first.totals()).isEqualTo(full.totals());
      assertThat(second.totals()).isEqualTo(full.totals());
      assertThat(second.rows().getFirst().key()).isEqualTo(full.rows().get(100).key());

      // ---- A's real consumer: one capture + one report page, no per-invoice calls ----
      Map<String, Integer> portCalls = new LinkedHashMap<>();
      var reports =
          new ReadDebtReportHandler(
              counting(query, portCalls),
              new AllowFinance(),
              clock,
              new BusinessCalendar(clock),
              ids -> java.util.Map.of());
      calls.clear();
      DebtReport debt = reports.report(new DebtReportQuery(CURRENT, null, null, List.of("ALL")));
      assertThat(portCalls)
          .containsExactly(Map.entry("captureReadReference", 1), Map.entry("readReportAt", 1));
      assertThat(calls).hasSize(2);
      assertThat(debt.flags()).isEmpty();
      assertThat(debt.rows()).hasSize(INVOICES);
      assertThat(debt.totals().outstanding()).isEqualTo(full.totals().positiveOutstanding());
      assertThat(debt.totals().credit()).isEqualTo(full.totals().credit());

      // ---- No producer locks: a read-only transaction holds only AccessShare and gets no xid ----
      var readOnly = new TransactionTemplate(new DataSourceTransactionManager(ds));
      readOnly.setReadOnly(true);
      List<Map<String, Object>> locks =
          readOnly.execute(s -> {
            query.readReportAt(current, BalanceFilter.all(), Optional.empty(), 15_000);
            assertThat(jdbc.queryForObject("SELECT txid_current_if_assigned()", Long.class))
                .isNull();
            return jdbc.queryForList(
                "SELECT locktype, mode, relation::regclass::text AS rel FROM pg_locks WHERE pid=pg_backend_pid()");
          });
      assertThat(locks)
          .allSatisfy(l ->
              assertThat(
                      ("relation".equals(l.get("locktype"))
                              && "AccessShareLock".equals(l.get("mode")))
                          || ("virtualxid".equals(l.get("locktype"))
                              && "ExclusiveLock".equals(l.get("mode"))))
                  .as(l.toString())
                  .isTrue());

      // ---- An in-flight publisher holding the fence does not block or leak into the read ----
      double blockedReadMillis = inFlightPublisher(ds, query, current, full, dataset);

      // ---- Timings ----
      section("Environment");
      environment(jdbc, url, loadMillis, dataset, historical, current);
      section(
          "Timings (ms; " + WARMUPS + " warm-ups, " + SAMPLES + " samples; p95 = sample 19 of 20)");
      report.append("| Case | Rows | Cold (first call) | min | p50 | p95 | max |\n");
      report.append("| --- | ---: | ---: | ---: | ---: | ---: | ---: |\n");
      row(
          "Report read, ALL, current reference",
          full.rows().size(),
          coldMillis,
          sample(() -> query.readReportAt(current, BalanceFilter.all(), Optional.empty(), 15_000)));
      row(
          "Report read, ALL, jit=off",
          full.rows().size(),
          Double.NaN,
          sample(() ->
              queryNoJit.readReportAt(current, BalanceFilter.all(), Optional.empty(), 15_000)));
      BalanceFilter outstanding = BalanceFilter.outstanding();
      row(
          "Report read, OUTSTANDING",
          query.readReportAt(current, outstanding, Optional.empty(), 15_000).rows().size(),
          Double.NaN,
          sample(() -> query.readReportAt(current, outstanding, Optional.empty(), 15_000)));
      LocalDate nov = LocalDate.of(2026, 11, 1);
      BalanceFilter oneMonth =
          new BalanceFilter(
              Optional.empty(), Optional.of(nov), Optional.of(nov), BalanceFilter.Status.ALL);
      row(
          "Report read, one billing month",
          query.readReportAt(current, oneMonth, Optional.empty(), 15_000).rows().size(),
          Double.NaN,
          sample(() -> query.readReportAt(current, oneMonth, Optional.empty(), 15_000)));
      row(
          "Report read, ALL, historical reference",
          past.rows().size(),
          Double.NaN,
          sample(
              () -> query.readReportAt(historical, BalanceFilter.all(), Optional.empty(), 15_000)));
      row(
          "Ordinary page, limit 100, whole-filter totals",
          first.rows().size(),
          Double.NaN,
          sample(() -> query.readAt(current, BalanceFilter.all(), Optional.empty(), 100)));
      LocalDate due = LocalDate.of(2026, 12, 15);
      row(
          "Reminder dueOn page, limit 100",
          query.dueOn(due, current, Optional.empty(), 100).rows().size(),
          Double.NaN,
          sample(() -> query.dueOn(due, current, Optional.empty(), 100)));
      row(
          "A debt report, ALL (capture + read + Java mapping)",
          debt.rows().size(),
          Double.NaN,
          sample(() -> reports.report(new DebtReportQuery(CURRENT, null, null, List.of("ALL")))));
      report
          .append("\nRead while a publisher held the fence and an uncommitted receipt: ")
          .append(String.format("%.1f ms (not blocked, receipt invisible)%n", blockedReadMillis));

      // ---- Plans of the exact SQL the producer ran ----
      section("EXPLAIN (ANALYZE, BUFFERS, SETTINGS): report read, ALL, current reference");
      explain(jdbc, reportSql, false);
      section("Same SQL with jit=off");
      explain(jdbc, reportSql, true);
      section("EXPLAIN: report read, ALL, historical reference");
      explain(jdbc, historicalSql, false);
      section("EXPLAIN: ordinary page, limit 100");
      explain(jdbc, pageSql, false);
    }
    write();
  }

  private static void assertExact(
      BalancePage page,
      Map<UUID, PostedBalanceBenchmarkDataset.Expected> expected,
      BalanceReference ref) {
    assertThat(page.complete()).isTrue();
    assertThat(page.completenessReasons()).isEmpty();
    assertThat(page.reference()).isEqualTo(ref);
    assertThat(page.rows()).hasSize(expected.size());
    BigInteger original = BigInteger.ZERO, adjustments = BigInteger.ZERO, charges = BigInteger.ZERO;
    BigInteger receipts = BigInteger.ZERO, outstanding = BigInteger.ZERO, credit = BigInteger.ZERO;
    for (BalanceRow row : page.rows()) {
      var e = expected.get(row.invoiceId());
      assertThat(e).as("unexpected invoice %s", row.invoiceId()).isNotNull();
      assertThat(row.reference()).isEqualTo(ref);
      assertThat(row.complete()).isTrue();
      assertThat(row.studentAccountId()).isEqualTo(e.invoice().student());
      assertThat(row.billingMonth()).isEqualTo(e.invoice().billingMonth());
      assertThat(row.dueDate()).isEqualTo(e.invoice().dueDate());
      assertThat(row.invoiceReference()).isEqualTo(e.invoice().reference());
      assertThat(row.originalTotal()).isEqualTo(e.invoice().originalTotal());
      assertThat(row.netAdjustments()).isEqualTo(e.netAdjustments());
      assertThat(row.adjustedCharges()).isEqualTo(e.charges());
      assertThat(row.netReceipts()).isEqualTo(e.netReceipts());
      assertThat(row.positiveOutstanding()).isEqualTo(e.outstanding());
      assertThat(row.credit()).isEqualTo(e.credit());
      original = original.add(e.invoice().originalTotal());
      adjustments = adjustments.add(e.netAdjustments());
      charges = charges.add(e.charges());
      receipts = receipts.add(e.netReceipts());
      outstanding = outstanding.add(e.outstanding());
      credit = credit.add(e.credit());
    }
    var t = page.totals();
    assertThat(t.invoiceCount()).isEqualTo(expected.size());
    assertThat(t.originalTotal()).isEqualTo(original);
    assertThat(t.netAdjustments()).isEqualTo(adjustments);
    assertThat(t.adjustedCharges()).isEqualTo(charges);
    assertThat(t.netReceipts()).isEqualTo(receipts);
    assertThat(t.positiveOutstanding()).isEqualTo(outstanding);
    assertThat(t.credit()).isEqualTo(credit);
    assertThat(page.rows()).extracting(BalanceRow::key).isSortedAccordingTo(Comparable::compareTo);
  }

  private double inFlightPublisher(
      HikariDataSource ds,
      PostedBalanceQuery query,
      BalanceReference current,
      BalancePage before,
      PostedBalanceBenchmarkDataset dataset)
      throws Exception {
    UUID target =
        before.rows().stream()
            .filter(r -> r.positiveOutstanding().signum() > 0)
            .findFirst()
            .orElseThrow()
            .invoiceId();
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    var publisher = new PublicationWriteRepositoryAdapter(new NamedParameterJdbcTemplate(ds));
    var executor = Executors.newSingleThreadExecutor();
    try {
      var writer =
          executor.submit(() -> {
            var released = new AtomicBoolean(false);
            tx.executeWithoutResult(s -> {
              publisher.publish(
                  List.of(
                      new Posting(
                          UUID.randomUUID(),
                          target,
                          Kind.RECEIPT,
                          BigInteger.valueOf(-1_000),
                          UUID.randomUUID(),
                          dataset.actor)),
                  List.of(),
                  CURRENT);
              held.countDown();
              try {
                released.set(release.await(2, TimeUnit.MINUTES));
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
              }
              s.setRollbackOnly();
            });
            return released.get();
          });
      assertThat(held.await(1, TimeUnit.MINUTES)).isTrue();
      long start = System.nanoTime();
      var reference = query.captureReadReference(CURRENT);
      BalancePage during =
          query.readReportAt(reference, BalanceFilter.all(), Optional.empty(), 15_000);
      double millis = (System.nanoTime() - start) / 1e6;
      // The publisher must still hold its fence lock and uncommitted receipt when the read
      // returns. A reader that waited for the lock would only return after the publisher's wait
      // expired and it rolled back, so the writer would already be done here.
      assertThat(writer.isDone())
          .as("publisher still holds its transaction when the read completes")
          .isFalse();
      assertThat(reference).isEqualTo(current);
      assertThat(during.totals()).isEqualTo(before.totals());
      release.countDown();
      assertThat(writer.get(1, TimeUnit.MINUTES))
          .as("publisher was released by the reader, not by its own wait expiring")
          .isTrue();
      return millis;
    } finally {
      release.countDown();
      executor.shutdownNow();
    }
  }

  private static List<Double> sample(Supplier<?> call) {
    for (int i = 0; i < WARMUPS; i++) call.get();
    List<Double> result = new ArrayList<>();
    for (int i = 0; i < SAMPLES; i++) {
      long start = System.nanoTime();
      call.get();
      result.add((System.nanoTime() - start) / 1e6);
    }
    Collections.sort(result);
    return result;
  }

  private void row(String name, int rows, double cold, List<Double> sorted) {
    report.append(
        String.format(
            "| %s | %d | %s | %.1f | %.1f | %.1f | %.1f |%n",
            name,
            rows,
            Double.isNaN(cold) ? "-" : String.format("%.1f", cold),
            sorted.getFirst(),
            sorted.get(SAMPLES / 2 - 1),
            sorted.get(18),
            sorted.getLast()));
  }

  private void explain(JdbcTemplate jdbc, Call call, boolean jitOff) {
    var named = new NamedParameterJdbcTemplate(jdbc);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(jdbc.getDataSource()));
    tx.setReadOnly(true);
    List<String> plan =
        tx.execute(s -> {
          if (jitOff) jdbc.execute("SET LOCAL jit = off");
          return named.query(
              "EXPLAIN (ANALYZE, BUFFERS, SETTINGS) " + call.sql(),
              call.params(),
              (rs, n) -> rs.getString(1));
        });
    report.append("```text\n");
    plan.forEach(l -> report.append(l).append('\n'));
    report.append("```\n");
  }

  private void environment(
      JdbcTemplate jdbc,
      String url,
      long loadMillis,
      PostedBalanceBenchmarkDataset dataset,
      BalanceReference historical,
      BalanceReference current)
      throws Exception {
    line("Commit", git());
    line("Run at (UTC)", Instant.now().toString());
    line("PostgreSQL", jdbc.queryForObject("SELECT version()", String.class));
    for (String setting :
        List.of(
            "shared_buffers",
            "work_mem",
            "effective_cache_size",
            "jit",
            "max_parallel_workers_per_gather",
            "random_page_cost",
            "fsync",
            "max_connections"))
      line("SHOW " + setting, jdbc.queryForObject("SHOW " + setting, String.class));
    var nproc = SharedPostgres.CONTAINER.execInContainer("nproc").getStdout().strip();
    var mem =
        SharedPostgres.CONTAINER
            .execInContainer("sh", "-c", "head -1 /proc/meminfo")
            .getStdout()
            .strip();
    line("Container CPUs (nproc)", nproc);
    line("Container memory", mem);
    line("JVM", System.getProperty("java.vm.name") + " " + System.getProperty("java.version"));
    line(
        "JVM processors / max heap",
        Runtime.getRuntime().availableProcessors()
            + " / "
            + Runtime.getRuntime().maxMemory() / (1024 * 1024)
            + " MiB");
    line(
        "Host OS",
        System.getProperty("os.name")
            + " "
            + System.getProperty("os.version")
            + " "
            + System.getProperty("os.arch"));
    line("Fixture load (ms, incl. ANALYZE + CHECKPOINT)", Long.toString(loadMillis));
    line("Publications", Integer.toString(dataset.publications));
    line("Ledger postings by kind", dataset.postingCounts.toString());
    line("Receipt plans per invoice", dataset.planCounts.toString());
    line("Adjustment rows", Integer.toString(dataset.adjustmentRows));
    line("Invoice lines", Integer.toString(dataset.lineRows));
    line("Historical reference", historical.toString());
    line("Current reference", current.toString());
    line("Database", SharedPostgres.databaseName(url));
    for (String table :
        List.of(
            "finance_adjustment",
            "finance_invoice",
            "finance_invoice_line",
            "finance_ledger_event",
            "finance_month_result"))
      line(
          "Table " + table,
          jdbc.queryForObject(
              "SELECT count(*) || ' rows, ' || pg_size_pretty(pg_total_relation_size('"
                  + table
                  + "')) FROM "
                  + table,
              String.class));
  }

  private static String git() {
    try {
      var p = new ProcessBuilder("git", "rev-parse", "HEAD").redirectErrorStream(true).start();
      String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
      return p.waitFor(10, TimeUnit.SECONDS) && p.exitValue() == 0 ? out : "unknown";
    } catch (IOException | InterruptedException e) {
      return "unknown";
    }
  }

  private void section(String title) {
    report.append("\n## ").append(title).append("\n\n");
  }

  private void line(String key, String value) {
    report.append("- ").append(key).append(": ").append(value).append('\n');
  }

  private void write() throws IOException {
    Path dir = Path.of("target", "benchmark");
    Files.createDirectories(dir);
    Path file = dir.resolve("posted-balance-15k-results.md");
    Files.writeString(
        file, "# PostedBalanceQuery 15k benchmark\n" + report, StandardCharsets.UTF_8);
    System.out.println(report);
    System.out.println("Benchmark results written to " + file.toAbsolutePath());
  }

  private static HikariDataSource pool(String url, String name, String initSql) {
    var config = new HikariConfig();
    config.setJdbcUrl(url);
    config.setUsername(SharedPostgres.CONTAINER.getUsername());
    config.setPassword(SharedPostgres.CONTAINER.getPassword());
    config.setPoolName(name);
    config.setMaximumPoolSize(4);
    if (initSql != null) config.setConnectionInitSql(initSql);
    return new HikariDataSource(config);
  }

  /**
   * Records every call the producer makes on its JDBC port with SQL, so statements can be counted.
   */
  private static NamedParameterJdbcOperations recording(
      NamedParameterJdbcOperations target, List<Call> calls) {
    return (NamedParameterJdbcOperations)
        Proxy.newProxyInstance(
            PostedBalanceQueryPerformanceIT.class.getClassLoader(),
            new Class<?>[] {NamedParameterJdbcOperations.class},
            (proxy, method, args) -> {
              String sql = null;
              SqlParameterSource params = null;
              if (args != null)
                for (Object a : args) {
                  if (a instanceof String s && sql == null) sql = s;
                  if (a instanceof SqlParameterSource p) params = p;
                }
              // getJdbcOperations() carries no SQL: JIT-1 runs its SET LOCAL through it.
              if (sql != null) calls.add(new Call(method.getName(), sql, params));
              try {
                return method.invoke(target, args);
              } catch (InvocationTargetException e) {
                throw e.getCause();
              }
            });
  }

  /** Counts calls on C's port as A's consumer makes them. */
  private static PostedBalanceQuery counting(
      PostedBalanceQuery target, Map<String, Integer> counts) {
    return (PostedBalanceQuery)
        Proxy.newProxyInstance(
            PostedBalanceQueryPerformanceIT.class.getClassLoader(),
            new Class<?>[] {PostedBalanceQuery.class},
            (proxy, method, args) -> {
              counts.merge(method.getName(), 1, Integer::sum);
              try {
                return method.invoke(target, args);
              } catch (InvocationTargetException e) {
                throw e.getCause();
              }
            });
  }

  /** A Finance Staff caller: this benchmark measures the report, not the grant. */
  private static final class AllowFinance implements Permissions {
    @Override
    public boolean allows(Operation operation) {
      return operation == Operation.FINANCE_DEBT_REPORT_READ;
    }

    @Override
    public void require(Operation operation) {
      if (!allows(operation)) throw new IllegalStateException("Unexpected operation " + operation);
    }
  }
}
