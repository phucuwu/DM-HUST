package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.FinanceObligationFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * S2-F16 T004: the invoice payment changesets on a database that already holds data. A Sprint 1
 * database and a pre-F16 database keep every row and every recorded changeset, end with the same
 * schema as a fresh one, and start the service with nothing left to migrate.
 */
class InvoicePaymentMigrationIT {

  private static final String SPRINT_1_MASTER = "db/changelog/sprint1-master.xml";
  private static final String FIRST_F16 = "024-finance-payment-claims.xml";
  private static final LocalDate JANUARY = LocalDate.of(2027, 1, 1);

  private static final List<String> F16_TABLES =
      List.of(
          "finance_payment_claim",
          "finance_payment_claim_evidence",
          "finance_payment_claim_decision",
          "finance_receiving_account",
          "finance_receiving_instruction_version",
          "finance_receiving_qr",
          "finance_bank_receipt",
          "finance_receipt_exception",
          "finance_receipt_exception_resolution",
          "finance_active_receipt_posting");

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void upgradesASprintOneDatabaseKeepingAccountsRoomsAndAudit() throws Exception {
    String url = SharedPostgres.freshDatabase();
    migrate(url, SPRINT_1_MASTER);
    try (Connection c = SharedPostgres.connect(url)) {
      var jdbc = jdbc(c);
      var housing = new HousingFixtures(jdbc);
      UUID room = housing.room(housing.building(1), "1", housing.roomType(2, JANUARY), JANUARY);
      UUID resident = housing.student();
      Timestamp arrived = Timestamp.from(Instant.parse("2027-01-02T02:00:00Z"));
      jdbc.update(
          "INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date,"
              + " expected_end_date, checked_in_at, created_at, updated_at)"
              + " VALUES (?, ?, ?, 'CHECKED_IN', ?, ?, ?, now(), now())",
          UUID.randomUUID(),
          room,
          resident,
          JANUARY,
          LocalDate.of(2027, 6, 30),
          arrived);
      audit(jdbc, resident);
    }

    assertUpgradeKeepsEverything(url);
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void upgradesAPreF16DatabaseKeepingInvoicesBalancesAndHousing() throws Exception {
    String url = FinanceSchemaFixtureSupport.upgradeFrom(FIRST_F16);
    UUID invoice;
    try (Connection c = SharedPostgres.connect(url)) {
      var jdbc = jdbc(c);
      var housing = new HousingFixtures(jdbc);
      var type = housing.roomType(2, JANUARY);
      UUID room = housing.room(housing.building(1), "1", type, JANUARY);
      UUID resident = housing.student();
      housing.assignment(
          room,
          resident,
          "CHECKED_IN",
          JANUARY,
          LocalDate.of(2027, 6, 30),
          Instant.parse("2027-01-02T02:00:00Z"));
      var obligations =
          new FinanceObligationFixtures(jdbc, new DataSourceTransactionManager(source(jdbc)));
      invoice = obligations.issue(resident, JANUARY, room, type.id());
      obligations.pay(resident, invoice);
      evidence(jdbc, UUID.randomUUID(), "READING_SOURCE", resident);
      adjust(jdbc, invoice, resident);
      audit(jdbc, resident);
    }

    assertUpgradeKeepsEverything(url);
    // F16 extends F15's action table: the action it finds stays, with no claim made up for it.
    assertThat(
            rows(
                url,
                "SELECT kind || '|' || coalesce(claim_id::text, 'no claim') || '|'"
                    + " || (invoice_id = target_invoice_id) FROM finance_payment_posting_action"))
        .containsExactly("CONFIRM|no claim|true");

    // The invoice reads the same balance.
    try (var app = AppRunner.start(AppRunner.database(url), null, MutableClockConfig.class)) {
      app.getBean(MutableClock.class).set(Instant.parse("2027-02-05T00:00:00Z"));
      var balances = app.getBean(PostedBalanceQuery.class);
      var reference = balances.captureReadReference(Instant.parse("2027-02-04T00:00:00Z"));
      var everything =
          new BalanceFilter(
              Optional.empty(), Optional.empty(), Optional.empty(), BalanceFilter.Status.ALL);
      assertThat(balances.readAt(reference, everything, Optional.empty(), 10).rows())
          .singleElement()
          .satisfies(row -> {
            assertThat(row.complete()).isTrue();
            assertThat(row.invoiceId()).isEqualTo(invoice);
            assertThat(row.invoiceReference()).isEqualTo(invoice.toString());
            assertThat(row.originalTotal()).isEqualTo(BigInteger.valueOf(100));
            assertThat(row.netAdjustments()).isEqualTo(BigInteger.valueOf(-30));
            assertThat(row.netReceipts()).isEqualTo(BigInteger.valueOf(100));
            assertThat(row.positiveOutstanding()).isEqualTo(BigInteger.ZERO);
            assertThat(row.credit()).isEqualTo(BigInteger.valueOf(30));
          });
    }
  }

  private static void assertUpgradeKeepsEverything(String url) throws Exception {
    var history = history(url);
    var columns = columns(url);
    var data = data(url, columns);
    assertThat(data.values().stream().filter(rows -> !rows.isEmpty()).count()).isGreaterThan(5);

    migrate(url, FinanceSchemaFixtureSupport.MASTER);

    var upgraded = history(url);
    assertThat(upgraded.subList(0, history.size())).isEqualTo(history);
    assertThat(data(url, columns)).isEqualTo(data);
    for (String table : F16_TABLES) {
      assertThat(rows(url, "SELECT count(*)::text FROM " + table)).as(table).containsExactly("0");
    }

    String fresh = SharedPostgres.freshDatabase();
    migrate(fresh, FinanceSchemaFixtureSupport.MASTER);
    assertThat(schema(url)).isEqualTo(schema(fresh));

    // The service's own start applies nothing more, and Hibernate accepts the schema.
    try (var app = AppRunner.start(AppRunner.database(url), null)) {
      assertThat(app.isActive()).isTrue();
    }
    assertThat(history(url)).isEqualTo(upgraded);
  }

  // --- What a database holds -------------------------------------------------------------------

  private static List<String> history(String url) throws Exception {
    return rows(
        url,
        "SELECT id || '|' || author || '|' || filename || '|' || md5sum || '|' || orderexecuted"
            + " FROM databasechangelog ORDER BY orderexecuted");
  }

  /** The columns of every table, without Liquibase's own. */
  private static Map<String, String> columns(String url) throws Exception {
    var result = new LinkedHashMap<String, String>();
    for (String row :
        rows(
            url,
            "SELECT c.table_name || '=' || string_agg(quote_ident(c.column_name), ','"
                + " ORDER BY c.column_name) FROM information_schema.columns c"
                + " JOIN information_schema.tables t USING (table_schema, table_name)"
                + " WHERE c.table_schema = 'public' AND t.table_type = 'BASE TABLE'"
                + " AND c.table_name NOT LIKE 'databasechangelog%'"
                + " GROUP BY c.table_name ORDER BY c.table_name")) {
      int split = row.indexOf('=');
      result.put(row.substring(0, split), row.substring(split + 1));
    }
    return result;
  }

  /** Every row of {@code columns}' tables, in those columns alone. */
  private static Map<String, List<String>> data(String url, Map<String, String> columns)
      throws Exception {
    var result = new LinkedHashMap<String, List<String>>();
    for (var table : columns.entrySet()) {
      result.put(
          table.getKey(),
          rows(
              url,
              "SELECT row_to_json(r)::text FROM (SELECT "
                  + table.getValue()
                  + " FROM "
                  + table.getKey()
                  + ") r ORDER BY 1"));
    }
    return result;
  }

  /** Columns, constraints, indexes and triggers, whatever the order they were created in. */
  private static List<String> schema(String url) throws Exception {
    return rows(
        url,
        """
        SELECT definition FROM (
          SELECT 'column ' || table_name || '.' || column_name || ' ' || udt_name || ' '
                 || coalesce(character_maximum_length::text, '-') || ' '
                 || coalesce(numeric_precision::text, '-') || ' '
                 || coalesce(datetime_precision::text, '-') || ' ' || is_nullable || ' '
                 || coalesce(collation_name, '-') || ' ' || coalesce(column_default, '-')
                 AS definition
          FROM information_schema.columns
          WHERE table_schema = 'public' AND table_name NOT LIKE 'databasechangelog%'
          UNION ALL
          SELECT 'constraint ' || conrelid::regclass || ' ' || conname || ' '
                 || pg_get_constraintdef(oid)
          FROM pg_constraint
          WHERE connamespace = 'public'::regnamespace AND conrelid <> 0
            AND conrelid::regclass::text NOT LIKE 'databasechangelog%'
          UNION ALL
          SELECT 'index ' || indexdef FROM pg_indexes
          WHERE schemaname = 'public' AND tablename NOT LIKE 'databasechangelog%'
          UNION ALL
          SELECT 'trigger ' || pg_get_triggerdef(oid) FROM pg_trigger WHERE NOT tgisinternal
        ) d ORDER BY definition COLLATE "C"
        """);
  }

  private static List<String> rows(String url, String sql) throws Exception {
    var result = new ArrayList<String>();
    try (var c = SharedPostgres.connect(url);
        var s = c.createStatement();
        var r = s.executeQuery(sql)) {
      while (r.next()) result.add(r.getString(1));
    }
    return result;
  }

  // --- Writing the older databases -------------------------------------------------------------

  /** As the service migrates: with the business zone the housing backfills read. */
  private static void migrate(String url, String changelog) throws Exception {
    try (Connection c = SharedPostgres.connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase = new Liquibase(changelog, resources, new JdbcConnection(c))) {
      liquibase.setChangeLogParameter("dms.businessTimezone", "Asia/Ho_Chi_Minh");
      liquibase.update(new Contexts(), new LabelExpression());
    }
  }

  private static JdbcTemplate jdbc(Connection connection) {
    return new JdbcTemplate(new SingleConnectionDataSource(connection, true));
  }

  private static SingleConnectionDataSource source(JdbcTemplate jdbc) {
    return (SingleConnectionDataSource) jdbc.getDataSource();
  }

  private static void audit(JdbcTemplate jdbc, UUID actor) {
    jdbc.update(
        "INSERT INTO audit_event (id, occurred_at, actor_type, actor_account_id, event_type,"
            + " target_type, target_id, outcome, new_values)"
            + " VALUES (?, now(), 'USER', ?, 'SYNTHETIC_EVENT', 'ACCOUNT', ?, 'SUCCESS', '{\"a\":1}')",
        UUID.randomUUID(),
        actor,
        actor.toString());
  }

  private static void evidence(JdbcTemplate jdbc, UUID id, String kind, UUID actor) {
    jdbc.update(
        "INSERT INTO finance_evidence (id, kind, content, sha256, size_bytes, media_type, actor_id,"
            + " created_at, retention_held)"
            + " VALUES (?, ?, decode('61', 'hex'), encode(sha256(decode('61', 'hex')), 'hex'), 1,"
            + " 'text/plain', ?, now(), false)",
        id,
        kind,
        actor);
  }

  /** Takes 30 off the invoice, as a corrected charge does. */
  private static void adjust(JdbcTemplate jdbc, UUID invoice, UUID actor) {
    UUID evidence = UUID.randomUUID();
    UUID origin = UUID.randomUUID();
    UUID adjustment = UUID.randomUUID();
    var publisher = new PublicationWriteRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc));
    new TransactionTemplate(new DataSourceTransactionManager(source(jdbc)))
        .executeWithoutResult(s -> {
          evidence(jdbc, evidence, "CORRECTION", actor);
          jdbc.update(
              "INSERT INTO finance_source_correction (id, source_kind, source_id,"
                  + " previous_revision, corrected_revision, evidence_reference, reason, actor_id,"
                  + " recorded_at) VALUES (?, 'SYNTHETIC', ?, '1', '2', ?, 'Corrected', ?, now())",
              origin,
              invoice,
              evidence,
              actor);
          jdbc.queryForList("SELECT id FROM user_account WHERE id = ? FOR KEY SHARE", actor);
          jdbc.queryForList("SELECT id FROM finance_invoice WHERE id = ? FOR UPDATE", invoice);
          var posted =
              publisher.publish(
                  List.of(
                      new Posting(
                          UUID.randomUUID(),
                          invoice,
                          Kind.ADJUSTMENT,
                          BigInteger.valueOf(-30),
                          adjustment,
                          actor)),
                  List.of(),
                  Instant.parse("2027-02-03T00:00:00Z"));
          jdbc.update(
              "INSERT INTO finance_adjustment (id, invoice_id, amount, reason, actor, posted_at,"
                  + " service_period, source_correction_identity, ledger_revision)"
                  + " VALUES (?, ?, -30, 'Corrected charge', ?, ?, ?, ?, ?)",
              adjustment,
              invoice,
              actor,
              Timestamp.from(posted.postedAt()),
              JANUARY,
              origin,
              posted.revision());
        });
  }
}
