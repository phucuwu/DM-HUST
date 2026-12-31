package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.*;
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
    var advanceRows = new ArrayList<BillingIssueBatchSql.AdvanceRow>(charged.size() + free.size());
    var postings = new ArrayList<PublicationWriteRepository.Posting>(charged.size() + free.size());
    var outcomes =
        new ArrayList<PublicationWriteRepository.Outcome>(charged.size() * 2 + free.size());
    for (var item : charged) {
      advanceRows.add(
          new BillingIssueBatchSql.AdvanceRow(
              item.resultId(),
              item.basisRevisionId(),
              item.studentAccountId(),
              "ISSUED",
              UUID.randomUUID()));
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
    for (var item : free) {
      var resultRevision = UUID.randomUUID();
      advanceRows.add(
          new BillingIssueBatchSql.AdvanceRow(
              item.resultId(),
              item.basisRevisionId(),
              item.studentAccountId(),
              "NO_CHARGE",
              resultRevision));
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
    BillingIssueBatchSql.advanceAll(jdbc, advanceRows, month, actor, predictedAt);
    if (!charged.isEmpty()) {
      BillingIssueBatchSql.insertInvoices(
          jdbc, charged, month, due, predictedRevision, predictedAt);
      BillingIssueBatchSql.insertLines(jdbc, charged);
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
}
