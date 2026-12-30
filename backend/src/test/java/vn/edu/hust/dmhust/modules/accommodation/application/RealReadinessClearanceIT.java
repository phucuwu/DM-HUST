package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.api.response.ClearanceReviewItemResponse;
import vn.edu.hust.dmhust.modules.accommodation.api.response.StayClearanceResponse;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceJobs;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceResult;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ManageClearanceHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ReadClearanceHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceBlock;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceEvaluation;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadiness;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialReadinessQuery;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPosting;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.Action;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.TrustedActor;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Outcome;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Stream;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * S2-F14 T139: a clearance on Finance's own readiness query, change feed and ledger, with no double
 * of them. The finance rows are synthetic, but posted and published by Finance's writer.
 *
 * <p>The stay: a bed held from 1 February 2027, the arrival on 1 March, a move on 3 March and the
 * departure on 5 March. February has only the held place.
 */
class RealReadinessClearanceIT extends ResidencyIT {

  private static final LocalDate DEC_2026 = LocalDate.of(2026, 12, 1);
  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);
  private static final Instant LEFT = hanoi(LocalDate.of(2027, 3, 5), 9);

  // The same times as Finance's FinancialReadinessQueryIT, which may share this ledger: a posting
  // never gets an earlier time than the one before it, and one after TODAY would not be seen.
  private static final Instant POSTED = hanoi(LocalDate.of(2027, 4, 6), 9);
  private static final Instant TODAY = hanoi(LocalDate.of(2027, 4, 10), 9);

  @Autowired private ManageClearanceHandler clearances;
  @Autowired private SingleRunJobs singleRun;
  @Autowired private PublicationWriteRepository publisher;
  @Autowired private FinancialReadinessQuery readiness;
  @Autowired private PostedBalanceQuery balances;
  @Autowired private ReceiptPosting receipts;
  @Autowired private FinanceBillingGuard guard;
  @Autowired private ClearanceReadRepository clearanceReads;
  @Autowired private ReadClearanceHandler staffReads;

  private ClearanceJobs jobs;
  private UUID student;
  private UUID stay;

  @BeforeEach
  void movedAndLeft() {
    jobs = new ClearanceJobs(clearances, singleRun);
    jdbc.update("DELETE FROM finance_feed_checkpoint");
    jdbc.update(
        "INSERT INTO finance_feed_checkpoint (feed_name, position, updated_at)"
            + " SELECT ?, last_readiness_position, now() FROM finance_publication_fence"
            + " WHERE last_readiness_position > 0",
        ManageClearanceHandler.FEED);

    UUID first = allocated(room);
    clock.set(hanoi(MAR_1, 9));
    checkIn(first, null);
    clock.set(hanoi(LocalDate.of(2027, 3, 3), 9));
    UUID second = transfer(first, room(2), null).created().assignment().id();
    clock.set(TODAY);
    checkOut(second, LEFT);
    student = studentOf(first);
    stay = (UUID) row(first).get("stay_id");
  }

  @Test
  @Tag("AC-S2-F14-006-02")
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F14-006-04")
  @Tag("AC-S2-F14-006-07")
  void aPaidStayIsClearedAndALaterChargeRaisesOneItem() {
    clearances.evaluate(student);
    assertThat(clearance())
        .as("February and March have no result")
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"UNRESOLVED_FINAL_CHARGES\"]");

    noCharge(FEB_1);
    UUID march = invoice(MAR_1);
    jobs.pollFinance();
    assertThat(clearance())
        .as("the invoice is unpaid")
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"POSITIVE_POSTED_BALANCE\"]");

    post(march, Kind.RECEIPT, -100);
    jobs.pollFinance();
    Map<String, Object> cleared = clearance();
    assertThat(cleared)
        .containsEntry("status", "FINAL")
        .containsEntry("blocks", "[]")
        .containsEntry("finalized_at", Timestamp.from(TODAY));
    assertThat(items()).isEmpty();

    UUID december = invoice(DEC_2026);
    jobs.pollFinance();
    assertThat(items())
        .singleElement()
        .satisfies(item ->
            assertThat(item)
                .containsEntry("blocks", "[\"POSITIVE_POSTED_BALANCE\"]")
                .containsEntry("resolved_at", null));

    post(december, Kind.RECEIPT, -40);
    jobs.pollFinance();
    assertThat(items()).as("one open item at a time").hasSize(1);
    assertThat(clearance()).as("nothing reopens").isEqualTo(cleared);
  }

  @Test
  @Tag("AC-S2-F14-006-02")
  @Tag("AC-S2-F14-006-03")
  void aMonthWithOnlyAHeldPlaceNeedsItsNoChargeResult() {
    post(invoice(MAR_1), Kind.RECEIPT, -100);
    jobs.pollFinance();
    assertThat(clearance())
        .as("February, held in the first room, has no result")
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"UNRESOLVED_FINAL_CHARGES\"]");

    noCharge(FEB_1);
    clearances.evaluate(student);

    assertThat(clearance()).containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F15-009-01")
  void debtNotYetDueBlocksAndACreditOnAnotherInvoiceDoesNotClearIt() {
    noCharge(FEB_1);
    UUID march = invoice(MAR_1);
    UUID december = invoice(DEC_2026);
    post(december, Kind.RECEIPT, -150);

    clearances.evaluate(student);

    assertThat(clearance())
        .as("March is due on 10 May, after today; December's surplus pays none of it")
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"POSITIVE_POSTED_BALANCE\"]");
    assertThat(ask(reference()).hasPositivePostedDebt()).contains(true);

    receipt(march, 100);
    clearances.evaluate(student);
    assertThat(clearance()).containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F15-009-02")
  void anInconsistentFinanceSourceKeepsTheClearancePending() {
    noCharge(FEB_1);
    inTransaction(() -> result(MAR_1, "ISSUED", UUID.randomUUID(), UUID.randomUUID()));

    clearances.evaluate(student);

    assertThat(clearance())
        .as("an ISSUED month without its invoice proves nothing")
        .containsEntry("status", "PENDING");
    assertThat((String) clearance().get("blocks")).contains("FINANCE_INCOMPLETE");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F15-009-03")
  void aReferenceTakenBeforeAReceiptNeverReadsAsClear() {
    noCharge(FEB_1);
    UUID march = invoice(MAR_1);
    BalanceReference before = reference();
    receipt(march, 100);

    FinancialReadiness stale = ask(before);

    assertThat(stale.blockingCategories()).contains(ReadinessBlock.FINANCE_INCOMPLETE);
    assertThat(stale.hasPositivePostedDebt()).as("unknown, never zero").isEmpty();
    assertThat(stale.readyFor(revision())).isFalse();

    clearances.evaluate(student);
    assertThat(clearance())
        .as("the evaluation captures its own reference, under the guard")
        .containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F14-006-04")
  @Tag("AC-S2-F15-009-03")
  void aReceiptPostedWhileTheEvaluationWaitsIsSeenByIt() throws Exception {
    noCharge(FEB_1);
    UUID march = invoice(MAR_1);
    clearances.evaluate(student);
    assertThat(clearance()).containsEntry("blocks", "[\"POSITIVE_POSTED_BALANCE\"]");

    Object answer =
        whileHolding(
            () -> {
              lockAccount();
              receipts.apply(confirm(march, 100), (receipt, revision) -> {});
              PaymentActionTestRows.mirrorLedger(jdbc, march);
            },
            () -> {
              clearances.evaluate(student);
              return "evaluated";
            },
            () -> assertThat(clearance()).containsEntry("status", "PENDING"));

    assertThat(answer).isEqualTo("evaluated");
    assertThat(clearance())
        .as("the reference is captured after the receipt's guard is released")
        .containsEntry("status", "FINAL")
        .containsEntry("blocks", "[]");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  @Tag("AC-S2-F15-009-03")
  void aChargeIssuedWhileTheEvaluationWaitsKeepsItPending() throws Exception {
    noCharge(FEB_1);
    post(invoice(MAR_1), Kind.RECEIPT, -100);

    Object answer =
        whileHolding(
            () -> {
              lockAccount();
              guard.lock(Set.of(student));
              invoice(DEC_2026);
            },
            () -> {
              clearances.evaluate(student);
              return "evaluated";
            },
            () -> assertThat(clearance().get("evaluated_at")).isNull());

    assertThat(answer).isEqualTo("evaluated");
    assertThat(clearance())
        .as("without the December charge the stay would be clear")
        .containsEntry("status", "PENDING")
        .containsEntry("blocks", "[\"POSITIVE_POSTED_BALANCE\"]");
  }

  @Test
  @Tag("AC-S2-F14-006-03")
  void theEvaluationTakesTheStudentRowBeforeItsKeyAndTheGuard() throws Exception {
    noCharge(FEB_1);
    post(invoice(MAR_1), Kind.RECEIPT, -100);

    Object answer =
        whileHolding(
            // A's profile writer holds the student row (FC-2, record 31).
            () ->
                jdbc.queryForList(
                    "SELECT account_id FROM student WHERE account_id = ? FOR UPDATE", student),
            () -> {
              clearances.evaluate(student);
              return "evaluated";
            },
            () -> {
              assertThat(advisoryLocksOfWaiters()).as("not yet at the per-student key").isZero();
              new TransactionTemplate(transactions)
                  .executeWithoutResult(s ->
                      jdbc.queryForList(
                          "SELECT student_account_id FROM finance_student_guard"
                              + " WHERE student_account_id = ? FOR UPDATE NOWAIT",
                          student));
            });

    assertThat(answer).isEqualTo("evaluated");
    assertThat(clearance()).containsEntry("status", "FINAL");
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  @Tag("AC-S2-F14-006-07")
  @Tag("AC-S2-F15-009-03")
  void aReplayedFeedRaisesNoSecondItem() {
    noCharge(FEB_1);
    post(invoice(MAR_1), Kind.RECEIPT, -100);
    jobs.pollFinance();
    Map<String, Object> cleared = clearance();
    assertThat(cleared).containsEntry("status", "FINAL");
    long afterFinal = position();

    invoice(DEC_2026);
    jobs.pollFinance();
    assertThat(items()).hasSize(1);
    long head = position();

    jdbc.update(
        "UPDATE finance_feed_checkpoint SET position = ? WHERE feed_name = ?",
        afterFinal,
        ManageClearanceHandler.FEED);
    jobs.pollFinance();

    assertThat(items()).as("the same events read again").hasSize(1);
    assertThat(position()).isEqualTo(head);
    assertThat(clearance()).isEqualTo(cleared);
  }

  @Test
  @Tag("AC-S2-F14-006-05")
  @Tag("AC-S2-F15-009-04")
  void staffSeeOnlyTheCategoriesAndTheReferenceTime() {
    noCharge(FEB_1);
    UUID march = invoice(MAR_1);
    clearances.evaluate(student);
    UUID clearanceId = (UUID) clearance().get("id");

    ClearanceResult shown = asStaff(staff, () -> staffReads.read(clearanceId));

    ClearanceEvaluation evaluation = shown.row().clearance().evaluation();
    assertThat(evaluation.blocks()).containsExactly(ClearanceBlock.POSITIVE_POSTED_BALANCE);
    assertThat(evaluation.referenceAt()).isEqualTo(TODAY);
    assertThat(shown.toString()).doesNotContain(march.toString());
    List<String> money = List.of("amount", "invoice", "balance", "debt", "payment", "receipt");
    for (Class<?> type :
        List.of(
            StayClearanceResponse.class,
            ClearanceReviewItemResponse.class,
            ClearanceEvaluation.class)) {
      assertThat(Arrays.stream(type.getRecordComponents()).map(c -> c.getName().toLowerCase()))
          .as("%s", type.getSimpleName())
          .noneMatch(name -> money.stream().anyMatch(name::contains));
    }
    assertThat(
            jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns"
                    + " WHERE table_name IN ('clearance', 'clearance_review_item')",
                String.class))
        .noneMatch(name -> money.stream().anyMatch(name::contains));
  }

  private Map<String, Object> clearance() {
    return jdbc.queryForMap(
        "SELECT *, blocking_categories::text AS blocks FROM clearance WHERE stay_id = ?", stay);
  }

  private List<Map<String, Object>> items() {
    return jdbc.queryForList(
        "SELECT i.*, i.blocking_categories::text AS blocks FROM clearance_review_item i"
            + " JOIN clearance c ON c.id = i.clearance_id WHERE c.stay_id = ?",
        stay);
  }

  @Test
  @Tag("AC-S2-F14-006-04")
  void aReferenceBeyondTheHeadIsRefusedInsideARepository() {
    noCharge(FEB_1);
    BalanceReference head = reference();
    var beyond =
        new BalanceReference(head.asOf(), head.ledgerRevision() + 1, head.contractVersion());

    assertThatThrownBy(() -> ask(beyond))
        .as("the shape ManageClearanceHandler unwraps")
        .isInstanceOf(InvalidDataAccessApiUsageException.class)
        .hasCauseInstanceOf(IllegalArgumentException.class);
  }

  /** Finance's answer for the stay at {@code reference}, outside any clearance. */
  private FinancialReadiness ask(BalanceReference reference) {
    return inReadWrite(() ->
        readiness.evaluate(
            student, stay, revision(), clearanceReads.startOf(stay), LEFT, reference));
  }

  private BalanceReference reference() {
    return inReadWrite(() -> balances.captureReadReference(clock.instant()));
  }

  private String revision() {
    return jdbc.queryForObject(
        "SELECT revision::text FROM residency_stay WHERE id = ?", String.class, stay);
  }

  private long position() {
    return jdbc.queryForObject(
        "SELECT COALESCE(max(position), 0) FROM finance_feed_checkpoint", Long.class);
  }

  /** The student's account row, as a Finance writer takes it before Finance's own tiers. */
  private void lockAccount() {
    jdbc.queryForList("SELECT id FROM user_account WHERE id = ? FOR KEY SHARE", student);
  }

  /** The advisory locks granted to the sessions now waiting for a lock. */
  private int advisoryLocksOfWaiters() {
    return jdbc.queryForObject(
        "SELECT count(*) FROM pg_locks l JOIN pg_stat_activity a ON a.pid = l.pid"
            + " WHERE a.datname = current_database() AND a.wait_event_type = 'Lock'"
            + " AND l.locktype = 'advisory' AND l.granted",
        Integer.class);
  }

  /** A receipt of {@code amount} on the invoice, through Finance's own posting (#270). */
  private void receipt(UUID invoice, long amount) {
    inTransaction(() -> {
      lockAccount();
      receipts.apply(confirm(invoice, amount), (receipt, revision) -> {});
      PaymentActionTestRows.mirrorLedger(jdbc, invoice);
    });
  }

  private ReceiptPostingCommand confirm(UUID invoice, long amount) {
    return new ReceiptPostingCommand(
        UUID.randomUUID(),
        UUID.randomUUID(),
        Action.CONFIRM,
        Optional.empty(),
        Optional.of(invoice),
        BigInteger.valueOf(amount),
        "1",
        Optional.empty(),
        new TrustedActor(staff, clock.instant()));
  }

  /** A month completed without a charge. */
  private void noCharge(LocalDate month) {
    inTransaction(() -> result(month, "NO_CHARGE", UUID.randomUUID(), UUID.randomUUID()));
  }

  /** An issued, unpaid invoice of 100 for the month. */
  private UUID invoice(LocalDate month) {
    UUID invoice = UUID.randomUUID();
    inTransaction(() -> {
      UUID result = UUID.randomUUID();
      UUID revision = UUID.randomUUID();
      result(month, "ISSUED", result, revision);
      jdbc.update(
          "INSERT INTO finance_invoice (id, month_result_id, reference, issued_at, due_date,"
              + " original_total, basis_revision, issued_ledger_revision)"
              + " SELECT ?, ?, ?, ?, ?, 100, ?, ledger_revision + 1"
              + " FROM finance_publication_fence",
          invoice,
          result,
          invoice.toString(),
          Timestamp.from(POSTED),
          LocalDate.of(2027, 5, 10),
          revision);
      jdbc.update(
          "INSERT INTO finance_invoice_line (id, invoice_id, room_id, room_type_id, service_month,"
              + " kind, nights, month_days, quantity, exact_basis, rounded_amount,"
              + " rounding_rule_version, assignment_revision, rent_revision, basis_refs_json)"
              + " SELECT ?, ?, room_id, room_type_id, ?, 'RENT', 1, ?, 1, '{}', 100, 'v1',"
              + " 'synthetic', 'synthetic', '{}' FROM room_type_association WHERE room_id = ?",
          UUID.randomUUID(),
          invoice,
          month,
          month.lengthOfMonth(),
          room);
      publish(invoice, Kind.ORIGINAL, 100, invoice);
    });
    return invoice;
  }

  private void post(UUID invoice, Kind kind, long amount) {
    inTransaction(() -> publish(invoice, kind, amount, UUID.randomUUID()));
  }

  private void result(LocalDate month, String state, UUID result, UUID revision) {
    jdbc.update(
        "INSERT INTO finance_month_result (id, student_account_id, billing_month, revision, state,"
            + " current_revision_id) VALUES (?, ?, ?, 1, ?, ?)",
        result,
        student,
        month,
        state,
        revision);
    jdbc.update(
        "INSERT INTO finance_month_result_revision (id, result_id, revision, state, basis_json,"
            + " source_coverage_json, recorded_at, actor_id)"
            + " VALUES (?, ?, 1, ?, '{}', '{}', ?, ?)",
        revision,
        result,
        state,
        Timestamp.from(POSTED),
        student);
  }

  /** Posts the amount and announces the change on the readiness feed, as Finance's commands do. */
  private void publish(UUID invoice, Kind kind, long amount, UUID source) {
    jdbc.queryForList("SELECT id FROM user_account WHERE id = ? FOR KEY SHARE", student);
    jdbc.queryForList("SELECT id FROM finance_invoice WHERE id = ? FOR UPDATE", invoice);
    publisher.publish(
        List.of(
            new Posting(
                UUID.randomUUID(), invoice, kind, BigInteger.valueOf(amount), source, student)),
        List.of(
            new Outcome(
                UUID.randomUUID(),
                source,
                "1",
                student,
                null,
                "ACCOMMODATION",
                "FINANCIAL_READINESS_CHANGED",
                Stream.READINESS,
                null,
                "INVOICE",
                invoice.toString())),
        POSTED);
    // P-6: a RECEIPT row needs its payment action, or the invoice reads as INCONSISTENT.
    if (kind == Kind.RECEIPT) PaymentActionTestRows.mirrorLedger(jdbc, invoice);
  }

  private void inTransaction(Runnable work) {
    new TransactionTemplate(transactions).executeWithoutResult(s -> work.run());
  }

  private <T> T inReadWrite(Supplier<T> work) {
    return new TransactionTemplate(transactions).execute(s -> work.get());
  }
}
