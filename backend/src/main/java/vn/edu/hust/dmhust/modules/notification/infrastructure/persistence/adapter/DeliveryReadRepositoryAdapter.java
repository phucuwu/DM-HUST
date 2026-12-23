package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.DeliveryReadRepository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.FailureRow;
import vn.edu.hust.dmhust.modules.notification.domain.DeliveryStatus;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;

/** JDBC adapter for {@link DeliveryReadRepository}; selects no address column. */
@Repository
public class DeliveryReadRepositoryAdapter implements DeliveryReadRepository {

  private static final String SELECT =
      "SELECT d.id, d.status, d.attempts, d.last_error_class, d.updated_at,"
          + " n.kind, n.record_type, n.record_ref, n.source, n.owning_team"
          + " FROM notice_delivery d JOIN notice n ON n.id = d.notice_id";

  private static final RowMapper<FailureRow> ROW =
      (rs, i) ->
          new FailureRow(
              rs.getObject("id", UUID.class),
              NoticeKind.valueOf(rs.getString("kind")),
              rs.getString("record_type"),
              rs.getString("record_ref"),
              NoticeSource.valueOf(rs.getString("source")),
              OwningTeam.valueOf(rs.getString("owning_team")),
              DeliveryStatus.valueOf(rs.getString("status")),
              rs.getInt("attempts"),
              rs.getString("last_error_class"),
              rs.getObject("updated_at", OffsetDateTime.class).toInstant());

  private final NamedParameterJdbcOperations jdbc;

  public DeliveryReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-02 AC-S2-F17-005-03
  @Override
  public List<FailureRow> failures(OwningTeam team, long offset, int limit) {
    return jdbc.query(
        SELECT
            + " WHERE d.status = :failed AND n.owning_team = :team"
            + " ORDER BY d.updated_at DESC, d.id LIMIT :limit OFFSET :offset",
        team(team).addValue("limit", limit).addValue("offset", offset),
        ROW);
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-02
  @Override
  public long countFailures(OwningTeam team) {
    Long count =
        jdbc.queryForObject(
            "SELECT count(*) FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
                + " WHERE d.status = :failed AND n.owning_team = :team",
            team(team),
            Long.class);
    return count == null ? 0 : count;
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-04
  @Override
  public Optional<FailureRow> find(UUID deliveryId) {
    return jdbc
        .query(SELECT + " WHERE d.id = :id", new MapSqlParameterSource("id", deliveryId), ROW)
        .stream()
        .findFirst();
  }

  private static MapSqlParameterSource team(OwningTeam team) {
    return new MapSqlParameterSource()
        .addValue("failed", DeliveryStatus.FAILED.name())
        .addValue("team", team.name());
  }
}
