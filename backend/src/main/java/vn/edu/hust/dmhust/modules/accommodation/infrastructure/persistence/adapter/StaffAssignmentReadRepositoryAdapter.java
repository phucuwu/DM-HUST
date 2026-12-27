package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationKind;
import vn.edu.hust.dmhust.modules.accommodation.domain.EndReason;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;

@Repository
public class StaffAssignmentReadRepositoryAdapter implements StaffAssignmentReadRepository {

  private static final Map<String, String> SORT_COLUMNS =
      Map.of(
          "startDate", "start_date",
          "createdAt", "created_at",
          "reservedUntil", "reserved_until",
          "id", "id");

  private final NamedParameterJdbcOperations jdbc;

  public StaffAssignmentReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<StaffAssignmentRow> find(UUID assignmentId) {
    return list("id = :id", new MapSqlParameterSource("id", assignmentId), "").stream().findFirst();
  }

  @Override
  public Optional<StaffAssignmentRow> currentOf(UUID studentAccountId) {
    return list(
            "student_account_id = :student AND status = 'CHECKED_IN'",
            new MapSqlParameterSource("student", studentAccountId),
            "")
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F14-009 AC-S2-F14-009-02
  @Override
  public Page<StaffAssignmentRow> page(
      Set<UUID> roomIds, AssignmentStatus status, UUID studentAccountId, Pageable page) {
    MapSqlParameterSource params = new MapSqlParameterSource("rooms", roomIds);
    StringBuilder where = new StringBuilder("room_id IN (:rooms)");
    if (status != null) {
      where.append(" AND status = :status");
      params.addValue("status", status.name());
    }
    if (studentAccountId != null) {
      where.append(" AND student_account_id = :student");
      params.addValue("student", studentAccountId);
    }
    return page(roomIds, where.toString(), params, page);
  }

  // TRACE: US-S2-F14-005 AC-S2-F14-005-01
  @Override
  public Page<StaffAssignmentRow> noShows(Set<UUID> roomIds, Instant now, Pageable page) {
    return page(
        roomIds,
        "room_id IN (:rooms) AND status = 'ALLOCATED' AND reserved_until <= :now",
        new MapSqlParameterSource("rooms", roomIds).addValue("now", Timestamp.from(now)),
        page);
  }

  @Override
  public List<StaffAssignmentRow> allocated(Set<UUID> roomIds) {
    if (roomIds.isEmpty()) {
      return List.of();
    }
    return list(
        "room_id IN (:rooms) AND status = 'ALLOCATED'",
        new MapSqlParameterSource("rooms", roomIds),
        " ORDER BY start_date, id");
  }

  // TRACE: US-S2-F14-007 AC-S2-F14-007-03
  @Override
  public List<StaffAssignmentRow> overstaying(Set<UUID> roomIds, Instant now) {
    if (roomIds.isEmpty()) {
      return List.of();
    }
    return list(
        "room_id IN (:rooms) AND status = 'CHECKED_IN' AND reserved_until <= :now",
        new MapSqlParameterSource("rooms", roomIds).addValue("now", Timestamp.from(now)),
        " ORDER BY reserved_until, id");
  }

  @Override
  public Map<UUID, List<AllocationSkip>> skipsOf(Collection<UUID> assignmentIds) {
    Map<UUID, List<AllocationSkip>> skips = new HashMap<>();
    if (assignmentIds.isEmpty()) {
      return skips;
    }
    jdbc.query(
        "SELECT allocated_assignment_id, skipped_application_id, queue_position, reason_code"
            + " FROM allocation_skip WHERE allocated_assignment_id IN (:ids)"
            + " ORDER BY queue_position",
        new MapSqlParameterSource("ids", assignmentIds),
        (RowCallbackHandler)
            r ->
                skips
                    .computeIfAbsent(
                        r.getObject("allocated_assignment_id", UUID.class), k -> new ArrayList<>())
                    .add(
                        new AllocationSkip(
                            r.getObject("skipped_application_id", UUID.class),
                            r.getInt("queue_position"),
                            SkipReason.valueOf(r.getString("reason_code")))));
    return skips;
  }

  private Page<StaffAssignmentRow> page(
      Set<UUID> roomIds, String where, MapSqlParameterSource params, Pageable page) {
    if (roomIds.isEmpty()) {
      return new PageImpl<>(List.of(), page, 0);
    }
    Long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM room_assignment WHERE " + where, params, Long.class);
    params.addValue("limit", page.getPageSize()).addValue("offset", page.getOffset());
    List<StaffAssignmentRow> rows =
        list(where, params, orderBy(page.getSort()) + " LIMIT :limit OFFSET :offset");
    return new PageImpl<>(rows, page, total == null ? 0 : total);
  }

  private List<StaffAssignmentRow> list(String where, MapSqlParameterSource params, String suffix) {
    return jdbc.query(
        "SELECT * FROM room_assignment WHERE " + where + suffix, params, (r, n) -> row(r));
  }

  private static StaffAssignmentRow row(ResultSet r) throws SQLException {
    String endReason = r.getString("end_reason");
    String kind = r.getString("cancellation_kind");
    return new StaffAssignmentRow(
        new RoomAssignment(
            r.getObject("id", UUID.class),
            r.getObject("room_id", UUID.class),
            r.getObject("student_account_id", UUID.class),
            r.getObject("application_id", UUID.class),
            r.getObject("previous_assignment_id", UUID.class),
            r.getObject("stay_id", UUID.class),
            AssignmentStatus.valueOf(r.getString("status")),
            r.getObject("start_date", LocalDate.class),
            r.getObject("expected_end_date", LocalDate.class),
            new ReservationInterval(
                r.getTimestamp("effective_start_at").toInstant(), instant(r, "reserved_until")),
            instant(r, "checked_in_at"),
            instant(r, "checked_out_at"),
            endReason == null ? null : EndReason.valueOf(endReason),
            instant(r, "cancelled_at"),
            kind == null ? null : CancellationKind.valueOf(kind)),
        r.getLong("version"),
        r.getTimestamp("created_at").toInstant());
  }

  /** {@code ORDER BY} from whitelisted keys only, always ending with the unique id. */
  private static String orderBy(Sort sort) {
    List<String> terms = new ArrayList<>();
    boolean hasId = false;
    for (Sort.Order order : sort) {
      String column = SORT_COLUMNS.get(order.getProperty());
      if (column == null) {
        throw new IllegalArgumentException("Unsupported sort key " + order.getProperty());
      }
      hasId |= "id".equals(column);
      terms.add(column + (order.isDescending() ? " DESC" : " ASC"));
    }
    if (!hasId) {
      terms.add("id ASC");
    }
    return " ORDER BY " + String.join(", ", terms);
  }

  private static Instant instant(ResultSet r, String column) throws SQLException {
    Timestamp value = r.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }
}
