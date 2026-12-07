package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;

/** JDBC adapter for {@link NoticeWriteRepository}. */
@Repository
public class NoticeWriteRepositoryAdapter implements NoticeWriteRepository {

  private static final String INSERT =
      "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type,"
          + " record_ref, corrects_event_id, owning_team, outcome_recorded_at, created_at, read_at)"
          + " VALUES (:id, :recipient, :source, :eventId, :kind, :recordType, :recordRef,"
          + " :corrects, :team, :recordedAt, :createdAt, NULL)"
          + " ON CONFLICT (source, source_event_id, recipient_account_id) DO NOTHING";

  private final NamedParameterJdbcOperations jdbc;

  public NoticeWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F17-001 AC-S2-F17-001-06
  @Override
  public long lockPosition(NoticeSource source, Instant now) {
    jdbc.update(
        "INSERT INTO notification_feed_position (source, last_position, updated_at)"
            + " VALUES (:source, 0, :now) ON CONFLICT (source) DO NOTHING",
        new MapSqlParameterSource().addValue("source", source.name()).addValue("now", ts(now)));
    Long position =
        jdbc.queryForObject(
            "SELECT last_position FROM notification_feed_position WHERE source = :source"
                + " FOR UPDATE",
            Map.of("source", source.name()),
            Long.class);
    return position == null ? 0 : position;
  }

  // TRACE: US-S2-F17-001 AC-S2-F17-001-02
  @Override
  public int createIfAbsent(List<Notice> notices) {
    if (notices.isEmpty()) {
      return 0;
    }
    SqlParameterSource[] rows =
        notices.stream()
            .map(n ->
                new MapSqlParameterSource()
                    .addValue("id", n.id())
                    .addValue("recipient", n.recipientAccountId())
                    .addValue("source", n.source().name())
                    .addValue("eventId", n.sourceEventId())
                    .addValue("kind", n.kind().name())
                    .addValue("recordType", n.recordType())
                    .addValue("recordRef", n.recordRef())
                    .addValue("corrects", n.correctsEventId().orElse(null))
                    .addValue("team", n.owningTeam().name())
                    .addValue("recordedAt", ts(n.outcomeRecordedAt()))
                    .addValue("createdAt", ts(n.createdAt())))
            .toArray(SqlParameterSource[]::new);
    int inserted = 0;
    for (int count : jdbc.batchUpdate(INSERT, rows)) {
      inserted += Math.max(count, 0);
    }
    return inserted;
  }

  @Override
  public void advancePosition(NoticeSource source, long position, Instant now) {
    jdbc.update(
        "UPDATE notification_feed_position SET last_position = :position, updated_at = :now"
            + " WHERE source = :source",
        new MapSqlParameterSource()
            .addValue("position", position)
            .addValue("now", ts(now))
            .addValue("source", source.name()));
  }

  // TRACE: US-S2-F17-002 AC-S2-F17-002-02
  @Override
  public boolean markRead(UUID noticeId, UUID recipientAccountId, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("id", noticeId)
            .addValue("recipient", recipientAccountId)
            .addValue("now", ts(now));
    jdbc.update(
        "UPDATE notice SET read_at = :now"
            + " WHERE id = :id AND recipient_account_id = :recipient AND read_at IS NULL",
        params);
    Integer mine =
        jdbc.queryForObject(
            "SELECT count(*) FROM notice WHERE id = :id AND recipient_account_id = :recipient",
            params,
            Integer.class);
    return mine != null && mine > 0;
  }

  // TRACE: US-S2-F17-009 AC-S2-F17-009-01 AC-S2-F17-009-02
  @Override
  public int purgeCreatedBefore(Instant cutoff, int batch) {
    return jdbc.update(
        "DELETE FROM notice WHERE id IN (SELECT id FROM notice WHERE created_at < :cutoff"
            + " ORDER BY created_at LIMIT :batch)",
        new MapSqlParameterSource().addValue("cutoff", ts(cutoff)).addValue("batch", batch));
  }

  private static OffsetDateTime ts(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
