package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import static vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter.ApplicationWriteRepositoryAdapter.instant;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.application.port.read.AllocationQueueReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.QueueCandidateRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ReadSlice;

/**
 * The shared queue through one JDBC query. Membership is derived on read (R-05, S5-M2): approved,
 * not allocated applications of intakes whose window has closed, whose allocation is still open,
 * and whose first ranking has run, that is, the review deadline has passed or no application of the
 * intake still waits for review (F13-BA-13, F13-BA-14). No lock is taken.
 */
@Repository
public class AllocationQueueReadRepositoryAdapter implements AllocationQueueReadRepository {

  /**
   * The ranked queue as a CTE named {@code queue}. It needs {@link #QUEUE_PARAMS} copies of the
   * read instant as its first parameters.
   */
  static final String QUEUE_CTE =
      "WITH queue AS (SELECT a.id, a.revision, a.reference, a.student_account_id, a.intake_id,"
          + " a.stay_start, a.stay_end, a.preferences,"
          + " r.disability_point + r.hardship_point AS score, a.application_time,"
          + " i.allocation_closes_at,"
          + " row_number() OVER (ORDER BY r.disability_point + r.hardship_point DESC,"
          + " a.application_time ASC, a.reference ASC) AS position"
          + " FROM accommodation_application a"
          + " JOIN intake i ON i.id = a.intake_id"
          + " JOIN LATERAL (SELECT r.disability_point, r.hardship_point FROM application_review r"
          + " WHERE r.application_id = a.id"
          + " ORDER BY r.application_revision DESC, r.decided_at DESC LIMIT 1) r ON true"
          + " WHERE a.status = 'APPROVED' AND a.allocated_at IS NULL"
          + " AND i.cancelled_at IS NULL AND i.closes_at <= ? AND i.allocation_closes_at > ?"
          + " AND (i.review_deadline <= ? OR NOT EXISTS (SELECT 1 FROM accommodation_application o"
          + " WHERE o.intake_id = i.id AND o.status IN ('SUBMITTED', 'UNDER_REVIEW')))) ";

  static final int QUEUE_PARAMS = 3;

  private static final String SELECT =
      QUEUE_CTE
          + "SELECT id, revision, reference, student_account_id, intake_id, stay_start, stay_end,"
          + " preferences, score, application_time, position, allocation_closes_at FROM queue"
          + " ORDER BY position";

  private final JdbcOperations jdbc;

  public AllocationQueueReadRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-02 AC-S2-F13-006-03 AC-S2-F13-006-06
  @Override
  public List<QueueCandidateRow> candidates(Instant at) {
    Timestamp t = Timestamp.from(at);
    return jdbc.query(SELECT, (rs, n) -> row(rs), t, t, t);
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-02 AC-S2-F13-006-03 AC-S2-F13-006-06
  @Override
  public ReadSlice<QueueCandidateRow> candidates(Instant at, long offset, int size) {
    Timestamp t = Timestamp.from(at);
    Long total = jdbc.queryForObject(QUEUE_CTE + "SELECT count(*) FROM queue", Long.class, t, t, t);
    var items = jdbc.query(SELECT + " LIMIT ? OFFSET ?", (rs, n) -> row(rs), t, t, t, size, offset);
    return new ReadSlice<>(items, total == null ? 0 : total);
  }

  private static QueueCandidateRow row(ResultSet rs) throws SQLException {
    return new QueueCandidateRow(
        rs.getObject("id", UUID.class),
        rs.getLong("revision"),
        rs.getString("reference"),
        rs.getObject("student_account_id", UUID.class),
        rs.getObject("intake_id", UUID.class),
        rs.getObject("stay_start", LocalDate.class),
        rs.getObject("stay_end", LocalDate.class),
        rs.getString("preferences"),
        rs.getInt("score"),
        instant(rs, "application_time"),
        rs.getInt("position"),
        instant(rs, "allocation_closes_at"));
  }
}
