package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.NoticeReadRepository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.NoticeRow;

/** JDBC adapter for {@link NoticeReadRepository}. */
@Repository
public class NoticeReadRepositoryAdapter implements NoticeReadRepository {

  private static final String COLUMNS = "id, kind, record_type, record_ref, created_at, read_at";

  private static final RowMapper<NoticeRow> ROW =
      (rs, i) -> {
        OffsetDateTime readAt = rs.getObject("read_at", OffsetDateTime.class);
        return new NoticeRow(
            rs.getObject("id", UUID.class),
            rs.getString("kind"),
            rs.getString("record_type"),
            rs.getString("record_ref"),
            rs.getObject("created_at", OffsetDateTime.class).toInstant(),
            readAt == null ? null : readAt.toInstant());
      };

  private final NamedParameterJdbcOperations jdbc;

  public NoticeReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F17-002 AC-S2-F17-002-01
  @Override
  public List<NoticeRow> inbox(UUID recipientAccountId, int page, int size) {
    return jdbc.query(
        "SELECT "
            + COLUMNS
            + " FROM notice WHERE recipient_account_id = :recipient"
            + " ORDER BY created_at DESC, id LIMIT :limit OFFSET :offset",
        new MapSqlParameterSource()
            .addValue("recipient", recipientAccountId)
            .addValue("limit", size)
            .addValue("offset", (long) page * size),
        ROW);
  }

  @Override
  public long count(UUID recipientAccountId) {
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM notice WHERE recipient_account_id = :recipient",
            Map.of("recipient", recipientAccountId),
            Long.class);
    return n == null ? 0 : n;
  }

  // TRACE: US-S2-F17-002 AC-S2-F17-002-01
  @Override
  public long unreadCount(UUID recipientAccountId) {
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM notice WHERE recipient_account_id = :recipient"
                + " AND read_at IS NULL",
            Map.of("recipient", recipientAccountId),
            Long.class);
    return n == null ? 0 : n;
  }

  // TRACE: US-S2-F17-002 AC-S2-F17-002-03
  @Override
  public Optional<NoticeRow> find(UUID noticeId, UUID recipientAccountId) {
    return jdbc
        .query(
            "SELECT "
                + COLUMNS
                + " FROM notice WHERE id = :id AND recipient_account_id = :recipient",
            new MapSqlParameterSource()
                .addValue("id", noticeId)
                .addValue("recipient", recipientAccountId),
            ROW)
        .stream()
        .findFirst();
  }
}
