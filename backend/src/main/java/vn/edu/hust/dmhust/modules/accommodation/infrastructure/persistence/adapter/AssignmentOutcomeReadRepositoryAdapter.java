package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.AssignmentOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.AssignmentOutcomeRow;

/** {@code assignment_outcome} over JDBC, read without a lock. */
@Repository
public class AssignmentOutcomeReadRepositoryAdapter implements AssignmentOutcomeReadRepository {

  private final JdbcOperations jdbc;

  public AssignmentOutcomeReadRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  // TRACE: US-S2-F17-001 AC-S2-F17-001-03 AC-S2-F17-001-06
  @Override
  public List<AssignmentOutcomeRow> readAfter(long sequence, int limit) {
    return jdbc.query(
        "SELECT sequence, event_id, outcome_type, assignment_id, student_account_id,"
            + " cancellation_request_id, recorded_at"
            + " FROM assignment_outcome WHERE sequence > ? ORDER BY sequence LIMIT ?",
        (rs, n) ->
            new AssignmentOutcomeRow(
                rs.getLong("sequence"),
                rs.getObject("event_id", UUID.class),
                rs.getString("outcome_type"),
                rs.getObject("assignment_id", UUID.class),
                rs.getObject("student_account_id", UUID.class),
                rs.getObject("cancellation_request_id", UUID.class),
                rs.getTimestamp("recorded_at").toInstant()),
        sequence,
        limit);
  }
}
