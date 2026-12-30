package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingBatchReadRepository;

@Repository
public class BillingBatchReadRepositoryAdapter implements BillingBatchReadRepository {
  /*
   * One statement: the batch, its cases, each case's current result and current revision, and the
   * original invoice if any. The current revision must belong to the result at its revision and
   * state; a case whose result is inconsistent is dropped by the join and then fails the count.
   */
  private static final String SQL =
      """
      SELECT b.id,b.billing_month,b.batch_revision,b.prepared_by,b.prepared_at,b.selected_count,
             c.student_account_id,c.result_id,c.result_revision_id,c.state_at_prepare,
             m.student_account_id AS result_student,m.billing_month AS result_month,
             m.state,m.revision,m.current_revision_id,
             CAST(v.basis_json AS text) AS basis_json,
             CAST(v.source_coverage_json AS text) AS coverage_json,
             i.id AS invoice_id,i.original_total,i.due_date,i.issued_at
      FROM finance_billing_batch b
      JOIN finance_billing_batch_case c ON c.batch_id=b.id
      JOIN finance_month_result m ON m.id=c.result_id
      JOIN finance_month_result_revision v ON v.id=m.current_revision_id AND v.result_id=m.id
        AND v.revision=m.revision AND v.state=m.state
      LEFT JOIN finance_invoice i ON i.month_result_id=m.id
      WHERE b.id=:id
      ORDER BY c.student_account_id
      """;

  private final NamedParameterJdbcOperations jdbc;

  public BillingBatchReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  @Override
  public Optional<Batch> find(UUID batchId) {
    Objects.requireNonNull(batchId);
    Batch batch =
        jdbc.query(
            SQL,
            new MapSqlParameterSource("id", batchId),
            (ResultSetExtractor<Batch>)
                rs -> {
                  if (!rs.next()) return null;
                  var id = rs.getObject("id", UUID.class);
                  var month = rs.getDate("billing_month").toLocalDate();
                  var revision = rs.getString("batch_revision");
                  var by = rs.getObject("prepared_by", UUID.class);
                  var at = rs.getTimestamp("prepared_at").toInstant();
                  int count = rs.getInt("selected_count");
                  var cases = new ArrayList<Case>();
                  do {
                    var student = rs.getObject("student_account_id", UUID.class);
                    if (!student.equals(rs.getObject("result_student", UUID.class))
                        || !month.equals(rs.getDate("result_month").toLocalDate()))
                      throw new IllegalStateException("Prepared case points to a foreign result");
                    var total = rs.getBigDecimal("original_total");
                    cases.add(
                        new Case(
                            student,
                            rs.getObject("result_id", UUID.class),
                            rs.getObject("result_revision_id", UUID.class),
                            rs.getString("state_at_prepare"),
                            rs.getString("state"),
                            rs.getLong("revision"),
                            rs.getObject("current_revision_id", UUID.class),
                            rs.getString("basis_json"),
                            rs.getString("coverage_json"),
                            rs.getObject("invoice_id", UUID.class),
                            total == null ? null : total.toBigIntegerExact(),
                            rs.getDate("due_date") == null
                                ? null
                                : rs.getDate("due_date").toLocalDate(),
                            rs.getTimestamp("issued_at") == null
                                ? null
                                : rs.getTimestamp("issued_at").toInstant()));
                  } while (rs.next());
                  if (cases.size() != count)
                    throw new IllegalStateException("Prepared batch lost a case");
                  return new Batch(id, month, revision, by, at, count, cases);
                });
    return Optional.ofNullable(batch);
  }
}
