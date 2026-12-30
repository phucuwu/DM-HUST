package vn.edu.hust.dmhust.modules.finance.application.clearance;

import static org.assertj.core.api.Assertions.*;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadiness;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadinessQuery;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;

/**
 * C-10 as D calls it: the real query bean over D's real C-09 adapter, a stay made by D's own
 * allocation, check-in and checkout, and Finance rows on the same PostgreSQL. Receipts are
 * synthetic posted ledger facts, not an F16 adapter.
 *
 * <p>The stay: a bed held from 1 February 2027, the arrival on 1 March, the departure on 5 April.
 * February has only the held segment, so the stay touches February, March and April.
 */
class FinancialReadinessQueryIT extends ResidencyIT {
  private static final LocalDate DEC_2026 = LocalDate.of(2026, 12, 1);
  private static final LocalDate FEB = LocalDate.of(2027, 2, 1);
  private static final LocalDate MAR = LocalDate.of(2027, 3, 1);
  private static final LocalDate APR = LocalDate.of(2027, 4, 1);
  private static final Instant ARRIVES = hanoi(MAR, 9);
  private static final Instant LEAVES = hanoi(LocalDate.of(2027, 4, 5), 9);
  private static final Instant EVALUATED = hanoi(LocalDate.of(2027, 4, 10), 9);
  private static final Instant ISSUE = hanoi(LocalDate.of(2027, 4, 6), 9);
  private static final Instant PAID = hanoi(LocalDate.of(2027, 4, 7), 9);
  private static final LocalDate DUE = LocalDate.of(2027, 4, 8);
  private static final LocalDate NOT_YET_DUE = LocalDate.of(2027, 5, 10);

  @Autowired private FinancialReadinessQuery readiness;
  @Autowired private PostedBalanceQuery balances;
  @Autowired private PublicationWriteRepository publisher;
  @Autowired private MonthResultWriteRepository results;
  @Autowired private DataSource dataSource;

  private TransactionTemplate tx;
  private UUID student;
  private UUID stay;
  private String revision;
  private Instant from;
  private Instant to;

  @BeforeEach
  void livedStay() {
    tx = new TransactionTemplate(transactions);
    UUID assignment = allocated(room);
    clock.set(ARRIVES);
    checkIn(assignment, null);
    clock.set(EVALUATED);
    checkOut(assignment, LEAVES);
    student = studentOf(assignment);
    stay = (UUID) row(assignment).get("stay_id");
    revision =
        jdbc.queryForObject(
            "SELECT revision::text FROM residency_stay WHERE id=?", String.class, stay);
    // The window D passes: from the start of the held place to the final departure.
    from = time(assignment, "effective_start_at");
    to =
        jdbc.queryForObject(
                "SELECT closed_at FROM residency_stay WHERE id=?", Timestamp.class, stay)
            .toInstant();
    assertThat(from).isEqualTo(hanoi(FEB, 0));
    assertThat(to).isEqualTo(LEAVES);
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void theHeldOnlyMonthNeedsAFinalResultAndNoChargeSatisfiesIt() {
    UUID march = paid(MAR);
    paid(APR);

    var withoutFebruary = evaluate(reference());
    assertThat(withoutFebruary.blockingCategories())
        .containsExactly(ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
    assertThat(withoutFebruary.sourceComplete()).isTrue();
    assertThat(withoutFebruary.hasPositivePostedDebt()).contains(false);
    assertThat(withoutFebruary.coveredStayRevision()).contains(revision);
    assertThat(withoutFebruary.readyFor(revision)).isFalse();

    noCharge(FEB);
    var ready = evaluate(reference());
    assertThat(ready.blockingCategories()).isEmpty();
    assertThat(ready.readyFor(revision)).isTrue();
    assertThat(ready.studentId()).isEqualTo(student);
    assertThat(ready.stayId()).isEqualTo(stay);

    // The projection to D carries no amount, invoice id or month (R-6).
    assertThat(FinancialReadiness.class.getRecordComponents())
        .extracting(RecordComponent::getType)
        .doesNotContain(BigInteger.class, BigDecimal.class, LocalDate.class);
    assertThat(ready.toString()).doesNotContain(march.toString()).doesNotContain("2027-03-01");
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void aRevisionMismatchOrAWindowNotYetCoveredIsNeverReady() {
    noCharge(FEB);
    paid(MAR);
    paid(APR);
    var ref = reference();
    assertThat(evaluate(ref).readyFor(revision)).isTrue();

    var mismatch = readiness.evaluate(student, stay, revision + "0", from, to, ref);
    assertThat(mismatch.coveredStayRevision()).isEmpty();
    assertThat(mismatch.hasPositivePostedDebt()).isEmpty();
    assertThat(mismatch.blockingCategories())
        .containsExactlyInAnyOrder(
            ReadinessBlock.FINANCE_INCOMPLETE, ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
    assertThat(mismatch.readyFor(revision + "0")).isFalse();

    // C-09 covers only up to now; a window ending later proves nothing about the rest.
    var future =
        readiness.evaluate(student, stay, revision, from, EVALUATED.plusSeconds(3600), ref);
    assertThat(future.coveredStayRevision()).isEmpty();
    assertThat(future.blockingCategories()).contains(ReadinessBlock.FINANCE_INCOMPLETE);

    var another = readiness.evaluate(student, UUID.randomUUID(), revision, from, to, ref);
    assertThat(another.readyFor(revision)).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void aStayWithNoSegmentInItsWindowIsRefused() {
    var ref = reference();
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            readiness.evaluate(
                student,
                stay,
                revision,
                hanoi(DEC_2026, 0),
                hanoi(LocalDate.of(2027, 1, 1), 0),
                ref));
  }

  @Test
  @Tag("AC-S2-F15-009-01")
  void debtOnAnyInvoiceOfTheStudentBlocksEvenNotYetDueAndOutsideTheStay() {
    noCharge(FEB);
    paid(MAR);
    paid(APR);
    assertThat(evaluate(reference()).readyFor(revision)).isTrue();

    // An unpaid invoice of December 2026, before this stay, due only in May.
    invoice(DEC_2026, NOT_YET_DUE);
    var owing = evaluate(reference());
    assertThat(owing.hasPositivePostedDebt()).contains(true);
    assertThat(owing.finalChargesComplete()).isTrue();
    assertThat(owing.blockingCategories()).containsExactly(ReadinessBlock.POSITIVE_POSTED_BALANCE);
    assertThat(owing.readyFor(revision)).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-009-02")
  void aReopenedPreviewMonthIsUnresolved() {
    noCharge(FEB);
    UUID march = paid(MAR);
    paid(APR);
    assertThat(evaluate(reference()).readyFor(revision)).isTrue();

    reopen(march);
    var reopened = evaluate(reference());
    assertThat(reopened.sourceComplete()).isTrue();
    assertThat(reopened.blockingCategories())
        .containsExactly(ReadinessBlock.UNRESOLVED_FINAL_CHARGES);
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void aFinanceChangeAfterTheReferenceIsIncomplete() {
    noCharge(FEB);
    UUID march = paid(MAR);
    paid(APR);
    var ref = reference();
    assertThat(evaluate(ref).readyFor(revision)).isTrue();

    post(march, Kind.REVERSAL, 100, PAID.plusSeconds(60));
    var stale = evaluate(ref);
    assertThat(stale.hasPositivePostedDebt()).isEmpty();
    assertThat(stale.sourceComplete()).isFalse();
    assertThat(stale.blockingCategories()).containsExactly(ReadinessBlock.FINANCE_INCOMPLETE);
    assertThat(stale.coveredStayRevision()).contains(revision);
    assertThat(stale.readyFor(revision)).isFalse();

    assertThat(evaluate(reference()).blockingCategories())
        .containsExactly(ReadinessBlock.POSITIVE_POSTED_BALANCE);
  }

  @Test
  @Tag("AC-S2-F15-009-04")
  void evaluationWritesNothingAndDoesNotWaitForHeldFinanceOrResidencyWriters() throws Exception {
    noCharge(FEB);
    UUID march = paid(MAR);
    paid(APR);
    var ref = reference();
    var before = counts();
    try (Connection writer = dataSource.getConnection()) {
      writer.setAutoCommit(false);
      try (var s = writer.createStatement()) {
        s.execute("SELECT 1 FROM finance_publication_fence WHERE id=1 FOR UPDATE");
        s.execute("SELECT 1 FROM finance_invoice WHERE id='" + march + "' FOR UPDATE");
        s.execute(
            "SELECT 1 FROM finance_month_result WHERE student_account_id='"
                + student
                + "' FOR UPDATE");
        s.execute("SELECT 1 FROM residency_stay WHERE id='" + stay + "' FOR UPDATE");
        s.execute("SELECT 1 FROM room_assignment WHERE stay_id='" + stay + "' FOR UPDATE");
      }
      var readOnly = new TransactionTemplate(transactions);
      readOnly.setReadOnly(true);
      var read =
          CompletableFuture.supplyAsync(() ->
              readOnly.execute(st -> {
                jdbc.execute("SET LOCAL lock_timeout = '2s'");
                return evaluate(ref);
              }));
      var answer = read.get(20, TimeUnit.SECONDS);
      assertThat(answer.readyFor(revision)).isTrue();
      writer.rollback();
    }
    assertThat(counts()).isEqualTo(before);
  }

  private FinancialReadiness evaluate(BalanceReference reference) {
    return readiness.evaluate(student, stay, revision, from, to, reference);
  }

  private BalanceReference reference() {
    return balances.captureReadReference(clock.instant());
  }

  /** An issued invoice of 100 for the month, paid in full. */
  private UUID paid(LocalDate month) {
    UUID invoice = invoice(month, DUE);
    post(invoice, Kind.RECEIPT, -100, PAID);
    return invoice;
  }

  /** A committed NO_CHARGE result, written as the schema stores one. */
  private void noCharge(LocalDate month) {
    tx.executeWithoutResult(s -> {
      UUID result = UUID.randomUUID(), rev = UUID.randomUUID();
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'NO_CHARGE',?)",
          result,
          student,
          month,
          rev);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'NO_CHARGE','{}','{}',?,?)",
          rev,
          result,
          Timestamp.from(ISSUE),
          student);
    });
  }

  /** An ISSUED result with its original invoice of 100 and one rent line, posted at ISSUE. */
  private UUID invoice(LocalDate month, LocalDate due) {
    UUID roomType =
        jdbc.queryForObject(
            "SELECT room_type_id FROM room_type_association WHERE room_id=? ORDER BY effective_from DESC LIMIT 1",
            UUID.class,
            room);
    return tx.execute(s -> {
      long next =
          jdbc.queryForObject(
              "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
      UUID result = UUID.randomUUID(), rev = UUID.randomUUID(), invoice = UUID.randomUUID();
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
          result,
          student,
          month,
          rev);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
          rev,
          result,
          Timestamp.from(ISSUE),
          student);
      jdbc.update(
          "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,100,?,?)",
          invoice,
          result,
          invoice.toString(),
          Timestamp.from(ISSUE),
          due,
          rev,
          next);
      jdbc.update(
          "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',1,?,1,'{}',100,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
          UUID.randomUUID(),
          invoice,
          room,
          roomType,
          month,
          month.lengthOfMonth());
      lock(invoice);
      publisher.publish(
          List.of(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  Kind.ORIGINAL,
                  BigInteger.valueOf(100),
                  invoice,
                  student)),
          List.of(),
          ISSUE);
      return invoice;
    });
  }

  private void post(UUID invoice, Kind kind, long amount, Instant when) {
    tx.executeWithoutResult(s -> {
      lock(invoice);
      publisher.publish(
          List.of(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  kind,
                  BigInteger.valueOf(amount),
                  UUID.randomUUID(),
                  student)),
          List.of(),
          when);
      PaymentActionTestRows.mirrorLedger(jdbc, invoice);
    });
  }

  private void lock(UUID invoice) {
    jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", student);
    jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
  }

  /** Reopens the issued result through the real writer, as an accepted correction does (R-7). */
  private void reopen(UUID invoice) {
    tx.executeWithoutResult(s -> {
      UUID evidence = UUID.randomUUID(), correction = UUID.randomUUID();
      new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(jdbc))
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic correction evidence".getBytes(StandardCharsets.UTF_8),
                  student,
                  PAID));
      jdbc.update(
          "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic correction',?,?)",
          correction,
          UUID.randomUUID(),
          evidence,
          student,
          Timestamp.from(PAID));
      UUID result =
          jdbc.queryForObject(
              "SELECT month_result_id FROM finance_invoice WHERE id=?", UUID.class, invoice);
      results.reopen(result, 1, correction, "{}", "{}", student, PAID.plusSeconds(5));
    });
  }

  private List<Long> counts() {
    var out = new ArrayList<Long>();
    for (var table :
        List.of(
            "finance_ledger_event",
            "finance_outcome",
            "finance_month_result_revision",
            "finance_invoice",
            "finance_financial_reference",
            "finance_student_guard",
            "residency_event",
            "room_assignment",
            "clearance")) out.add(count(table));
    out.add(
        jdbc.queryForObject(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class));
    out.add(
        jdbc.queryForObject("SELECT revision FROM residency_stay WHERE id=?", Long.class, stay));
    return out;
  }
}
