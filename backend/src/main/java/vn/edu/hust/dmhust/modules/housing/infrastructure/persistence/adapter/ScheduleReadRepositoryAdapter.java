package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RentHistoryRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeChangeRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ScheduleReadRepository;

@Repository
public class ScheduleReadRepositoryAdapter implements ScheduleReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public ScheduleReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<RentHistoryRow> rents(UUID roomTypeId) {
    return jdbc.query(
        "SELECT id, room_type_id, monthly_rent, effective_from, created_at"
            + " FROM room_type_rent_price WHERE room_type_id = :type ORDER BY effective_from",
        new MapSqlParameterSource("type", roomTypeId),
        (r, n) ->
            new RentHistoryRow(
                r.getObject("id", UUID.class),
                r.getObject("room_type_id", UUID.class),
                r.getLong("monthly_rent"),
                r.getObject("effective_from", LocalDate.class),
                r.getTimestamp("created_at").toInstant()));
  }

  @Override
  public List<RoomTypeChangeRow> types(UUID roomId) {
    return jdbc.query(
        "SELECT a.room_type_id, t.name, v.version_number, v.bed_capacity, a.effective_from"
            + " FROM room_type_association a JOIN room_type t ON t.id = a.room_type_id"
            + " JOIN room_type_capacity_version v ON v.id = a.capacity_version_id"
            + " WHERE a.room_id = :room ORDER BY a.effective_from",
        new MapSqlParameterSource("room", roomId),
        (r, n) ->
            new RoomTypeChangeRow(
                r.getObject("room_type_id", UUID.class),
                r.getString("name"),
                r.getInt("version_number"),
                r.getInt("bed_capacity"),
                r.getObject("effective_from", LocalDate.class)));
  }
}
