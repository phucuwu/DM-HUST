package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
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
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReviewItemRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceBlock;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceEvaluation;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;

/** The room of a clearance is the one its departure ended: the last room of the stay. */
@Repository
public class ClearanceReadRepositoryAdapter implements ClearanceReadRepository {

  private static final String DEPARTURE =
      " JOIN residency_event e ON e.id = c.departure_event_id"
          + " JOIN room_assignment a ON a.id = e.assignment_id";
  private static final String CLEARANCES = " FROM clearance c" + DEPARTURE + " WHERE ";
  private static final String ITEMS =
      " FROM clearance_review_item i JOIN clearance c ON c.id = i.clearance_id"
          + DEPARTURE
          + " WHERE ";

  private static final String CLEARANCE_COLUMNS =
      "SELECT c.*, " + blocks("c") + ", a.room_id, a.student_account_id";
  private static final String ITEM_COLUMNS =
      "SELECT i.*, " + blocks("i") + ", c.stay_id, a.room_id, a.student_account_id";

  private final NamedParameterJdbcOperations jdbc;

  public ClearanceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  private static String blocks(String table) {
    return "array(SELECT jsonb_array_elements_text(" + table + ".blocking_categories)) AS blocks";
  }

  @Override
  public Optional<ClearanceRow> find(UUID clearanceId) {
    return jdbc
        .query(
            CLEARANCE_COLUMNS + CLEARANCES + "c.id = :id",
            new MapSqlParameterSource("id", clearanceId),
            (r, n) -> clearance(r))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-05
  @Override
  public Page<ClearanceRow> page(Set<UUID> roomIds, Clearance.Status status, Pageable page) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String filter = "";
    if (status != null) {
      filter = " AND c.status = :status";
      params.addValue("status", status.name());
    }
    return page(
        CLEARANCE_COLUMNS,
        CLEARANCES,
        filter,
        "openedAt",
        "c.opened_at",
        "c.id",
        params,
        roomIds,
        page,
        (r, n) -> clearance(r));
  }

  @Override
  public Optional<ClearanceReviewItemRow> findItem(UUID reviewItemId) {
    return jdbc
        .query(
            ITEM_COLUMNS + ITEMS + "i.id = :id",
            new MapSqlParameterSource("id", reviewItemId),
            (r, n) -> item(r))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-07 AC-S2-F14-006-08
  @Override
  public Page<ClearanceReviewItemRow> openItems(Set<UUID> roomIds, Pageable page) {
    return page(
        ITEM_COLUMNS,
        ITEMS,
        " AND i.resolved_at IS NULL AND c.status = 'FINAL'",
        "raisedAt",
        "i.raised_at",
        "i.id",
        new MapSqlParameterSource(),
        roomIds,
        page,
        (r, n) -> item(r));
  }

  private <T> Page<T> page(
      String columns,
      String from,
      String filter,
      String sortKey,
      String sortColumn,
      String idColumn,
      MapSqlParameterSource params,
      Set<UUID> roomIds,
      Pageable page,
      RowMapper<T> mapper) {
    if (roomIds.isEmpty()) {
      return new PageImpl<>(List.of(), page, 0);
    }
    String where = from + "a.room_id IN (:rooms)" + filter;
    params.addValue("rooms", roomIds);
    Long total = jdbc.queryForObject("SELECT count(*)" + where, params, Long.class);
    Sort.Order order = page.getSort().getOrderFor(sortKey);
    String direction = order != null && order.isDescending() ? " DESC, " : " ASC, ";
    params.addValue("limit", page.getPageSize()).addValue("offset", page.getOffset());
    List<T> rows =
        jdbc.query(
            columns
                + where
                + " ORDER BY "
                + sortColumn
                + direction
                + idColumn
                + " ASC LIMIT :limit OFFSET :offset",
            params,
            mapper);
    return new PageImpl<>(rows, page, total == null ? 0 : total);
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-03
  @Override
  public Instant startOf(UUID stayId) {
    // The same rows as the residency facts of C-09: a reversed move is not part of the stay.
    Timestamp start =
        jdbc.queryForObject(
            "SELECT min(least(effective_start_at, checked_in_at)) FROM room_assignment"
                + " WHERE stay_id = :stay AND status IN ('CHECKED_IN', 'CHECKED_OUT')",
            new MapSqlParameterSource("stay", stayId),
            Timestamp.class);
    return Objects.requireNonNull(start, "a stay has an arrival").toInstant();
  }

  @Override
  public List<UUID> staysWithClearanceOf(UUID studentAccountId) {
    return jdbc.queryForList(
        "SELECT s.id FROM residency_stay s JOIN clearance c ON c.stay_id = s.id"
            + " WHERE s.student_account_id = :student AND c.status <> 'VOID' ORDER BY s.id",
        new MapSqlParameterSource("student", studentAccountId),
        UUID.class);
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-04
  @Override
  public Set<UUID> studentsWithClearance(Set<UUID> studentAccountIds) {
    return Set.copyOf(
        jdbc.queryForList(
            "SELECT DISTINCT s.student_account_id FROM residency_stay s"
                + " JOIN clearance c ON c.stay_id = s.id"
                + " WHERE s.student_account_id = ANY(:students) AND c.status <> 'VOID'",
            new MapSqlParameterSource("students", studentAccountIds.toArray(UUID[]::new)),
            UUID.class));
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-03
  @Override
  public List<UUID> studentsToEvaluate(Instant before, int limit) {
    return jdbc.queryForList(
        "SELECT s.student_account_id FROM clearance c JOIN residency_stay s ON s.id = c.stay_id"
            + " WHERE c.status = 'PENDING' AND (c.evaluated_at IS NULL OR c.evaluated_at < :before)"
            + " GROUP BY s.student_account_id"
            + " ORDER BY min(COALESCE(c.evaluated_at, '-infinity')), s.student_account_id"
            + " LIMIT greatest(:limit, (SELECT count(*) FROM clearance"
            + " WHERE status = 'PENDING' AND evaluated_at IS NULL))",
        new MapSqlParameterSource("before", Timestamp.from(before)).addValue("limit", limit),
        UUID.class);
  }

  // TRACE: US-S2-F14-009 AC-S2-F14-009-06 BR-AUTH-04
  @Override
  public Map<UUID, UUID> roomsOf(Collection<UUID> clearanceIds) {
    Map<UUID, UUID> rooms = new HashMap<>();
    if (!clearanceIds.isEmpty()) {
      jdbc.query(
          "SELECT c.id, a.room_id" + CLEARANCES + "c.id IN (:ids)",
          new MapSqlParameterSource("ids", clearanceIds),
          (RowCallbackHandler)
              r -> rooms.put(r.getObject("id", UUID.class), r.getObject("room_id", UUID.class)));
    }
    return rooms;
  }

  private static ClearanceRow clearance(ResultSet r) throws SQLException {
    Instant evaluatedAt = instant(r, "evaluated_at");
    ClearanceEvaluation evaluation =
        evaluatedAt == null
            ? null
            : new ClearanceEvaluation(
                evaluatedAt,
                instant(r, "finance_reference_at"),
                r.getLong("finance_ledger_revision"),
                r.getLong("finance_student_revision"),
                blocksOf(r));
    return new ClearanceRow(
        new Clearance(
            r.getObject("id", UUID.class),
            r.getObject("stay_id", UUID.class),
            r.getObject("departure_event_id", UUID.class),
            Clearance.Status.valueOf(r.getString("status")),
            instant(r, "opened_at"),
            evaluation,
            instant(r, "finalized_at"),
            instant(r, "voided_at"),
            r.getString("void_reason")),
        r.getObject("room_id", UUID.class),
        r.getObject("student_account_id", UUID.class));
  }

  private static ClearanceReviewItemRow item(ResultSet r) throws SQLException {
    return new ClearanceReviewItemRow(
        new ClearanceReviewItem(
            r.getObject("id", UUID.class),
            r.getObject("clearance_id", UUID.class),
            instant(r, "raised_at"),
            r.getObject("finance_event_id", UUID.class),
            blocksOf(r),
            instant(r, "resolved_at"),
            r.getObject("resolved_by", UUID.class),
            r.getString("resolution_note")),
        r.getObject("stay_id", UUID.class),
        r.getObject("room_id", UUID.class),
        r.getObject("student_account_id", UUID.class));
  }

  private static List<ClearanceBlock> blocksOf(ResultSet r) throws SQLException {
    String[] names = (String[]) r.getArray("blocks").getArray();
    return Arrays.stream(names).map(ClearanceBlock::valueOf).toList();
  }

  private static Instant instant(ResultSet r, String column) throws SQLException {
    Timestamp value = r.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }
}
