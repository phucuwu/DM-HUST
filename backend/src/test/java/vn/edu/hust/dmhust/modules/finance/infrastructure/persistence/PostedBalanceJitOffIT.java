package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.InvoiceKey;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.AdjustmentAtReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.InvoiceSnapshotReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceQueryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceReadRepositoryAdapter;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * Decision JIT-1 (S2-F15 record 29) on real PostgreSQL: every posted-balance statement runs with
 * JIT compilation off, inside a transaction, and the setting ends with that transaction.
 *
 * <p>The whole test uses one physical connection whose session has {@code jit = on} and {@code
 * jit_above_cost = 0}, so PostgreSQL would JIT compile any statement unless the read turned it off.
 * A probe on the producer's JDBC port runs on the same connection and transaction just before the
 * posted-balance statement: it records {@code current_setting('jit')} and the {@code EXPLAIN
 * ANALYZE} of that exact statement, whose JSON has a {@code JIT} section only when JIT compiled.
 */
class PostedBalanceJitOffIT {
  private static final Instant NOW = Instant.parse("2027-01-15T00:00:00Z");
  private static final Instant AS_OF = Instant.parse("2027-01-01T00:00:00Z");

  /** What the probe saw just before one posted-balance statement. */
  private record Seen(String jit, String plan) {}

  /** The producer's JDBC port, probing the session from inside the read's own transaction. */
  private static final class Probe extends NamedParameterJdbcTemplate {
    private final List<Seen> seen = new ArrayList<>();

    Probe(JdbcTemplate jdbc) {
      super(jdbc);
    }

    @Override
    public <T> T query(String sql, SqlParameterSource params, ResultSetExtractor<T> extractor) {
      String jit =
          getJdbcOperations().queryForObject("SELECT current_setting('jit')", String.class);
      seen.add(new Seen(jit, plan(this, sql, params)));
      return super.query(sql, params, extractor);
    }
  }

  private SingleConnectionDataSource ds;
  private JdbcTemplate jdbc;
  private TransactionTemplate tx;
  private Probe probe;
  private PostedBalanceQuery balances;

  @BeforeEach
  void oneConnectionWithJitForcedOn() throws Exception {
    String url = SharedPostgres.freshDatabase();
    try (Connection c = SharedPostgres.connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase =
            new Liquibase(
                "db/changelog/db.changelog-master.xml", resources, new JdbcConnection(c))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
    ds =
        new SingleConnectionDataSource(
            url,
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword(),
            true);
    jdbc = new JdbcTemplate(ds);
    jdbc.execute("SET jit = on");
    jdbc.execute("SET jit_above_cost = 0");
    jdbc.execute("SET jit_inline_above_cost = 0");
    jdbc.execute("SET jit_optimize_above_cost = 0");
    tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    probe = new Probe(jdbc);
    balances =
        new PostedBalanceQueryAdapter(
            new PostedBalanceReadRepositoryAdapter(probe, Clock.fixed(NOW, ZoneOffset.UTC)));
  }

  @AfterEach
  void close() {
    ds.destroy();
  }

  @Test
  @Tag("AC-S2-F15-008-05")
  void readWithoutCallerTransactionRunsInItsOwnTransactionWithoutJitAndDoesNotLeak() {
    assertThat(jdbc.queryForObject("SELECT pg_jit_available()", Boolean.class))
        .as("the server can JIT compile, so an absent JIT section means JIT was off")
        .isTrue();
    BalanceReference ref = balances.captureReadReference(AS_OF);
    String pid = backend();

    balances.readReportAt(ref, BalanceFilter.all(), Optional.empty(), 15_000);

    assertThat(probe.seen).singleElement().satisfies(this::jitOff);
    assertThat(backend()).as("same physical connection").isEqualTo(pid);
    assertThat(show()).as("next autocommit statement on the connection").isEqualTo("on");
    assertThat(nextTransaction()).as("next transaction on the connection").isEqualTo("on");
    assertThat(
            plan(
                new NamedParameterJdbcTemplate(jdbc),
                "SELECT sum(x) FROM generate_series(1, 1000) AS g(x)",
                null))
        .as("control: the session itself still JIT compiles")
        .contains("\"JIT\"");
  }

  @Test
  @Tag("AC-S2-F15-008-05")
  void readInsideCallerTransactionLastsUntilThatTransactionEndsOnly() {
    BalanceReference ref = balances.captureReadReference(AS_OF);

    String during =
        tx.execute(s -> {
          assertThat(show()).isEqualTo("on");
          balances.readReportAt(ref, BalanceFilter.all(), Optional.empty(), 15_000);
          return show();
        });
    assertThat(during).as("SET LOCAL lasts until the caller's transaction ends").isEqualTo("off");
    assertThat(show()).isEqualTo("on");

    tx.executeWithoutResult(s -> {
      balances.dueOn(AS_OF.atZone(ZoneOffset.UTC).toLocalDate(), ref, Optional.empty(), 100);
      var key = new InvoiceKey(LocalDate.of(2026, 1, 1), new UUID(0, 1), new UUID(0, 2));
      balances.reportRowsAfter(ref, BalanceFilter.all(), key, 100);
      s.setRollbackOnly();
    });
    assertThat(show()).as("after a rolled-back caller transaction").isEqualTo("on");
    assertThat(nextTransaction()).isEqualTo("on");
    assertThat(probe.seen).hasSize(3).allSatisfy(this::jitOff);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void invoiceAndAdjustmentReadsOfThePostedBasisAlsoRunWithoutJit() {
    var ref =
        new PostedBalanceReadRepositoryAdapter(
            new NamedParameterJdbcTemplate(jdbc), Clock.fixed(NOW, ZoneOffset.UTC));
    BalanceReference cut = ref.capture(AS_OF);

    new InvoiceSnapshotReadRepositoryAdapter(probe)
        .read(cut, null, null, null, 0, 10, InvoiceSnapshotReadRepository.Sort.ID_ASC);
    new InvoiceSnapshotReadRepositoryAdapter(probe)
        .list(cut, null, 0, 10, InvoiceSnapshotReadRepository.Sort.ISSUED_DESC);
    new AdjustmentAtReadRepositoryAdapter(probe)
        .history(UUID.randomUUID(), cut, 0, 10, AdjustmentAtReadRepository.Sort.ID_ASC);

    assertThat(probe.seen).hasSize(3).allSatisfy(this::jitOff);
    assertThat(show()).isEqualTo("on");
    assertThat(nextTransaction()).isEqualTo("on");
  }

  private void jitOff(Seen seen) {
    assertThat(seen.jit()).isEqualTo("off");
    assertThat(seen.plan()).doesNotContain("\"JIT\"");
  }

  private String show() {
    return jdbc.queryForObject("SHOW jit", String.class);
  }

  private String nextTransaction() {
    return tx.execute(s -> show());
  }

  private String backend() {
    return jdbc.queryForObject("SELECT pg_backend_pid()::text", String.class);
  }

  /** EXPLAIN ANALYZE of the exact statement on the same connection, bypassing the probe. */
  private static String plan(
      NamedParameterJdbcTemplate named, String sql, SqlParameterSource params) {
    var plain = new NamedParameterJdbcTemplate(named.getJdbcOperations());
    List<String> rows =
        plain.query(
            "EXPLAIN (ANALYZE, FORMAT JSON) " + sql,
            params == null ? new MapSqlParameterSource() : params,
            (rs, n) -> rs.getString(1));
    return String.join("\n", rows);
  }
}
