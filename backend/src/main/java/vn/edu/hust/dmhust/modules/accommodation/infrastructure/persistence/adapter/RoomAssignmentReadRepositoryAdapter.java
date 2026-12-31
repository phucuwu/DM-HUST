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
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.OwnAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.RoomAssignmentJpaRepository;

@Repository
public class RoomAssignmentReadRepositoryAdapter implements RoomAssignmentReadRepository {

  /** The sort keys a student may use, and their columns. */
  static final Map<String, String> SORT_COLUMNS =
      Map.of("startDate", "start_date", "createdAt", "created_at", "id", "id");

  private static final String OWN =
      "SELECT id, room_id, status, start_date, expected_end_date, checked_in_at, checked_out_at,"
          + " cancelled_at FROM room_assignment WHERE student_account_id = :student";

  private static final RowMapper<OwnAssignmentRow> ROW =
      (r, n) ->
          new OwnAssignmentRow(
              r.getObject("id", UUID.class),
              r.getObject("room_id", UUID.class),
              AssignmentStatus.valueOf(r.getString("status")),
              r.getObject("start_date", LocalDate.class),
              r.getObject("expected_end_date", LocalDate.class),
              instant(r.getTimestamp("checked_in_at")),
              instant(r.getTimestamp("checked_out_at")),
              instant(r.getTimestamp("cancelled_at")));

  private final RoomAssignmentJpaRepository jpa;
  private final NamedParameterJdbcOperations jdbc;

  public RoomAssignmentReadRepositoryAdapter(
      RoomAssignmentJpaRepository jpa, NamedParameterJdbcOperations jdbc) {
    this.jpa = jpa;
    this.jdbc = jdbc;
  }

  @Override
  public boolean blocksInactive(UUID roomId, LocalDate today) {
    return jpa.blocksInactive(roomId, today);
  }

  @Override
  public boolean overlapsStay(UUID studentAccountId, Instant from, Instant until) {
    return jpa.overlapsStay(studentAccountId, from, until);
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-07 AC-S2-F14-001-11
  @Override
  public List<RoomReservation> reservationsOf(UUID roomId, Instant from) {
    return jdbc.query(
        "SELECT student_account_id, status, effective_start_at, reserved_until"
            + " FROM room_assignment WHERE room_id = :room"
            + " AND (status = 'CHECKED_IN' OR (status = 'ALLOCATED'"
            + " AND (reserved_until IS NULL OR reserved_until > :from)))",
        new MapSqlParameterSource("room", roomId).addValue("from", Timestamp.from(from)),
        (r, n) ->
            new RoomReservation(
                r.getObject("student_account_id", UUID.class),
                AssignmentStatus.valueOf(r.getString("status")),
                interval(r)));
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-02 AC-S2-F14-001-09
  @Override
  public Map<UUID, List<ReservationInterval>> reservedBy(Collection<UUID> studentAccountIds) {
    Map<UUID, List<ReservationInterval>> reserved = new HashMap<>();
    if (studentAccountIds.isEmpty()) {
      return reserved;
    }
    jdbc.query(
        "SELECT student_account_id, effective_start_at, reserved_until FROM room_assignment"
            + " WHERE student_account_id IN (:students)"
            + " AND status NOT IN ('CANCELLED', 'REVERSED')",
        new MapSqlParameterSource("students", studentAccountIds),
        (RowCallbackHandler)
            r ->
                reserved
                    .computeIfAbsent(
                        r.getObject("student_account_id", UUID.class), id -> new ArrayList<>())
                    .add(interval(r)));
    return reserved;
  }

  private static ReservationInterval interval(ResultSet r) throws SQLException {
    return new ReservationInterval(
        instant(r.getTimestamp("effective_start_at")), instant(r.getTimestamp("reserved_until")));
  }

  // TRACE: US-S2-F14-008 AC-S2-F14-008-03 BR-RM-40
  @Override
  public Optional<UUID> currentRoomOf(UUID studentAccountId, LocalDate today) {
    // An overstaying resident may already hold the next room: they are still in the first one.
    return jdbc
        .query(
            "SELECT room_id FROM room_assignment WHERE student_account_id = :student"
                + " AND (status = 'CHECKED_IN' OR (status = 'ALLOCATED' AND start_date <= :today"
                + " AND (expected_end_date IS NULL OR expected_end_date >= :today)))"
                + " ORDER BY (status = 'CHECKED_IN') DESC, start_date DESC, id LIMIT 1",
            new MapSqlParameterSource("student", studentAccountId).addValue("today", today),
            (r, n) -> r.getObject("room_id", UUID.class))
        .stream()
        .findFirst();
  }

  @Override
  public Optional<OwnAssignmentRow> findOwn(UUID assignmentId, UUID studentAccountId) {
    return jdbc
        .query(
            OWN + " AND id = :id",
            new MapSqlParameterSource("student", studentAccountId).addValue("id", assignmentId),
            ROW)
        .stream()
        .findFirst();
  }

  @Override
  public Optional<OwnAssignmentRow> findOwnByEvent(UUID eventId, UUID studentAccountId) {
    return jdbc
        .query(
            OWN + " AND id = (SELECT assignment_id FROM residency_event WHERE id = :event)",
            new MapSqlParameterSource("student", studentAccountId).addValue("event", eventId),
            ROW)
        .stream()
        .findFirst();
  }

  @Override
  public Page<OwnAssignmentRow> pageOwn(UUID studentAccountId, Pageable page) {
    MapSqlParameterSource params =
        new MapSqlParameterSource("student", studentAccountId)
            .addValue("limit", page.getPageSize())
            .addValue("offset", page.getOffset());
    Long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM room_assignment WHERE student_account_id = :student",
            params,
            Long.class);
    List<OwnAssignmentRow> rows =
        jdbc.query(OWN + orderBy(page.getSort()) + " LIMIT :limit OFFSET :offset", params, ROW);
    return new PageImpl<>(rows, page, total == null ? 0 : total);
  }

  // TRACE: US-S2-F17-008 US-S2-F17-005 AC-S2-F17-008-04 AC-S2-F17-005-03
  @Override
  public Map<UUID, UUID> roomsOf(Collection<UUID> assignmentIds) {
    return rooms("SELECT id, room_id FROM room_assignment WHERE id IN (:ids)", assignmentIds);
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

  /** {@code ORDER BY} from whitelisted keys only, always ending with the unique id. */
  static String orderBy(Sort sort) {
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

  private static Instant instant(Timestamp value) {
    return value == null ? null : value.toInstant();
  }
}
