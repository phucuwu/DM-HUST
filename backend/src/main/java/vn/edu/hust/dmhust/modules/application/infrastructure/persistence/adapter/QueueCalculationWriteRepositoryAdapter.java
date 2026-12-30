package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.application.domain.QueueCalculation;
import vn.edu.hust.dmhust.modules.application.domain.QueueEntry;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.QueueCalculationWriteRepository;

/** {@code queue_calculation} over JDBC. */
@Repository
public class QueueCalculationWriteRepositoryAdapter implements QueueCalculationWriteRepository {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final JdbcOperations jdbc;

  public QueueCalculationWriteRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-02
  @Override
  public List<UUID> dueForInitialRanking(Instant now, int limit) {
    Timestamp t = Timestamp.from(now);
    return jdbc.query(
        "SELECT i.id FROM intake i WHERE i.published_at IS NOT NULL AND i.cancelled_at IS NULL"
            + " AND i.closes_at <= ? AND i.allocation_closes_at > ?"
            + " AND (i.review_deadline <= ? OR NOT EXISTS (SELECT 1 FROM accommodation_application a"
            + " WHERE a.intake_id = i.id AND a.status IN ('SUBMITTED', 'UNDER_REVIEW')))"
            + " AND NOT EXISTS (SELECT 1 FROM queue_calculation c"
            + " WHERE c.intake_id = i.id AND c.trigger = 'INITIAL_RANKING')"
            + " ORDER BY i.closes_at, i.id LIMIT ?",
        (rs, n) -> rs.getObject(1, UUID.class),
        t,
        t,
        t,
        limit);
  }

  @Override
  public Optional<String> policy(UUID intakeId) {
    return jdbc
        .query(
            "SELECT ranking_policy FROM intake WHERE id = ?",
            (rs, n) -> Optional.ofNullable(rs.getString(1)),
            intakeId)
        .stream()
        .findFirst()
        .flatMap(p -> p);
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-02 AC-S2-F13-006-05
  @Override
  public boolean create(QueueCalculation c) {
    return jdbc.update(
            "INSERT INTO queue_calculation (id, calculated_at, trigger, intake_id, policy, entries)"
                + " VALUES (?, ?, ?, ?, ?, ?::jsonb)"
                + " ON CONFLICT (intake_id) WHERE trigger = 'INITIAL_RANKING' DO NOTHING",
            c.id(),
            Timestamp.from(c.calculatedAt()),
            c.trigger().name(),
            c.intakeId(),
            c.policy(),
            entries(c.entries()))
        == 1;
  }

  private static String entries(List<QueueEntry> entries) {
    return JSON.writeValueAsString(
        entries.stream()
            .map(e ->
                Map.of(
                    "applicationId", e.applicationId().toString(),
                    "revision", e.revision(),
                    "score", e.score(),
                    "applicationTime", e.applicationTime().toString(),
                    "reference", e.reference()))
            .toList());
  }
}
