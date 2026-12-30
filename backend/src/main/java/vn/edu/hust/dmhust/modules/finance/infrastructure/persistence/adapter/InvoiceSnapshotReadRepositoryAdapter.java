package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

@Repository
public class InvoiceSnapshotReadRepositoryAdapter implements InvoiceSnapshotReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public InvoiceSnapshotReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03 AC-S2-F15-008-04
  public Page read(
      BalanceReference ref,
      UUID invoiceId,
      UUID studentId,
      LocalDate month,
      int page,
      int size,
      Sort sort) {
    Objects.requireNonNull(ref);
    Objects.requireNonNull(sort);
    if (page < 0 || size < 1 || size > 100 || (month != null && month.getDayOfMonth() != 1))
      throw new IllegalArgumentException("Invalid invoice scope");
    var p =
        new MapSqlParameterSource("revision", ref.ledgerRevision())
            .addValue("asOf", Timestamp.from(ref.asOf()))
            .addValue("status", "ALL")
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
    var scope = new ArrayList<String>();
    if (invoiceId != null) {
      scope.add("i.id=:invoice");
      p.addValue("invoice", invoiceId);
    }
    if (studentId != null) {
      scope.add("m.student_account_id=:student");
      p.addValue("student", studentId);
    }
    if (month != null) {
      scope.add("m.billing_month=:month");
      p.addValue("month", month);
    }
    String order =
        switch (sort) {
          case ISSUED_ASC -> "p.issued_at ASC,p.id ASC";
          case ISSUED_DESC -> "p.issued_at DESC,p.id ASC";
          case ID_ASC -> "p.id ASC";
          case ID_DESC -> "p.id DESC";
        };
    String baseOrder =
        switch (sort) {
          case ISSUED_ASC -> "b.issued_at ASC,b.id ASC";
          case ISSUED_DESC -> "b.issued_at DESC,b.id ASC";
          case ID_ASC -> "b.id ASC";
          case ID_DESC -> "b.id DESC";
        };
    String scopeSql = scope.isEmpty() ? "TRUE" : String.join(" AND ", scope);
    var sql =
        """
        WITH head AS (
          SELECT ledger_revision AS committed_revision FROM finance_publication_fence WHERE id=1
        ), integrity AS (
          SELECT EXISTS(SELECT 1 FROM finance_invoice i
            JOIN finance_month_result m ON m.id=i.month_result_id CROSS JOIN head h
            WHERE i.issued_ledger_revision>h.committed_revision AND i.issued_at<=:asOf AND /*SCOPE*/) AS broken
        ), base AS (
          SELECT i.id,i.reference AS invoice_reference,m.student_account_id,m.billing_month,
                 i.due_date,i.original_total,i.issued_ledger_revision,i.issued_at,i.basis_revision
          FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id
          WHERE i.issued_ledger_revision<=:revision AND /*SCOPE*/ AND (
            EXISTS(SELECT 1 FROM finance_ledger_event e WHERE e.invoice_id=i.id AND e.kind='ORIGINAL'
              AND e.ledger_revision=i.issued_ledger_revision AND e.posted_at<=:asOf)
            OR (NOT EXISTS(SELECT 1 FROM finance_ledger_event e WHERE e.invoice_id=i.id AND e.kind='ORIGINAL'
                  AND e.ledger_revision=i.issued_ledger_revision) AND i.issued_at<=:asOf))
        ), totals AS (
          SELECT COUNT(*) AS invoice_count FROM base
        ), chosen AS (
          SELECT b.* FROM base b ORDER BY %s LIMIT :limit OFFSET :offset
        ), lines AS (
          SELECT l.invoice_id,COUNT(*) AS line_count,SUM(l.rounded_amount) AS line_amount
          FROM finance_invoice_line l JOIN chosen b ON b.id=l.invoice_id GROUP BY l.invoice_id
        ), sums AS (
          SELECT b.id,b.invoice_reference,b.student_account_id,b.billing_month,b.due_date,b.original_total,
            b.issued_at,b.basis_revision,
            COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind='ORIGINAL'),0) AS original_postings,
            COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind='ADJUSTMENT'),0) AS net_adjustments,
            -COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind IN('RECEIPT','REVERSAL')),0) AS net_receipts,
            COUNT(e.id) FILTER(WHERE e.kind='ORIGINAL') AS original_count,
            COUNT(e.id) FILTER(WHERE e.kind='ORIGINAL' AND
              (e.source_id<>b.id OR e.ledger_revision<>b.issued_ledger_revision)) AS original_bad,
            COUNT(e.id) FILTER(WHERE e.kind='ADJUSTMENT' AND NOT EXISTS(
              SELECT 1 FROM finance_adjustment a WHERE a.id=e.source_id AND a.invoice_id=b.id
                AND a.amount=e.signed_amount AND a.ledger_revision=e.ledger_revision
                AND a.posted_at=e.posted_at AND a.actor=e.actor_id)) AS adjustment_bad,
            (SELECT COUNT(*) FROM finance_adjustment a WHERE a.invoice_id=b.id
              AND a.ledger_revision<=:revision AND a.posted_at<=:asOf AND NOT EXISTS(
                SELECT 1 FROM finance_ledger_event ae WHERE ae.invoice_id=b.id AND ae.kind='ADJUSTMENT'
                  AND ae.source_id=a.id AND ae.signed_amount=a.amount AND ae.actor_id=a.actor
                  AND ae.ledger_revision=a.ledger_revision AND ae.posted_at=a.posted_at)) AS adjustment_unposted,
            COUNT(e.id) FILTER(WHERE e.kind IN('RECEIPT','REVERSAL') AND NOT EXISTS(
              SELECT 1 FROM finance_payment_posting_action pa WHERE pa.id=e.source_id
                AND pa.ledger_revision=e.ledger_revision AND pa.posted_at=e.posted_at
                AND pa.actor_id=e.actor_id AND (
                  (e.kind='RECEIPT' AND pa.target_invoice_id=b.id AND pa.amount_vnd=-e.signed_amount)
                  OR (e.kind='REVERSAL' AND pa.source_invoice_id=b.id AND pa.amount_vnd=e.signed_amount)))) AS receipt_bad,
            (SELECT COUNT(*) FROM finance_payment_posting_action pa WHERE pa.target_invoice_id=b.id
              AND pa.ledger_revision<=:revision AND pa.posted_at<=:asOf AND NOT EXISTS(
                SELECT 1 FROM finance_ledger_event pe WHERE pe.invoice_id=b.id AND pe.kind='RECEIPT'
                  AND pe.source_id=pa.id AND pe.signed_amount=-pa.amount_vnd AND pe.actor_id=pa.actor_id
                  AND pe.ledger_revision=pa.ledger_revision AND pe.posted_at=pa.posted_at))
            +(SELECT COUNT(*) FROM finance_payment_posting_action pa WHERE pa.source_invoice_id=b.id
              AND pa.ledger_revision<=:revision AND pa.posted_at<=:asOf AND NOT EXISTS(
                SELECT 1 FROM finance_ledger_event pe WHERE pe.invoice_id=b.id AND pe.kind='REVERSAL'
                  AND pe.source_id=pa.id AND pe.signed_amount=pa.amount_vnd AND pe.actor_id=pa.actor_id
                  AND pe.ledger_revision=pa.ledger_revision AND pe.posted_at=pa.posted_at)) AS receipt_unposted,
            COALESCE(MAX(l.line_count),0) AS line_count,COALESCE(MAX(l.line_amount),0) AS line_amount
          FROM chosen b LEFT JOIN finance_ledger_event e ON e.invoice_id=b.id
            AND e.ledger_revision<=:revision AND e.posted_at<=:asOf
          LEFT JOIN lines l ON l.invoice_id=b.id
          GROUP BY b.id,b.invoice_reference,b.student_account_id,b.billing_month,b.due_date,b.original_total,
            b.issued_ledger_revision,b.issued_at,b.basis_revision
        ), checks AS (
          SELECT *,original_count=0 OR line_count=0 AS row_missing,
            original_count>1 OR original_bad>0 OR adjustment_bad>0 OR adjustment_unposted>0
            OR receipt_bad>0 OR receipt_unposted>0
            OR (original_count>0 AND original_postings<>original_total)
            OR (line_count>0 AND line_amount<>original_total)
            OR original_postings+net_adjustments<0 OR net_receipts<0 AS row_inconsistent,
            original_postings+net_adjustments AS charges
          FROM sums
        ), invoice_page AS (
          SELECT *,NOT row_missing AND NOT row_inconsistent AS row_complete,
            GREATEST(charges-net_receipts,0) AS outstanding,GREATEST(net_receipts-charges,0) AS credit
          FROM checks
        )
        SELECT h.committed_revision,t.invoice_count,x.broken,p.*,
          l.id AS line_id,l.room_id,l.room_type_id,l.service_month,l.kind,l.nights,l.month_days,
          l.quantity,l.exact_basis::text,l.rounded_amount,l.rounding_rule_version,l.assignment_revision,
          l.basis_refs_json::text,l.rent_revision,l.reading_revision,l.tariff_revision
        FROM head h CROSS JOIN totals t CROSS JOIN integrity x LEFT JOIN invoice_page p ON TRUE
        LEFT JOIN finance_invoice_line l ON l.invoice_id=p.id ORDER BY %s,l.id ASC
        """
            .replace("/*SCOPE*/", scopeSql)
            .formatted(baseOrder, order);
    return JitOffRead.query(
        jdbc,
        sql,
        p,
        (ResultSetExtractor<Page>)
            rs -> {
              if (!rs.next())
                throw new IllegalStateException("Missing Finance publication producer");
              if (ref.ledgerRevision() > rs.getLong("committed_revision"))
                throw new IllegalStateException("Invalid retained financial cut");
              if (rs.getBoolean("broken"))
                throw new IllegalStateException("Invoice exceeds publication producer");
              long total = rs.getLong("invoice_count");
              var invoices = new LinkedHashMap<UUID, Invoice>();
              var lines = new HashMap<UUID, List<BillingIssueRecord.Line>>();
              do {
                var id = rs.getObject("id", UUID.class);
                if (id == null) continue;
                if (!invoices.containsKey(id)) {
                  boolean complete = rs.getBoolean("row_complete");
                  var reasons = EnumSet.noneOf(SourceProblem.class);
                  if (rs.getBoolean("row_missing")) reasons.add(SourceProblem.MISSING);
                  if (rs.getBoolean("row_inconsistent")) reasons.add(SourceProblem.INCONSISTENT);
                  var balance =
                      new BalanceRow(
                          id,
                          rs.getString("invoice_reference"),
                          rs.getObject("student_account_id", UUID.class),
                          rs.getObject("billing_month", LocalDate.class),
                          rs.getObject("due_date", LocalDate.class),
                          amount(rs, "original_total"),
                          complete ? amount(rs, "net_adjustments") : null,
                          complete ? amount(rs, "charges") : null,
                          complete ? amount(rs, "net_receipts") : null,
                          complete ? amount(rs, "outstanding") : null,
                          complete ? amount(rs, "credit") : null,
                          complete,
                          reasons,
                          new KnownPostedAmounts(
                              amount(rs, "original_postings"),
                              amount(rs, "net_adjustments"),
                              amount(rs, "net_receipts")),
                          ref);
                  invoices.put(
                      id,
                      new Invoice(
                          balance,
                          rs.getTimestamp("issued_at").toInstant(),
                          rs.getObject("basis_revision", UUID.class),
                          List.of()));
                  lines.put(id, new ArrayList<>());
                }
                if (rs.getObject("line_id") != null)
                  lines
                      .get(id)
                      .add(
                          new BillingIssueRecord.Line(
                              rs.getObject("line_id", UUID.class),
                              rs.getObject("room_id", UUID.class),
                              rs.getObject("room_type_id", UUID.class),
                              rs.getObject("service_month", LocalDate.class),
                              BillingIssueRecord.Kind.valueOf(rs.getString("kind")),
                              rs.getInt("nights"),
                              rs.getInt("month_days"),
                              rs.getBigDecimal("quantity"),
                              rs.getString("exact_basis"),
                              amount(rs, "rounded_amount"),
                              rs.getString("rounding_rule_version"),
                              rs.getString("assignment_revision"),
                              rs.getString("basis_refs_json"),
                              rs.getString("rent_revision"),
                              rs.getString("reading_revision"),
                              rs.getString("tariff_revision")));
              } while (rs.next());
              return new Page(
                  invoices.entrySet().stream()
                      .map(e ->
                          new Invoice(
                              e.getValue().balance(),
                              e.getValue().issuedAt(),
                              e.getValue().basisRevision(),
                              lines.get(e.getKey())))
                      .toList(),
                  total,
                  page,
                  size);
            });
  }

  private static BigInteger amount(ResultSet rs, String name) throws SQLException {
    return rs.getBigDecimal(name).toBigIntegerExact();
  }
}
