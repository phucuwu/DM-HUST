package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyFactsReadRepository;

@Repository
public class ResidencyFactsReadRepositoryAdapter implements ResidencyFactsReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public ResidencyFactsReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-11 BR-RM-40
  @Override
  public List<StayFact> factsOf(
      Set<UUID> studentIds, Set<UUID> expectedStays, Instant from, Instant until) {
    MapSqlParameterSource parameters =
        new MapSqlParameterSource("students", studentIds)
            .addValue("from", Timestamp.from(from))
            .addValue("until", Timestamp.from(until));
    String expected = "";
    if (!expectedStays.isEmpty()) {
      expected = " OR s.id IN (:stays)";
      parameters.addValue("stays", expectedStays);
    }
    // One statement, so that the facts and the revisions come from the same snapshot.
    // A stay from before residency_event has no event; its row's own time stands in.
    return jdbc.query(
        "SELECT s.id AS stay_id, s.student_account_id, s.revision, COALESCE((SELECT"
            + " max(e.recorded_at) FROM residency_event e WHERE e.stay_id = s.id), s.updated_at)"
            + " AS recorded_at, a.id AS assignment_id, a.room_id, a.effective_start_at,"
            + " a.checked_in_at, a.checked_out_at FROM residency_stay s"
            + " LEFT JOIN room_assignment a ON a.stay_id = s.id"
            + " AND a.status IN ('CHECKED_IN', 'CHECKED_OUT')"
            + " AND least(a.effective_start_at, a.checked_in_at) < :until"
            + " AND (a.checked_out_at IS NULL OR a.checked_out_at > :from)"
            + " WHERE (s.student_account_id IN (:students) AND a.id IS NOT NULL)"
            + expected
            + " ORDER BY s.student_account_id, a.checked_in_at, a.id, s.id",
        parameters,
        (r, n) ->
            new StayFact(
                r.getObject("stay_id", UUID.class),
                r.getObject("student_account_id", UUID.class),
                r.getLong("revision"),
                instant(r, "recorded_at"),
                residence(r)));
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-01 AC-S2-F15-005-03
  @Override
  public List<StayFact> factsIn(Set<UUID> roomIds, Instant from, Instant until) {
    MapSqlParameterSource parameters =
        new MapSqlParameterSource("rooms", roomIds)
            .addValue("from", Timestamp.from(from))
            .addValue("until", Timestamp.from(until));
    // One statement, so that the segments and the stay revisions come from the same snapshot.
    return jdbc.query(
        "SELECT s.id AS stay_id, s.student_account_id, s.revision, COALESCE((SELECT"
            + " max(e.recorded_at) FROM residency_event e WHERE e.stay_id = s.id), s.updated_at)"
            + " AS recorded_at, a.id AS assignment_id, a.room_id, a.effective_start_at,"
            + " a.checked_in_at, a.checked_out_at FROM room_assignment a"
            + " JOIN residency_stay s ON s.id = a.stay_id"
            + " WHERE a.room_id IN (:rooms)"
            + " AND a.status IN ('CHECKED_IN', 'CHECKED_OUT')"
            + " AND least(a.effective_start_at, a.checked_in_at) < :until"
            + " AND (a.checked_out_at IS NULL OR a.checked_out_at > :from)"
            + " ORDER BY a.room_id, a.checked_in_at, a.id",
        parameters,
        (r, n) ->
            new StayFact(
                r.getObject("stay_id", UUID.class),
                r.getObject("student_account_id", UUID.class),
                r.getLong("revision"),
                instant(r, "recorded_at"),
                residence(r)));
  }

  private static Residence residence(ResultSet row) throws SQLException {
    UUID assignment = row.getObject("assignment_id", UUID.class);
    return assignment == null
        ? null
        : new Residence(
            assignment,
            row.getObject("room_id", UUID.class),
            instant(row, "effective_start_at"),
            instant(row, "checked_in_at"),
            instant(row, "checked_out_at"));
  }

  private static Instant instant(ResultSet row, String column) throws SQLException {
    Timestamp value = row.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }
}
