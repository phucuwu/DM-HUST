package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomStayReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.contract.ResidencyOccupancyQuery.RoomStay;

@Repository
public class RoomStayReadRepositoryAdapter implements RoomStayReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public RoomStayReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S1-F05-001 AC-S1-F05-001-01 BR-RM-40 BR-RM-52 BR-RM-56
  @Override
  public Map<UUID, List<RoomStay>> staysAt(Set<UUID> roomIds, Instant at) {
    Map<UUID, List<RoomStay>> stays = new HashMap<>();
    // A resident may arrive before the first reserved day, hence the arrival beside the start.
    jdbc.query(
        "SELECT room_id, effective_start_at, expected_end_date, checked_in_at, checked_out_at,"
            + " cancelled_at FROM room_assignment"
            + " WHERE room_id IN (:rooms) AND status <> 'REVERSED'"
            + " AND (effective_start_at <= :at OR checked_in_at <= :at)"
            + " AND (checked_out_at IS NULL OR checked_out_at > :at)"
            + " AND (cancelled_at IS NULL OR cancelled_at > :at) ORDER BY id",
        new MapSqlParameterSource("rooms", roomIds).addValue("at", Timestamp.from(at)),
        (RowCallbackHandler)
            r ->
                stays
                    .computeIfAbsent(r.getObject("room_id", UUID.class), id -> new ArrayList<>())
                    .add(
                        new RoomStay(
                            instant(r, "effective_start_at"),
                            r.getObject("expected_end_date", LocalDate.class),
                            instant(r, "checked_in_at"),
                            instant(r, "checked_out_at"),
                            instant(r, "cancelled_at"))));
    return stays;
  }

  private static Instant instant(ResultSet row, String column) throws SQLException {
    Timestamp value = row.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }
}
