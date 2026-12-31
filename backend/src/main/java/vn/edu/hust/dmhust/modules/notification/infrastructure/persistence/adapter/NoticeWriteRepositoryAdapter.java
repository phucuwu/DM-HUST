package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.domain.DeliveryChannel;
import vn.edu.hust.dmhust.modules.notification.domain.DeliveryStatus;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;

/** JDBC adapter for {@link NoticeWriteRepository}. */
@Repository
public class NoticeWriteRepositoryAdapter implements NoticeWriteRepository {

  private static final int INSERT_BATCH = 200;

  private static final String INSERT =
      "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type,"
          + " record_ref, corrects_event_id, owning_team, outcome_recorded_at, created_at) VALUES :rows"
          + " ON CONFLICT (source, source_event_id, recipient_account_id) DO NOTHING"
          + " RETURNING id";

  /**
   * One email delivery per notice. No preference row means enabled (data model §1.4); an opt-out
   * creates the row as {@code SUPPRESSED}, never attempted (AC-S2-F17-005-05).
   */
  private static final String DELIVERY =
      "INSERT INTO notice_delivery (id, notice_id, channel, status, attempts, next_attempt_at,"
          + " last_error_class, sent_at, updated_at, version)"
          + " SELECT :id, n.id, :channel,"
          + " CASE WHEN p.emails_enabled IS FALSE THEN :suppressed ELSE :pending END, 0,"
          + " CASE WHEN p.emails_enabled IS FALSE THEN NULL ELSE :now END,"
          + " NULL, NULL, :now, 0"
          + " FROM notice n"
          + " LEFT JOIN business_email_preference p ON p.account_id = n.recipient_account_id"
          + " WHERE n.id = :noticeId"
          + " ON CONFLICT (notice_id, channel) DO NOTHING";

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
  public List<UUID> createIfAbsent(List<Notice> notices) {
    List<UUID> inserted = new ArrayList<>();
    for (int start = 0; start < notices.size(); start += INSERT_BATCH) {
      List<Notice> batch = notices.subList(start, Math.min(start + INSERT_BATCH, notices.size()));
      List<Object[]> rows = new ArrayList<>(batch.size());
      for (Notice n : batch) {
        rows.add(
            new Object[] {
              n.id(),
              n.recipientAccountId(),
              n.source().name(),
              n.sourceEventId(),
              n.kind().name(),
              n.recordType(),
              n.recordRef(),
              n.correctsEventId().orElse(null),
              n.owningTeam().name(),
              ts(n.outcomeRecordedAt()),
              ts(n.createdAt())
            });
      }
      // RETURNING has no guaranteed order. Consume each inserted ID once in input order.
      var ids = new HashSet<>(jdbc.queryForList(INSERT, Map.of("rows", rows), UUID.class));
      for (Notice notice : batch) {
        if (ids.remove(notice.id())) {
          inserted.add(notice.id());
        }
      }
    }
    return inserted;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 AC-S2-F17-003-02 US-S2-F17-005 AC-S2-F17-005-05
  @Override
  public int createDeliveries(List<UUID> noticeIds, Instant now) {
    if (noticeIds.isEmpty()) {
      return 0;
    }
    SqlParameterSource[] rows =
        noticeIds.stream()
            .map(noticeId ->
                new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID())
                    .addValue("noticeId", noticeId)
                    .addValue("channel", DeliveryChannel.EMAIL.name())
                    .addValue("suppressed", DeliveryStatus.SUPPRESSED.name())
                    .addValue("pending", DeliveryStatus.PENDING.name())
                    .addValue("now", ts(now)))
            .toArray(SqlParameterSource[]::new);
    int created = 0;
    for (int count : jdbc.batchUpdate(DELIVERY, rows)) {
      created += Math.max(count, 0);
    }
    return created;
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
