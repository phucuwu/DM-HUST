package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessSourceRow;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReadinessSourceRow.MonthRow;

@Repository
public class FinancialReadinessReadRepositoryAdapter implements FinancialReadinessReadRepository {
  /*
   * One statement, so the head, the student's revisions and the month results share one snapshot.
   * A student's finance revision is the highest ledger revision of a readiness outcome owned by the
   * student or of a ledger event on one of the student's invoices. A change inside the reference
   * revision but posted after the reference timestamp is reported, because the balance read leaves
   * it out. No lock is taken.
   */
  private static final String SQL =
      """
      WITH fence AS (
        SELECT ledger_revision AS committed FROM finance_publication_fence WHERE id=1
      ),
      revisions AS (
        SELECT o.ledger_revision,o.posted_at FROM finance_outcome o
        WHERE o.owner=:student AND o.stream='READINESS'
        UNION ALL
        SELECT e.ledger_revision,e.posted_at FROM finance_ledger_event e
        JOIN finance_invoice i ON i.id=e.invoice_id
        JOIN finance_month_result r ON r.id=i.month_result_id
        WHERE r.student_account_id=:student
      ),
      student_revision AS (
        SELECT COALESCE(max(ledger_revision) FILTER (WHERE ledger_revision<=:reference),0) AS at_reference,
               COALESCE(max(ledger_revision),0) AS latest,
               COALESCE(bool_or(ledger_revision<=:reference AND posted_at>:asOf),false) AS after_as_of
        FROM revisions
      )
      SELECT f.committed,s.at_reference,s.latest,s.after_as_of,m.billing_month,m.state,
        EXISTS(SELECT 1 FROM finance_invoice i WHERE i.month_result_id=m.id) AS has_invoice,
        EXISTS(SELECT 1 FROM finance_month_result_revision v
               WHERE v.id=m.current_revision_id AND v.result_id=m.id
                 AND v.revision=m.revision AND v.state=m.state) AS current_revision
      FROM fence f CROSS JOIN student_revision s
      LEFT JOIN finance_month_result m
        ON m.student_account_id=:student AND m.billing_month IN (:months)
      ORDER BY m.billing_month
      """;

  private final NamedParameterJdbcOperations jdbc;

  public FinancialReadinessReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-009 AC-S2-F15-009-02 AC-S2-F15-009-03
  @Override
  public FinancialReadinessSourceRow read(
      UUID studentAccountId,
      Set<LocalDate> requiredMonths,
      long referenceRevision,
      Instant referenceAsOf) {
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(referenceAsOf);
    if (requiredMonths.isEmpty() || referenceRevision < 0)
      throw new IllegalArgumentException("Invalid readiness source request");
    var p =
        new MapSqlParameterSource("student", studentAccountId)
            .addValue("months", List.copyOf(requiredMonths))
            .addValue("reference", referenceRevision)
            .addValue("asOf", Timestamp.from(referenceAsOf));
    FinancialReadinessSourceRow row =
        jdbc.query(
            SQL,
            p,
            (ResultSetExtractor<FinancialReadinessSourceRow>)
                rs -> {
                  if (!rs.next()) return null;
                  long committed = rs.getLong("committed");
                  long atReference = rs.getLong("at_reference");
                  long latest = rs.getLong("latest");
                  boolean afterAsOf = rs.getBoolean("after_as_of");
                  var months = new ArrayList<MonthRow>();
                  do {
                    var month = rs.getDate("billing_month");
                    if (month != null)
                      months.add(
                          new MonthRow(
                              month.toLocalDate(),
                              rs.getString("state"),
                              rs.getBoolean("has_invoice"),
                              rs.getBoolean("current_revision")));
                  } while (rs.next());
                  return new FinancialReadinessSourceRow(
                      committed, atReference, latest, afterAsOf, months);
                });
    if (row == null) throw new IllegalStateException("Missing publication fence");
    if (referenceRevision > row.committedRevision())
      throw new IllegalArgumentException("Reference exceeds the committed Finance head");
    return row;
  }
}
