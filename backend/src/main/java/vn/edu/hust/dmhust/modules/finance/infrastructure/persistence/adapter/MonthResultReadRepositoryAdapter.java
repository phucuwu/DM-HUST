package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;

@Repository
public class MonthResultReadRepositoryAdapter implements MonthResultReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public MonthResultReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  @Override
  public Optional<Current> find(UUID resultId) {
    return jdbc.query(
        """
        SELECT m.id AS owner_id,m.student_account_id,m.billing_month,m.state AS owner_state,
               m.revision AS owner_revision,
               (SELECT count(*) FROM finance_month_result_revision x WHERE x.result_id=m.id) AS history_count,
               (SELECT i.id FROM finance_invoice i WHERE i.month_result_id=m.id) AS invoice_id,
               r.*
        FROM finance_month_result m
        LEFT JOIN finance_month_result_revision r
          ON r.id=m.current_revision_id AND r.result_id=m.id AND r.revision=m.revision AND r.state=m.state
        WHERE m.id=:id
        """,
        new MapSqlParameterSource("id", Objects.requireNonNull(resultId)),
        (ResultSetExtractor<Optional<Current>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              if (rs.getObject("id") == null)
                throw new IllegalStateException("Inconsistent current month-result revision");
              return Optional.of(
                  new Current(
                      resultId,
                      rs.getObject("student_account_id", UUID.class),
                      rs.getDate("billing_month").toLocalDate(),
                      rs.getString("owner_state"),
                      rs.getLong("history_count"),
                      Optional.ofNullable(rs.getObject("invoice_id", UUID.class)),
                      revision(rs)));
            });
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-04
  @Override
  public Optional<Page> history(UUID resultId, int page, int size) {
    Objects.requireNonNull(resultId);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid month-result history page");
    var p =
        new MapSqlParameterSource("id", resultId)
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
    return jdbc.query(
        """
        WITH owner AS (SELECT id FROM finance_month_result WHERE id=:id),
        total AS (SELECT count(*) AS total FROM finance_month_result_revision WHERE result_id=:id)
        SELECT o.id AS owner_id,t.total,r.* FROM owner o CROSS JOIN total t
        LEFT JOIN LATERAL(SELECT * FROM finance_month_result_revision
          WHERE result_id=o.id ORDER BY revision,id LIMIT :limit OFFSET :offset) r ON TRUE
        ORDER BY r.revision,r.id
        """,
        p,
        (ResultSetExtractor<Optional<Page>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              long total = rs.getLong("total");
              var rows = new ArrayList<Revision>();
              do {
                if (rs.getObject("id") != null) rows.add(revision(rs));
              } while (rs.next());
              return Optional.of(new Page(resultId, rows, total, page, size));
            });
  }

  private static Revision revision(ResultSet rs) throws SQLException {
    return new Revision(
        rs.getObject("id", UUID.class),
        rs.getLong("revision"),
        rs.getString("state"),
        rs.getString("basis_json"),
        rs.getString("source_coverage_json"),
        rs.getTimestamp("recorded_at").toInstant(),
        rs.getObject("actor_id", UUID.class),
        rs.getObject("source_correction_id", UUID.class));
  }
}
