package vn.edu.hust.dmhust.modules.notification.application.debtreport;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceQueryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.domain.DebtReportLine;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The cross-owner check of S2-F17 T025/T026: the debt report computed from C's real {@code
 * PostedBalanceQuery} v1 over C's ledger on real PostgreSQL. The Finance tables are not yet in the
 * master changelog, so, like C's own {@code PostedBalanceQueryIT}, this applies the master and then
 * each Finance changelog to a fresh database and seeds synthetic invoices and postings with C's own
 * writer. No HTTP: the HTTP behaviour is in {@code DebtReportIT} on the balance double.
 */
class DebtReportPostedBalanceIT {

  private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");
  private static final Instant REFERENCE = Instant.parse("2026-11-01T00:00:00Z");
  private static final LocalDate DUE_A = LocalDate.of(2026, 10, 15);
  private static final LocalDate DUE_B = LocalDate.of(2026, 9, 15);

  private JdbcTemplate jdbc;
  private TransactionTemplate tx;
  private PublicationWriteRepositoryAdapter publisher;
  private ReadDebtReportHandler reports;
  private UUID room;
  private UUID roomType;

  @BeforeEach
  void freshFinanceDatabase() throws Exception {
    String url = SharedPostgres.freshDatabase();
    migrate(url, "db/changelog/db.changelog-master.xml");
    Resource[] finance =
        new PathMatchingResourcePatternResolver()
            .getResources("classpath*:db/changelog/finance/*.xml");
    Arrays.sort(finance, Comparator.comparing(Resource::getFilename));
    for (Resource file : finance) {
      migrate(url, "db/changelog/finance/" + file.getFilename());
    }
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    jdbc = new JdbcTemplate(ds);
    tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    var named = new NamedParameterJdbcTemplate(jdbc);
    publisher = new PublicationWriteRepositoryAdapter(named);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    PostedBalanceQuery balances =
        new PostedBalanceQueryAdapter(new PostedBalanceReadRepositoryAdapter(named, clock));
    reports =
        new ReadDebtReportHandler(balances, new AllowFinance(), clock, new BusinessCalendar(clock));
    var housing = new HousingFixtures(jdbc);
    var type =
        housing.roomType("Synthetic debt report", 1, 100, "ACTIVE", LocalDate.of(2026, 1, 1));
    roomType = type.id();
    room = housing.room(housing.building(1), "101", type, LocalDate.of(2026, 1, 1));
  }

  @Test
  @Tag("AC-S2-F17-006-01")
  @Tag("AC-S2-F17-006-02")
  @Tag("AC-S2-F17-006-03")
  @Tag("AC-S2-F17-006-04")
  @Tag("AC-S2-F17-006-05")
  void theReviewExampleOnCsLedgerReconcilesAndAPastReferenceStaysStable() {
    UUID student = student();
    UUID b =
        original(
            student,
            YearMonth.of(2026, 9),
            DUE_B,
            100_000,
            Instant.parse("2026-09-01T00:00:00Z"),
            true);
    post(b, Kind.RECEIPT, -120_000, Instant.parse("2026-09-10T00:00:00Z"));
    UUID a =
        original(
            student,
            YearMonth.of(2026, 10),
            DUE_A,
            1_000_000,
            Instant.parse("2026-10-01T00:00:00Z"),
            true);
    adjustment(
        a, student, 50_000, LocalDate.of(2026, 10, 1), Instant.parse("2026-10-05T00:00:00Z"));
    post(a, Kind.RECEIPT, -400_000, Instant.parse("2026-10-10T00:00:00Z"));
    // A Pending 200,000 VND claim is not a ledger posting, so 2.06 gives it to nobody.

    DebtReport all = reports.report(query(REFERENCE, student, "ALL"));

    assertThat(all.flags()).isEmpty();
    assertThat(all.coverage().complete()).isTrue();
    assertThat(all.rows()).extracting(DebtReportLine::invoiceId).containsExactly(b, a);
    DebtReportLine lineA = all.rows().get(1);
    assertThat(lineA.billingMonth()).isEqualTo(YearMonth.of(2026, 10));
    assertThat(lineA.dueDate()).isEqualTo(DUE_A);
    assertThat(lineA.originalCharges()).isEqualTo(vnd(1_000_000));
    assertThat(lineA.netAdjustments()).isEqualTo(vnd(50_000));
    assertThat(lineA.adjustedCharges()).isEqualTo(vnd(1_050_000));
    assertThat(lineA.netConfirmedReceipts()).isEqualTo(vnd(400_000));
    assertThat(lineA.outstanding()).isEqualTo(vnd(650_000));
    assertThat(all.rows().get(0).credit()).isEqualTo(vnd(20_000));
    assertThat(all.totals())
        .isEqualTo(new DebtReportTotals(vnd(650_000), vnd(650_000), vnd(20_000)));
    assertThat(all.studentTotals())
        .containsExactly(new StudentDebtTotal(student, vnd(650_000), vnd(20_000)));
    assertThat(reports.report(query(REFERENCE, student)).rows())
        .extracting(DebtReportLine::invoiceId)
        .containsExactly(a);
    assertThat(reports.report(query(REFERENCE, student, "CREDIT")).rows())
        .extracting(DebtReportLine::invoiceId)
        .containsExactly(b);

    post(a, Kind.RECEIPT, -100_000, Instant.parse("2026-11-10T00:00:00Z"));
    DebtReport afterReceipt =
        reports.report(query(Instant.parse("2026-11-11T00:00:00Z"), student, "ALL"));
    assertThat(afterReceipt.rows().get(1).outstanding()).isEqualTo(vnd(550_000));
    assertThat(afterReceipt.rows().get(1).billingMonth()).isEqualTo(YearMonth.of(2026, 10));
    post(a, Kind.REVERSAL, 100_000, Instant.parse("2026-11-12T00:00:00Z"));
    assertThat(
            reports
                .report(query(Instant.parse("2026-11-11T00:00:00Z"), student, "ALL"))
                .rows()
                .get(1)
                .outstanding())
        .isEqualTo(vnd(550_000));
    assertThat(
            reports
                .report(query(Instant.parse("2026-11-13T00:00:00Z"), student, "ALL"))
                .rows()
                .get(1)
                .outstanding())
        .isEqualTo(vnd(650_000));
    // Later postings leave the result at the earlier reference, and so its fingerprint, unchanged.
    assertThat(reports.report(query(REFERENCE, student, "ALL")).resultFingerprint())
        .isEqualTo(all.resultFingerprint());
  }

  @Test
  @Tag("AC-S2-F17-006-06")
  void anIncompleteBalanceOfCsLedgerIsFlaggedWithoutAFinalTotal() {
    UUID student = student();
    original(
        student,
        YearMonth.of(2026, 10),
        DUE_A,
        100_000,
        Instant.parse("2026-10-01T00:00:00Z"),
        true);
    UUID missingLines =
        original(
            student,
            YearMonth.of(2026, 9),
            DUE_A,
            100_000,
            Instant.parse("2026-10-02T00:00:00Z"),
            false);

    DebtReport report = reports.report(query(REFERENCE, student, "ALL"));

    assertThat(report.coverage().complete()).isFalse();
    assertThat(report.coverage().reasons()).contains("MISSING");
    assertThat(report.totals()).isEqualTo(DebtReportTotals.withheld());
    assertThat(report.studentTotals()).containsExactly(new StudentDebtTotal(student, null, null));
    assertThat(report.flags())
        .extracting(DebtReportFlag::scope, DebtReportFlag::problem)
        .contains(
            org.assertj.core.groups.Tuple.tuple("REPORT", "INCOMPLETE"),
            org.assertj.core.groups.Tuple.tuple("INVOICE", "INCOMPLETE"));
    assertThat(report.rows())
        .filteredOn(l -> l.invoiceId().equals(missingLines))
        .singleElement()
        .satisfies(l -> assertThat(l.complete()).isFalse());

    DebtReport empty = reports.report(query(REFERENCE, UUID.randomUUID(), "ALL"));
    assertThat(empty.flags()).isEmpty();
    assertThat(empty.totals())
        .isEqualTo(new DebtReportTotals(BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO));
  }

  private static BigInteger vnd(long amount) {
    return BigInteger.valueOf(amount);
  }

  private static DebtReportQuery query(Instant reference, UUID student, String... status) {
    return new DebtReportQuery(reference, student, null, List.of(status));
  }

  private UUID student() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        id,
        id + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic debt','PENDING',now(),now(),now())",
        id,
        id.toString().replace("-", "").substring(0, 20));
    return id;
  }

  /** An issued invoice with its ORIGINAL posting, as C's own PostedBalanceQueryIT seeds one. */
  private UUID original(
      UUID student, YearMonth month, LocalDate due, long amount, Instant issuedAt, boolean line) {
    return tx.execute(s -> {
      long next =
          jdbc.queryForObject(
              "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
      UUID result = UUID.randomUUID();
      UUID revision = UUID.randomUUID();
      UUID invoice = UUID.randomUUID();
      LocalDate service = month.atDay(1);
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
          result,
          student,
          service,
          revision);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
          revision,
          result,
          Timestamp.from(issuedAt),
          student);
      jdbc.update(
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,?,?,?)",
          invoice,
          result,
          "INV-" + invoice,
          Timestamp.from(issuedAt),
          due,
          amount,
          revision,
          next);
      if (line) {
        jdbc.update(
            "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',1,?,1,'{}',?,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
            UUID.randomUUID(),
            invoice,
            room,
            roomType,
            service,
            service.lengthOfMonth(),
            amount);
      }
      lock(student, invoice);
      publisher.publish(
          List.of(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  Kind.ORIGINAL,
                  BigInteger.valueOf(amount),
                  invoice,
                  student)),
          List.of(),
          issuedAt);
      return invoice;
    });
  }

  private void post(UUID invoice, Kind kind, long signedAmount, Instant when) {
    tx.executeWithoutResult(s -> {
      UUID actor =
          jdbc.queryForObject(
              "SELECT r.student_account_id FROM finance_invoice i JOIN finance_month_result r ON r.id=i.month_result_id WHERE i.id=?",
              UUID.class,
              invoice);
      lock(actor, invoice);
      publisher.publish(
          List.of(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  kind,
                  BigInteger.valueOf(signedAmount),
                  UUID.randomUUID(),
                  actor)),
          List.of(),
          when);
    });
  }

  /** A posted charge adjustment with its source correction, as C's PostedBalanceQueryIT does. */
  private void adjustment(UUID invoice, UUID actor, long amount, LocalDate period, Instant when) {
    tx.executeWithoutResult(s -> {
      UUID evidence = UUID.randomUUID();
      UUID correction = UUID.randomUUID();
      UUID adjustment = UUID.randomUUID();
      new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc))
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic posted correction evidence".getBytes(StandardCharsets.UTF_8),
                  actor,
                  when));
      jdbc.update(
          "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic posted correction',?,?)",
          correction,
          UUID.randomUUID(),
          evidence,
          actor,
          Timestamp.from(when));
      lock(actor, invoice);
      var published =
          publisher.publish(
              List.of(
                  new Posting(
                      UUID.randomUUID(),
                      invoice,
                      Kind.ADJUSTMENT,
                      BigInteger.valueOf(amount),
                      adjustment,
                      actor)),
              List.of(),
              when);
      jdbc.update(
          "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision) VALUES (?,?,?,'Synthetic posted correction',?,?,?,?,?)",
          adjustment,
          invoice,
          amount,
          actor,
          Timestamp.from(published.postedAt()),
          period,
          correction,
          published.revision());
    });
  }

  private void lock(UUID actor, UUID invoice) {
    jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", actor);
    jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
  }

  private static void migrate(String url, String path) throws Exception {
    try (Connection c = SharedPostgres.connect(url);
        var resources = new ClassLoaderResourceAccessor();
        var liquibase = new Liquibase(path, resources, new JdbcConnection(c))) {
      liquibase.update(new Contexts(), new LabelExpression());
    }
  }

  /** A Finance Staff caller: this test checks the report, not the grant. */
  private static final class AllowFinance implements Permissions {
    @Override
    public boolean allows(Operation operation) {
      return operation == Operation.FINANCE_DEBT_REPORT_READ;
    }

    @Override
    public void require(Operation operation) {
      if (!allows(operation)) {
        throw new IllegalStateException("Only the report read is expected: " + operation);
      }
    }
  }
}
