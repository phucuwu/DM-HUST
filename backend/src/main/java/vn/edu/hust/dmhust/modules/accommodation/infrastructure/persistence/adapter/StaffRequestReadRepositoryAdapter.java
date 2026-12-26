package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;

@Repository
public class StaffRequestReadRepositoryAdapter implements StaffRequestReadRepository {

  private static final String FROM =
      " FROM cancellation_request c JOIN room_assignment a ON a.id = c.assignment_id WHERE ";

  private static final String COLUMNS =
      "SELECT c.*, a.room_id, a.student_account_id, a.start_date, a.expected_end_date";

  private final NamedParameterJdbcOperations jdbc;

  public StaffRequestReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<StaffRequestRow> find(UUID requestId) {
    return list("c.id = :id", new MapSqlParameterSource("id", requestId)).stream().findFirst();
  }

  // TRACE: US-S2-F14-004 AC-S2-F14-004-04
  @Override
  public Page<StaffRequestRow> page(
      Set<UUID> roomIds, CancellationRequestStatus status, Pageable page) {
    if (roomIds.isEmpty()) {
      return new PageImpl<>(List.of(), page, 0);
    }
    MapSqlParameterSource params = new MapSqlParameterSource("rooms", roomIds);
    String where = "a.room_id IN (:rooms)";
    if (status != null) {
      where += " AND c.status = :status";
      params.addValue("status", status.name());
    }
    Long total = jdbc.queryForObject("SELECT count(*)" + FROM + where, params, Long.class);
    Sort.Order order = page.getSort().getOrderFor("submittedAt");
    String direction = order != null && order.isDescending() ? "DESC" : "ASC";
    params.addValue("limit", page.getPageSize()).addValue("offset", page.getOffset());
    List<StaffRequestRow> rows =
        list(
            where
                + " ORDER BY c.submitted_at "
                + direction
                + ", c.id ASC LIMIT :limit OFFSET :offset",
            params);
    return new PageImpl<>(rows, page, total == null ? 0 : total);
  }

  @Override
  public List<StaffRequestRow> ofAssignment(UUID assignmentId) {
    return list(
        "c.assignment_id = :assignment ORDER BY c.submitted_at DESC, c.id ASC",
        new MapSqlParameterSource("assignment", assignmentId));
  }

  private List<StaffRequestRow> list(String whereAndSuffix, MapSqlParameterSource params) {
    return jdbc.query(COLUMNS + FROM + whereAndSuffix, params, (r, n) -> row(r));
  }

  private static StaffRequestRow row(ResultSet r) throws SQLException {
    return new StaffRequestRow(
        new CancellationRequest(
            r.getObject("id", UUID.class),
            r.getObject("assignment_id", UUID.class),
            r.getString("reason"),
            CancellationRequestStatus.valueOf(r.getString("status")),
            instant(r, "submitted_at"),
            instant(r, "withdrawn_at"),
            instant(r, "decided_at"),
            r.getObject("decided_by", UUID.class),
            r.getString("decision_reason")),
        r.getObject("room_id", UUID.class),
        r.getObject("student_account_id", UUID.class),
        r.getObject("start_date", LocalDate.class),
        r.getObject("expected_end_date", LocalDate.class));
  }

  private static Instant instant(ResultSet r, String column) throws SQLException {
    Timestamp value = r.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }
}
