package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.*;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

@Repository
public class BillingIssueWriteRepositoryAdapter implements BillingIssueWriteRepository {
  private record Forecast(long revision, Instant postedAt) {}

  private static final ZoneId VIETNAM = BusinessCalendar.defaultZone();
  private final NamedParameterJdbcOperations jdbc;
  private final PublicationWriteRepository publication;

  public BillingIssueWriteRepositoryAdapter(
      NamedParameterJdbcOperations jdbc, PublicationWriteRepository publication) {
    this.jdbc = jdbc;
    this.publication = publication;
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-03 AC-S2-F15-006-04 AC-S2-F15-006-06
  // TRACE: US-S2-F15-006 AC-S2-F15-006-06 BR-S2-NOT-01
  // TRACE: US-S2-F15-009 AC-S2-F15-009-03
  @Override
  public PublicationWriteRepository.Published issue(
      List<BillingIssueRecord> positives, List<ZeroResult> zeros, UUID actor, Instant requestedAt) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Issuance requires the authorized caller write transaction");
    Objects.requireNonNull(actor);
    var charged = List.copyOf(positives);
    var free = List.copyOf(zeros);
    if (charged.size() + free.size() < 1 || charged.size() + free.size() > 250)
      throw new IllegalArgumentException("Invalid selected batch size");
    var results = new HashSet<UUID>();
    var students = new HashSet<UUID>();
    var invoices = new HashSet<UUID>();
    LocalDate month = null;
    LocalDate due = null;
    for (var item : charged) {
      if (!results.add(item.resultId())
          || !students.add(item.studentAccountId())
          || !invoices.add(item.invoiceId()))
        throw new IllegalArgumentException("Repeated selected invoice/result/student");
      month = sameMonth(month, item.billingMonth());
      if (due != null && !due.equals(item.dueDate()))
        throw new IllegalArgumentException("Different due dates in selected issue batch");
      due = item.dueDate();
    }
    for (var item : free) {
      if (!results.add(item.resultId()) || !students.add(item.studentAccountId()))
        throw new IllegalArgumentException("Repeated selected result/student");
      month = sameMonth(month, item.billingMonth());
    }
    var requested = Objects.requireNonNull(requestedAt).truncatedTo(ChronoUnit.MICROS);
    var current =
        jdbc.queryForObject(
            "SELECT ledger_revision,last_posted_at FROM finance_publication_fence WHERE id=1",
            new MapSqlParameterSource(),
            (rs, n) ->
                new Forecast(
                    rs.getLong("ledger_revision"),
                    rs.getTimestamp("last_posted_at") == null
                        ? null
                        : rs.getTimestamp("last_posted_at").toInstant()));
    if (current == null) throw new IllegalStateException("Missing publication fence");
    long predictedRevision = Math.incrementExact(current.revision());
    Instant predictedAt =
        current.postedAt() == null || !requested.isBefore(current.postedAt())
            ? requested
            : current.postedAt();
    if (due != null && due.isBefore(predictedAt.atZone(VIETNAM).toLocalDate()))
      throw new IllegalArgumentException("Due date precedes actual issuance date");
    var postings = new ArrayList<PublicationWriteRepository.Posting>();
    var outcomes = new ArrayList<PublicationWriteRepository.Outcome>();
    advance(
        charged.stream()
            .map(i ->
                step(
                    i.resultId(),
                    i.basisRevisionId(),
                    i.studentAccountId(),
                    i.billingMonth(),
                    "ISSUED",
                    actor,
                    predictedAt))
            .toList());
    insertInvoices(charged, predictedRevision, predictedAt);
    insertLines(charged);
    for (var item : charged) {
      postings.add(
          new PublicationWriteRepository.Posting(
              UUID.randomUUID(),
              item.invoiceId(),
              PublicationWriteRepository.Kind.ORIGINAL,
              item.originalTotal(),
              item.invoiceId(),
              actor));
      outcomes.add(
          new PublicationWriteRepository.Outcome(
              UUID.randomUUID(),
              item.invoiceId(),
              Long.toString(predictedRevision),
              item.studentAccountId(),
              item.studentAccountId(),
              "STUDENT",
              "INVOICE_ISSUED",
              PublicationWriteRepository.Stream.NOTICE,
              null,
              "INVOICE",
              item.invoiceId().toString()));
      outcomes.add(
          readiness(
              item.invoiceId(),
              Long.toString(predictedRevision),
              item.studentAccountId(),
              "INVOICE"));
    }
    var released =
        free.stream()
            .map(i ->
                step(
                    i.resultId(),
                    i.basisRevisionId(),
                    i.studentAccountId(),
                    i.billingMonth(),
                    "NO_CHARGE",
                    actor,
                    predictedAt))
            .toList();
    advance(released);
    for (int i = 0; i < free.size(); i++) {
      var item = free.get(i);
      var resultRevision = released.get(i).getValue("child");
      postings.add(
          new PublicationWriteRepository.Posting(
              UUID.randomUUID(),
              null,
              PublicationWriteRepository.Kind.NO_CHARGE_RESULT,
              BigInteger.ZERO,
              item.resultId(),
              actor));
      outcomes.add(
          readiness(
              item.resultId(), resultRevision.toString(), item.studentAccountId(), "MONTH_RESULT"));
    }
    var actual = publication.publish(postings, outcomes, requested);
    if (actual.revision() != predictedRevision || !actual.postedAt().equals(predictedAt))
      throw new IllegalStateException(
          "Publication advanced after invoice forecast; retry full batch");
    return actual;
  }

  private static LocalDate sameMonth(LocalDate expected, LocalDate actual) {
    Objects.requireNonNull(actual);
    if (actual.getDayOfMonth() != 1 || (expected != null && !expected.equals(actual)))
      throw new IllegalArgumentException("Mixed or invalid issue service month");
    return actual;
  }

  private static MapSqlParameterSource step(
      UUID result,
      UUID expectedBasis,
      UUID student,
      LocalDate month,
      String nextState,
      UUID actor,
      Instant at) {
    return new MapSqlParameterSource("result", result)
        .addValue("basis", expectedBasis)
        .addValue("student", student)
        .addValue("month", month)
        .addValue("state", nextState)
        .addValue("child", UUID.randomUUID())
        .addValue("actor", actor)
        .addValue("at", Timestamp.from(at));
  }

  /** Runs the statement once per row, in order; true when every run wrote exactly one row. */
  private boolean eachWritesOne(String sql, List<MapSqlParameterSource> rows) {
    if (rows.isEmpty()) return true;
    var written = jdbc.batchUpdate(sql, rows.toArray(MapSqlParameterSource[]::new));
    return written.length == rows.size() && Arrays.stream(written).allMatch(n -> n == 1);
  }

  private void advance(List<MapSqlParameterSource> steps) {
    if (!eachWritesOne(
        """
        UPDATE finance_month_result m SET state=:state,revision=m.revision+1,current_revision_id=:child
        FROM finance_month_result_revision r
        WHERE m.id=:result AND m.student_account_id=:student AND m.billing_month=:month
          AND m.state='PREVIEW' AND m.current_revision_id=:basis AND m.revision<9223372036854775807
          AND r.id=:basis AND r.result_id=m.id AND r.revision=m.revision AND r.state='PREVIEW'
        """,
        steps)) throw new IllegalArgumentException("Missing, stale or already issued preview");
    if (!eachWritesOne(
        """
        INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,
          source_coverage_json,recorded_at,actor_id)
        SELECT :child,m.id,m.revision,:state,r.basis_json,r.source_coverage_json,:at,:actor
        FROM finance_month_result m JOIN finance_month_result_revision r
          ON r.id=:basis AND r.result_id=m.id
        WHERE m.id=:result AND m.current_revision_id=:child
        """,
        steps)) throw new IllegalStateException("Cannot retain issued result revision");
  }

  private static PublicationWriteRepository.Outcome readiness(
      UUID source, String revision, UUID student, String recordType) {
    return new PublicationWriteRepository.Outcome(
        UUID.randomUUID(),
        source,
        revision,
        student,
        null,
        "ACCOMMODATION",
        "FINANCIAL_READINESS_CHANGED",
        PublicationWriteRepository.Stream.READINESS,
        null,
        recordType,
        source.toString());
  }

  private void insertInvoices(List<BillingIssueRecord> items, long revision, Instant at) {
    var rows =
        items.stream()
            .map(item ->
                new MapSqlParameterSource("id", item.invoiceId())
                    .addValue("result", item.resultId())
                    .addValue("basis", item.basisRevisionId())
                    .addValue("student", item.studentAccountId())
                    .addValue("month", item.billingMonth())
                    .addValue("reference", "F15-" + item.invoiceId())
                    .addValue("at", Timestamp.from(at))
                    .addValue("due", item.dueDate())
                    .addValue("total", new BigDecimal(item.originalTotal()))
                    .addValue("revision", revision))
            .toList();
    if (!eachWritesOne(
        """
        INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,
          original_total,basis_revision,issued_ledger_revision)
        SELECT :id,m.id,:reference,:at,:due,:total,:basis,:revision
        FROM finance_month_result m WHERE m.id=:result AND m.student_account_id=:student
          AND m.billing_month=:month AND m.state='ISSUED'
        """,
        rows)) throw new IllegalStateException("Issued result identity changed");
  }

  private void insertLines(List<BillingIssueRecord> items) {
    var rows =
        items.stream()
            .flatMap(item -> item.lines().stream().map(line -> line(item.invoiceId(), line)))
            .toList();
    if (!eachWritesOne(
        """
        INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,
          nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,
          assignment_revision,basis_refs_json,rent_revision,reading_revision,tariff_revision)
        VALUES(:id,:invoice,:room,:roomType,:month,:kind,:nights,:days,:quantity,CAST(:exact AS jsonb),
          :amount,:rounding,:assignment,CAST(:refs AS jsonb),:rent,:reading,:tariff)
        """,
        rows)) throw new IllegalStateException("Invoice line was not retained");
  }

  private static MapSqlParameterSource line(UUID invoice, BillingIssueRecord.Line line) {
    return new MapSqlParameterSource("id", line.id())
        .addValue("invoice", invoice)
        .addValue("room", line.roomId())
        .addValue("roomType", line.roomTypeId())
        .addValue("month", line.serviceMonth())
        .addValue("kind", line.kind().name())
        .addValue("nights", line.nights())
        .addValue("days", line.monthDays())
        .addValue("quantity", line.quantity())
        .addValue("exact", line.exactBasisJson())
        .addValue("amount", new BigDecimal(line.roundedAmount()))
        .addValue("rounding", line.roundingRuleVersion())
        .addValue("assignment", line.assignmentRevision())
        .addValue("refs", line.basisRefsJson())
        .addValue("rent", line.rentRevision())
        .addValue("reading", line.readingRevision())
        .addValue("tariff", line.tariffRevision());
  }
}
