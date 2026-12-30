package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.clearance.FinancialReadinessResult;
import vn.edu.hust.dmhust.modules.finance.application.clearance.FinancialReadinessResult.IncompleteReason;
import vn.edu.hust.dmhust.modules.finance.application.clearance.ReadFinancialReadinessHandler;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * C's own readiness inputs (C-10) on real Finance tables. Receipts here are synthetic
 * already-posted ledger facts, not an F16 adapter; the required months are given directly here.
 * {@code FinancialReadinessQueryIT} derives them from D's residency facts for a real stay.
 */
class FinancialReadinessIT {
  private static final Instant ISSUE = Instant.parse("2026-12-01T00:00:00Z");
  private static final Instant LATE = ISSUE.plusSeconds(86400);
  private static final Instant NOW = Instant.parse("2026-12-09T00:00:00Z");
  private static final LocalDate DUE = LocalDate.of(2026, 12, 3);
  private static final LocalDate NOT_YET_DUE = LocalDate.of(2027, 1, 10);
  private static final LocalDate OCT = LocalDate.of(2026, 10, 1);
  private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
  private static final LocalDate DEC = LocalDate.of(2026, 12, 1);

  @Test
  @Tag("AC-S2-F15-009-01")
  void notYetDueDebtCountsAndAnotherInvoicesCreditNeverClearsIt() throws Exception {
    var f = fixture();
    UUID credited = original(f, f.student, 10, DUE, true);
    original(f, f.student, 11, NOT_YET_DUE, true);
    // Synthetic posted receipt: October is overpaid by 200, November is not yet due and unpaid.
    post(f, credited, Kind.RECEIPT, -300, LATE);
    UUID other = UUID.randomUUID();
    student(f.jdbc, other);
    UUID paid = original(f, other, 10, DUE, true);
    var last = post(f, paid, Kind.RECEIPT, -100, LATE);
    var ref = f.balances.captureReadReference(NOW);

    var owing = f.handler.evaluate(f.student, Set.of(OCT, NOV), ref);
    assertThat(owing.hasPositivePostedDebt()).contains(true);
    assertThat(owing.sourceComplete()).isTrue();
    assertThat(owing.finalChargesComplete()).isTrue();
    assertThat(owing.blockingCategories()).containsExactly(ReadinessBlock.POSITIVE_POSTED_BALANCE);
    assertThat(owing.ready()).isFalse();

    var clear = f.handler.evaluate(other, Set.of(OCT), ref);
    assertThat(clear.hasPositivePostedDebt()).contains(false);
    assertThat(clear.blockingCategories()).isEmpty();
    assertThat(clear.ready()).isTrue();
    assertThat(clear.financeRevision()).isEqualTo(last.revision());
    assertThat(FinancialReadinessResult.class.getRecordComponents())
        .extracting(RecordComponent::getType)
        .doesNotContain(BigInteger.class, BigDecimal.class);
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void everyRequiredMonthNeedsAnIssuedOrNoChargeResultAndAReopenedPreviewIsUnresolved()
      throws Exception {
    var f = fixture();
    UUID october = original(f, f.student, 10, DUE, true);
    post(f, october, Kind.RECEIPT, -100, LATE);
    result(f, f.student, NOV, "NO_CHARGE");
    var ref = f.balances.captureReadReference(NOW);

    var awaitingDecember = f.handler.evaluate(f.student, Set.of(OCT, NOV, DEC), ref);
    assertThat(awaitingDecember.hasPositivePostedDebt()).contains(false);
    assertThat(awaitingDecember.sourceComplete()).isTrue();
    assertThat(awaitingDecember.finalChargesComplete()).isFalse();
    assertThat(awaitingDecember.unresolvedMonths()).containsExactly(DEC);
    assertThat(awaitingDecember.blockingCategories())
        .containsExactly(ReadinessBlock.UNRESOLVED_FINAL_CHARGES);

    assertThat(f.handler.evaluate(f.student, Set.of(OCT, NOV), ref).ready()).isTrue();

    reopen(f, october);
    var old = f.handler.evaluate(f.student, Set.of(OCT, NOV), ref);
    assertThat(old.incompleteReasons()).containsExactly(IncompleteReason.STALE_REFERENCE);
    assertThat(old.hasPositivePostedDebt()).isEmpty();
    assertThat(old.blockingCategories())
        .containsExactlyInAnyOrder(
            ReadinessBlock.FINANCE_INCOMPLETE, ReadinessBlock.UNRESOLVED_FINAL_CHARGES);

    var fresh =
        f.handler.evaluate(f.student, Set.of(OCT, NOV), f.balances.captureReadReference(NOW));
    assertThat(fresh.sourceComplete()).isTrue();
    assertThat(fresh.hasPositivePostedDebt()).contains(false);
    assertThat(fresh.unresolvedMonths()).containsExactly(OCT);
    assertThat(fresh.blockingCategories()).containsExactly(ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void incompleteStaleOrInconsistentSourcesNeverReadAsDebtFree() throws Exception {
    var f = fixture();
    UUID paid = original(f, f.student, 10, DUE, true);
    var receipt = post(f, paid, Kind.RECEIPT, -100, LATE);
    var ref = f.balances.captureReadReference(NOW);
    assertThat(f.handler.evaluate(f.student, Set.of(OCT), ref).ready()).isTrue();

    // A later reversal makes October owe again; the earlier cut must not still say debt-free.
    post(f, paid, Kind.REVERSAL, 100, LATE.plusSeconds(1));
    var stale = f.handler.evaluate(f.student, Set.of(OCT), ref);
    assertThat(stale.ready()).isFalse();
    assertThat(stale.hasPositivePostedDebt()).isEmpty();
    assertThat(stale.incompleteReasons()).containsExactly(IncompleteReason.STALE_REFERENCE);
    assertThat(stale.blockingCategories()).containsExactly(ReadinessBlock.FINANCE_INCOMPLETE);
    assertThat(stale.financeRevision()).isEqualTo(receipt.revision());
    var now = f.handler.evaluate(f.student, Set.of(OCT), f.balances.captureReadReference(NOW));
    assertThat(now.hasPositivePostedDebt()).contains(true);
    assertThat(now.blockingCategories()).containsExactly(ReadinessBlock.POSITIVE_POSTED_BALANCE);

    UUID missingLines = UUID.randomUUID();
    student(f.jdbc, missingLines);
    original(f, missingLines, 10, DUE, false);
    var unknown =
        f.handler.evaluate(missingLines, Set.of(OCT), f.balances.captureReadReference(NOW));
    assertThat(unknown.hasPositivePostedDebt()).isEmpty();
    assertThat(unknown.incompleteReasons()).containsExactly(IncompleteReason.BALANCE_INCOMPLETE);
    assertThat(unknown.blockingCategories()).containsExactly(ReadinessBlock.FINANCE_INCOMPLETE);

    UUID contradictory = UUID.randomUUID();
    student(f.jdbc, contradictory);
    result(f, contradictory, NOV, "ISSUED"); // ISSUED without its original invoice
    var inconsistent =
        f.handler.evaluate(contradictory, Set.of(NOV), f.balances.captureReadReference(NOW));
    assertThat(inconsistent.incompleteReasons())
        .containsExactly(IncompleteReason.INCONSISTENT_RESULT);
    assertThat(inconsistent.hasPositivePostedDebt()).contains(false);
    assertThat(inconsistent.blockingCategories())
        .containsExactlyInAnyOrder(
            ReadinessBlock.FINANCE_INCOMPLETE, ReadinessBlock.UNRESOLVED_FINAL_CHARGES);

    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> f.handler.evaluate(f.student, Set.of(OCT), new BalanceReference(NOW, 999)));
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void aPastTimestampThatExcludesTheStudentsCommittedChangesNeverReadsAsDebtFree()
      throws Exception {
    var f = fixture();
    original(f, f.student, 10, DUE, true); // issued and posted at ISSUE, unpaid
    // The head includes the issue, but the timestamp predates it, so the balance read leaves the
    // original posting out while the month source still sees the ISSUED result.
    var past = f.balances.captureReadReference(ISSUE.minusSeconds(86400));

    var result = f.handler.evaluate(f.student, Set.of(OCT), past);
    assertThat(result.ready()).isFalse();
    assertThat(result.hasPositivePostedDebt()).isEmpty();
    assertThat(result.sourceComplete()).isFalse();
    assertThat(result.incompleteReasons()).containsExactly(IncompleteReason.STALE_REFERENCE);
    assertThat(result.blockingCategories()).containsExactly(ReadinessBlock.FINANCE_INCOMPLETE);

    var atIssue =
        f.handler.evaluate(f.student, Set.of(OCT), f.balances.captureReadReference(ISSUE));
    assertThat(atIssue.sourceComplete()).isTrue();
    assertThat(atIssue.hasPositivePostedDebt()).contains(true);
    assertThat(atIssue.blockingCategories())
        .containsExactly(ReadinessBlock.POSITIVE_POSTED_BALANCE);
  }

  @Test
  @Tag("AC-S2-F15-009-04")
  void evaluationWritesNothingAndDoesNotWaitForAHeldFinanceWriter() throws Exception {
    var f = fixture();
    UUID invoice = original(f, f.student, 10, DUE, true);
    var ref = f.balances.captureReadReference(NOW);
    var before = counts(f);
    var ds = f.dataSource;
    try (Connection writer = ds.getConnection()) {
      writer.setAutoCommit(false);
      try (var s = writer.createStatement()) {
        // A Finance writer mid-transaction: student guard, invoice and publication fence held.
        s.execute("SELECT 1 FROM finance_publication_fence WHERE id=1 FOR UPDATE");
        s.execute("SELECT 1 FROM finance_invoice WHERE id='" + invoice + "' FOR UPDATE");
        s.execute(
            "SELECT 1 FROM finance_month_result WHERE student_account_id='"
                + f.student
                + "' FOR UPDATE");
      }
      var read =
          CompletableFuture.supplyAsync(() ->
              f.readOnly.execute(st -> {
                f.jdbc.execute("SET LOCAL lock_timeout = '2s'");
                return f.handler.evaluate(f.student, Set.of(OCT), ref);
              }));
      var result = read.get(20, TimeUnit.SECONDS);
      assertThat(result.hasPositivePostedDebt()).contains(true);
      writer.rollback();
    }
    assertThat(counts(f)).isEqualTo(before);
  }

  private record Fixture(
      DriverManagerDataSource dataSource,
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      TransactionTemplate readOnly,
      UUID student,
      UUID room,
      UUID roomType,
      PostedBalanceQuery balances,
      PublicationWriteRepositoryAdapter publisher,
      MonthResultWriteRepositoryAdapter results,
      ReadFinancialReadinessHandler handler) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    var readOnly = new TransactionTemplate(manager);
    readOnly.setReadOnly(true);
    UUID student = UUID.randomUUID();
    student(jdbc, student);
    var housing = new HousingFixtures(jdbc);
    var type =
        housing.roomType(
            "Synthetic readiness " + student, 1, 100, "ACTIVE", LocalDate.of(2026, 1, 1));
    UUID room = housing.room(housing.building(1), "101", type, LocalDate.of(2026, 1, 1));
    var named = new NamedParameterJdbcTemplate(jdbc);
    var balances =
        new PostedBalanceQueryAdapter(
            new PostedBalanceReadRepositoryAdapter(named, Clock.fixed(NOW, ZoneOffset.UTC)));
    var publisher = new PublicationWriteRepositoryAdapter(named);
    return new Fixture(
        ds,
        jdbc,
        tx,
        readOnly,
        student,
        room,
        type.id(),
        balances,
        publisher,
        new MonthResultWriteRepositoryAdapter(named, publisher),
        new ReadFinancialReadinessHandler(
            balances, new FinancialReadinessReadRepositoryAdapter(named)));
  }

  private static void student(JdbcTemplate jdbc, UUID id) {
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        id,
        id + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic readiness','PENDING',now(),now(),now())",
        id,
        id.toString().replace("-", "").substring(0, 20));
  }

  /** A committed month result without an invoice, written as the schema stores one. */
  private static void result(Fixture f, UUID student, LocalDate month, String state) {
    f.tx.executeWithoutResult(s -> {
      UUID result = UUID.randomUUID(), revision = UUID.randomUUID();
      f.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,?,?)",
          result,
          student,
          month,
          state,
          revision);
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,?,'{}','{}',?,?)",
          revision,
          result,
          state,
          Timestamp.from(ISSUE),
          f.student);
    });
  }

  private UUID original(Fixture f, UUID student, int month, LocalDate due, boolean line) {
    return f.tx.execute(s -> {
      long next =
          f.jdbc.queryForObject(
              "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
      UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), invoice = UUID.randomUUID();
      var service = LocalDate.of(2026, month, 1);
      f.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
          result,
          student,
          service,
          revision);
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
          revision,
          result,
          Timestamp.from(ISSUE),
          f.student);
      f.jdbc.update(
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,100,?,?)",
          invoice,
          result,
          invoice.toString(),
          Timestamp.from(ISSUE),
          due,
          revision,
          next);
      if (line)
        f.jdbc.update(
            "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',1,?,1,'{}',100,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
            UUID.randomUUID(),
            invoice,
            f.room,
            f.roomType,
            service,
            service.lengthOfMonth());
      lock(f, invoice);
      f.publisher.publish(
          List.of(posting(f, invoice, Kind.ORIGINAL, 100, invoice)), List.of(), ISSUE);
      return invoice;
    });
  }

  private static void lock(Fixture f, UUID invoice) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.student);
    f.jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
  }

  private Posting posting(Fixture f, UUID invoice, Kind kind, long amount, UUID source) {
    return new Posting(
        UUID.randomUUID(), invoice, kind, BigInteger.valueOf(amount), source, f.student);
  }

  private Published post(Fixture f, UUID invoice, Kind kind, long amount, Instant when) {
    return f.tx.execute(s -> {
      lock(f, invoice);
      var published =
          f.publisher.publish(
              List.of(posting(f, invoice, kind, amount, UUID.randomUUID())), List.of(), when);
      PaymentActionTestRows.mirrorLedger(f.jdbc, invoice);
      return published;
    });
  }

  /** Reopens the issued result through the real writer, which publishes a readiness change. */
  private void reopen(Fixture f, UUID invoice) {
    f.tx.executeWithoutResult(s -> {
      UUID evidence = UUID.randomUUID(), correction = UUID.randomUUID();
      new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic correction evidence".getBytes(StandardCharsets.UTF_8),
                  f.student,
                  LATE));
      f.jdbc.update(
          "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic correction',?,?)",
          correction,
          UUID.randomUUID(),
          evidence,
          f.student,
          Timestamp.from(LATE));
      UUID result =
          f.jdbc.queryForObject(
              "SELECT month_result_id FROM finance_invoice WHERE id=?", UUID.class, invoice);
      f.results.reopen(result, 1, correction, "{}", "{}", f.student, LATE.plusSeconds(5));
    });
  }

  private static List<Long> counts(Fixture f) {
    var out = new ArrayList<Long>();
    for (var table :
        List.of(
            "finance_ledger_event",
            "finance_outcome",
            "finance_month_result_revision",
            "finance_invoice",
            "finance_financial_reference",
            "finance_student_guard"))
      out.add(f.jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class));
    out.add(
        f.jdbc.queryForObject(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class));
    return out;
  }
}
