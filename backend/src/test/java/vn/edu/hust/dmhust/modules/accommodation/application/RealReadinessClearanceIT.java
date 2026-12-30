package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceJobs;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ManageClearanceHandler;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Outcome;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Stream;
import vn.edu.hust.dmhust.modules.finance.support.VerifiedReceiptFixtures;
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
    UUID leg = UUID.randomUUID();
    publisher.publish(
        List.of(new Posting(leg, invoice, kind, BigInteger.valueOf(amount), source, student)),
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
    if (kind == Kind.RECEIPT) {
      VerifiedReceiptFixtures.retain(jdbc, leg); // a balance counts only a verified receipt
    }
  }

  private void inTransaction(Runnable work) {
    new TransactionTemplate(transactions).executeWithoutResult(s -> work.run());
  }
}
