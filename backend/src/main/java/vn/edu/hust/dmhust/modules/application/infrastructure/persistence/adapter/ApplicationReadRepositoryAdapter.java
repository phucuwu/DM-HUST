package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import static vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter.ApplicationWriteRepositoryAdapter.instant;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.OwnApplicationRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ReadSlice;

/** The student's own applications through JDBC, with the latest review and appeal of each. */
@Repository
public class ApplicationReadRepositoryAdapter implements ApplicationReadRepository {

  private static final String SELECT =
      AllocationQueueReadRepositoryAdapter.QUEUE_CTE
          + "SELECT a.id, a.reference, a.intake_id, i.name AS intake_name, a.status,"
          + " a.allocated_at IS NOT NULL AS allocated, a.stay_start, a.stay_end, a.preferences,"
          + " a.claims_disability, a.claims_hardship, a.submitted_at, a.application_time,"
          + " a.revision, a.withdrawn_at, a.withdrawal_reason,"
          + " r.decision, r.reason AS decision_reason,"
          + " r.disability_point + r.hardship_point AS score, r.decided_at, r.appeal_open_until,"
          + " p.status AS appeal_status, p.filed_at AS appeal_filed_at,"
          + " p.decision_note AS appeal_decision_note, p.decided_at AS appeal_decided_at,"
          + " q.position AS queue_position"
          + " FROM accommodation_application a"
          + " JOIN intake i ON i.id = a.intake_id"
          + " LEFT JOIN LATERAL (SELECT * FROM application_review r WHERE r.application_id = a.id"
          + " ORDER BY r.application_revision DESC, r.decided_at DESC LIMIT 1) r ON true"
          + " LEFT JOIN LATERAL (SELECT * FROM application_appeal p WHERE p.application_id = a.id"
          + " ORDER BY p.filed_at DESC, p.id DESC LIMIT 1) p ON true"
          + " LEFT JOIN queue q ON q.id = a.id"
          + " WHERE a.student_account_id = ?";

  private final JdbcOperations jdbc;
  private final Clock clock;

  public ApplicationReadRepositoryAdapter(JdbcOperations jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  /** The queue CTE's instants, then {@code rest}. */
  private Object[] params(Object... rest) {
    Timestamp now = Timestamp.from(clock.instant());
    Object[] all = new Object[AllocationQueueReadRepositoryAdapter.QUEUE_PARAMS + rest.length];
    Arrays.fill(all, 0, AllocationQueueReadRepositoryAdapter.QUEUE_PARAMS, now);
    System.arraycopy(rest, 0, all, AllocationQueueReadRepositoryAdapter.QUEUE_PARAMS, rest.length);
    return all;
  }

  // TRACE: US-S2-F13-003 AC-S2-F13-003-01 AC-S2-F13-003-02
  @Override
  public ReadSlice<OwnApplicationRow> ownApplications(
      UUID studentAccountId, long offset, int size) {
    Long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM accommodation_application WHERE student_account_id = ?",
            Long.class,
            studentAccountId);
    var items =
        jdbc.query(
            SELECT + " ORDER BY a.submitted_at DESC, a.reference ASC LIMIT ? OFFSET ?",
            (rs, n) -> row(rs),
            params(studentAccountId, size, offset));
    return new ReadSlice<>(items, total == null ? 0 : total);
  }

  // TRACE: US-S2-F13-003 AC-S2-F13-003-02
  @Override
  public Optional<OwnApplicationRow> ownApplication(UUID studentAccountId, UUID applicationId) {
    return jdbc
        .query(
            SELECT + " AND a.id = ?", (rs, n) -> row(rs), params(studentAccountId, applicationId))
        .stream()
        .findFirst();
  }

  private static OwnApplicationRow row(ResultSet rs) throws SQLException {
    String decision = rs.getString("decision");
    int score = rs.getInt("score");
    Integer approvedScore = "APPROVED".equals(decision) && !rs.wasNull() ? score : null;
    return new OwnApplicationRow(
        rs.getObject("id", UUID.class),
        rs.getString("reference"),
        rs.getObject("intake_id", UUID.class),
        rs.getString("intake_name"),
        rs.getString("status"),
        rs.getBoolean("allocated"),
        rs.getObject("stay_start", LocalDate.class),
        rs.getObject("stay_end", LocalDate.class),
        rs.getString("preferences"),
        rs.getBoolean("claims_disability"),
        rs.getBoolean("claims_hardship"),
        instant(rs, "submitted_at"),
        instant(rs, "application_time"),
        rs.getLong("revision"),
        instant(rs, "withdrawn_at"),
        rs.getString("withdrawal_reason"),
        decision,
        "REJECTED".equals(decision) ? rs.getString("decision_reason") : null,
        approvedScore,
        instant(rs, "decided_at"),
        "REJECTED".equals(decision) ? instant(rs, "appeal_open_until") : null,
        rs.getString("appeal_status"),
        instant(rs, "appeal_filed_at"),
        rs.getString("appeal_decision_note"),
        instant(rs, "appeal_decided_at"),
        rs.getObject("queue_position", Long.class) == null ? null : rs.getInt("queue_position"));
  }
}
