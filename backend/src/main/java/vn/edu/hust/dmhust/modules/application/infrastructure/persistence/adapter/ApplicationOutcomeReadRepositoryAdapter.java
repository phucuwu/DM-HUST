package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationOutcomeRow;

/** {@code application_outcome} over JDBC. */
@Repository
public class ApplicationOutcomeReadRepositoryAdapter implements ApplicationOutcomeReadRepository {

  private final JdbcOperations jdbc;

  public ApplicationOutcomeReadRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F13-009 AC-S2-F13-009-04
  @Override
  public List<ApplicationOutcomeRow> readAfter(long position, int limit) {
    return jdbc.query(
        "SELECT position, event_id, kind, student_account_id, record_type, record_ref, recorded_at"
            + " FROM application_outcome WHERE position > ? ORDER BY position LIMIT ?",
        (rs, n) ->
            new ApplicationOutcomeRow(
                rs.getLong("position"),
                rs.getObject("event_id", UUID.class),
                rs.getString("kind"),
                rs.getObject("student_account_id", UUID.class),
                rs.getString("record_type"),
                rs.getString("record_ref"),
                rs.getTimestamp("recorded_at").toInstant()),
        position,
        limit);
  }
}
