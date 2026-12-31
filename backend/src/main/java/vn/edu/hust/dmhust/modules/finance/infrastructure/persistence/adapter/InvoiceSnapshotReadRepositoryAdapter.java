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
    var pageCte =
        sort == Sort.ID_ASC || sort == Sort.ID_DESC
            ? """
            , paged AS (
              SELECT p.* FROM filtered p ORDER BY
            """
                + order
                + """
                 LIMIT :limit OFFSET :offset
                ), invoice_page AS (
                  SELECT p.*,i.issued_at,i.basis_revision FROM paged p JOIN finance_invoice i ON i.id=p.id
                )
                """
            : """
            , selected AS (
              SELECT f.*,i.issued_at,i.basis_revision FROM filtered f JOIN finance_invoice i ON i.id=f.id
            ), invoice_page AS (
              SELECT p.* FROM selected p ORDER BY
            """
                + order
                + " LIMIT :limit OFFSET :offset) ";
    var sql =
        PostedBalanceSql.basis()
                .replace("/*SCOPE*/", scope.isEmpty() ? "TRUE" : String.join(" AND ", scope))
            + pageCte
            + """
            SELECT h.committed_revision,t.invoice_count,t.producer_complete,x.broken,p.*,
              l.id AS line_id,l.room_id,l.room_type_id,l.service_month,l.kind,l.nights,l.month_days,
              l.quantity,l.exact_basis::text,l.rounded_amount,l.rounding_rule_version,l.assignment_revision,
              l.basis_refs_json::text,l.rent_revision,l.reading_revision,l.tariff_revision
            FROM head h CROSS JOIN totals t CROSS JOIN integrity x LEFT JOIN invoice_page p ON TRUE
            LEFT JOIN finance_invoice_line l ON l.invoice_id=p.id ORDER BY
            """
            + order
            + ",l.id ASC";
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
              boolean scopeComplete = rs.getBoolean("producer_complete");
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
                  size,
                  scopeComplete);
            });
  }

  private static BigInteger amount(ResultSet rs, String name) throws SQLException {
    return rs.getBigDecimal(name).toBigIntegerExact();
  }
}
