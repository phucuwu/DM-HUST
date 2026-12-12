package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository;

@Repository
public final class BillingIssueSelectionReadRepositoryAdapter
    implements BillingIssueSelectionReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public BillingIssueSelectionReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = Objects.requireNonNull(jdbc);
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-03 AC-S2-F15-006-04
  @Override
  public List<Selection> read(LocalDate billingMonth, Set<UUID> studentAccountIds) {
    Objects.requireNonNull(billingMonth);
    if (billingMonth.getDayOfMonth() != 1)
      throw new IllegalArgumentException("Invalid billing month");
    var requested = Set.copyOf(studentAccountIds);
    if (requested.isEmpty() || requested.size() > 250)
      throw new IllegalArgumentException("Invalid selected student count");
    var ids = requested.stream().sorted(UUID::compareTo).toList();
    var found = new HashMap<UUID, Selection>();
    var params = new MapSqlParameterSource("month", billingMonth).addValue("students", ids);
    jdbc.query(
        """
        SELECT m.id result_id,m.student_account_id,m.billing_month,m.revision,m.state,
               m.current_revision_id,r.id verified_revision_id,r.state verified_state,
               i.id invoice_id,i.original_total,i.due_date,i.issued_at,
               CASE WHEN i.id IS NOT NULL THEN EXISTS(
                 SELECT 1 FROM finance_ledger_event e
                 WHERE e.invoice_id=i.id AND e.source_id=i.id AND e.kind='ORIGINAL'
                   AND e.signed_amount=i.original_total AND e.ledger_revision=i.issued_ledger_revision)
                 WHEN m.state='NO_CHARGE' THEN EXISTS(
                   SELECT 1 FROM finance_ledger_event e
                   WHERE e.source_id=m.id AND e.kind='NO_CHARGE_RESULT'
                     AND e.invoice_id IS NULL AND e.signed_amount=0)
                 ELSE true END publication_verified
        FROM finance_month_result m
        LEFT JOIN finance_month_result_revision r ON r.id=m.current_revision_id
          AND r.result_id=m.id AND r.revision=m.revision AND r.state=m.state
        LEFT JOIN finance_invoice i ON i.month_result_id=m.id
        WHERE m.billing_month=:month AND m.student_account_id IN (:students)
        """,
        params,
        rs -> {
          var selection = row(rs);
          if (found.putIfAbsent(selection.studentAccountId(), selection) != null)
            throw new IllegalStateException("Duplicate Finance student-month result");
        });
    var result = new ArrayList<Selection>(ids.size());
    for (var id : ids) {
      result.add(
          found.getOrDefault(
              id,
              new Selection(
                  id, billingMonth, State.MISSING, null, 0, null, null, null, null, null)));
    }
    return List.copyOf(result);
  }

  private Selection row(ResultSet rs) throws SQLException {
    var state = State.valueOf(rs.getString("state"));
    if (rs.getObject("verified_revision_id") == null
        || !rs.getBoolean("publication_verified")
        || (state == State.ISSUED && rs.getObject("invoice_id") == null)
        || (state == State.NO_CHARGE && rs.getObject("invoice_id") != null))
      throw new IllegalStateException("Incomplete Finance result publication");
    return new Selection(
        rs.getObject("student_account_id", UUID.class),
        rs.getDate("billing_month").toLocalDate(),
        state,
        rs.getObject("result_id", UUID.class),
        rs.getLong("revision"),
        rs.getObject("current_revision_id", UUID.class),
        rs.getObject("invoice_id", UUID.class),
        rs.getBigDecimal("original_total") == null
            ? null
            : rs.getBigDecimal("original_total").toBigIntegerExact(),
        rs.getDate("due_date") == null ? null : rs.getDate("due_date").toLocalDate(),
        rs.getTimestamp("issued_at") == null ? null : rs.getTimestamp("issued_at").toInstant());
  }
}
