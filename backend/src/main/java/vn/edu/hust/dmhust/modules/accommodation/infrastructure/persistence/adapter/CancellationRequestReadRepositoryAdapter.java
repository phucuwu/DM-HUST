package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;

@Repository
public class CancellationRequestReadRepositoryAdapter implements CancellationRequestReadRepository {

  private static final String COLUMNS =
      "SELECT c.id, c.assignment_id, c.status, c.reason, c.submitted_at, c.withdrawn_at,"
          + " c.decided_at, c.decision_reason FROM cancellation_request c";

  private static final RowMapper<CancellationRequestRow> ROW =
      (r, n) ->
          new CancellationRequestRow(
              r.getObject("id", UUID.class),
              r.getObject("assignment_id", UUID.class),
              CancellationRequestStatus.valueOf(r.getString("status")),
              r.getString("reason"),
              instant(r.getTimestamp("submitted_at")),
              instant(r.getTimestamp("withdrawn_at")),
              instant(r.getTimestamp("decided_at")),
              r.getString("decision_reason"));

  private final NamedParameterJdbcOperations jdbc;

  public CancellationRequestReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<CancellationRequestRow> findOwnRequest(UUID requestId, UUID studentAccountId) {
    return jdbc
        .query(
            COLUMNS
                + " JOIN room_assignment a ON a.id = c.assignment_id"
                + " WHERE c.id = :id AND a.student_account_id = :student",
            new MapSqlParameterSource("id", requestId).addValue("student", studentAccountId),
            ROW)
        .stream()
        .findFirst();
  }

  @Override
  public boolean hasPending(UUID assignmentId) {
    Boolean pending =
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM cancellation_request"
                + " WHERE assignment_id = :assignment AND status = 'PENDING')",
            new MapSqlParameterSource("assignment", assignmentId),
            Boolean.class);
    return Boolean.TRUE.equals(pending);
  }

  @Override
  public List<CancellationRequestRow> requestsOf(Collection<UUID> assignmentIds) {
    if (assignmentIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        COLUMNS + " WHERE c.assignment_id IN (:assignments) ORDER BY c.submitted_at DESC, c.id ASC",
        new MapSqlParameterSource("assignments", assignmentIds),
        ROW);
  }

  // TRACE: US-S2-F17-008 US-S2-F17-005 AC-S2-F17-008-04 AC-S2-F17-005-03
  @Override
  public Map<UUID, UUID> roomsOf(Collection<UUID> requestIds) {
    return rooms(
        "SELECT c.id, a.room_id FROM cancellation_request c"
            + " JOIN room_assignment a ON a.id = c.assignment_id WHERE c.id IN (:ids)",
        requestIds);
  }

  private Map<UUID, UUID> rooms(String sql, Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    Map<UUID, UUID> rooms = new HashMap<>();
    jdbc.query(
        sql,
        new MapSqlParameterSource("ids", ids),
        (RowCallbackHandler)
            r -> rooms.put(r.getObject("id", UUID.class), r.getObject("room_id", UUID.class)));
    return Map.copyOf(rooms);
  }

  private static Instant instant(Timestamp value) {
    return value == null ? null : value.toInstant();
  }
}
