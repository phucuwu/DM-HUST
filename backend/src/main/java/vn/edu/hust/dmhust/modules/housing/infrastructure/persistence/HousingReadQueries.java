package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/** Derived read projections of research R9 and ERD v1 §8. */
@Component
public class HousingReadQueries
    implements vn.edu.hust.dmhust.modules.housing.application.port.read.HousingReadRepository {

  /** The current association of each room: the greatest {@code effective_from <= today}. */
  static final String CURRENT_ASSOCIATIONS =
      "SELECT DISTINCT ON (room_id) room_id, room_type_id, capacity_version_id"
          + " FROM room_type_association WHERE effective_from <= :today"
          + " ORDER BY room_id, effective_from DESC";

  private static final String CURRENT_RENT =
      "(SELECT p.monthly_rent FROM room_type_rent_price p WHERE p.room_type_id = t.id"
          + " AND p.effective_from <= :today ORDER BY p.effective_from DESC LIMIT 1)";

  private final NamedParameterJdbcTemplate jdbc;

  public HousingReadQueries(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** The room's current type, capacity and rent at {@code today}. */
  @Override
  public Optional<RoomTypeAt> roomTypeAt(UUID roomId, LocalDate today) {
    return jdbc
        .query(
            "SELECT t.id, t.name, v.version_number, v.bed_capacity, "
                + CURRENT_RENT
                + " AS monthly_rent FROM ("
                + CURRENT_ASSOCIATIONS
                + ") cur JOIN room_type t ON t.id = cur.room_type_id"
                + " JOIN room_type_capacity_version v ON v.id = cur.capacity_version_id"
                + " WHERE cur.room_id = :room",
            new MapSqlParameterSource("room", roomId).addValue("today", today),
            (rs, i) ->
                new RoomTypeAt(
                    rs.getObject(1, UUID.class),
                    rs.getString(2),
                    rs.getInt(3),
                    rs.getInt(4),
                    rs.getObject(5, Long.class)))
        .stream()
        .findFirst();
  }

  /** A type's latest capacity version and its rent at {@code today}. */
  @Override
  public Optional<TypeFigures> typeFigures(UUID roomTypeId, LocalDate today) {
    return jdbc
        .query(
            "SELECT v.version_number, v.bed_capacity, "
                + CURRENT_RENT
                + " AS monthly_rent,"
                + " (SELECT p.effective_from FROM room_type_rent_price p WHERE p.room_type_id ="
                + " t.id AND p.effective_from <= :today ORDER BY p.effective_from DESC LIMIT 1)"
                + " FROM room_type t JOIN room_type_capacity_version v ON v.room_type_id = t.id"
                + " WHERE t.id = :type ORDER BY v.version_number DESC LIMIT 1",
            new MapSqlParameterSource("type", roomTypeId).addValue("today", today),
            (rs, i) ->
                new TypeFigures(
                    rs.getInt(1),
                    rs.getInt(2),
                    rs.getObject(3, Long.class),
                    rs.getObject(4, LocalDate.class)))
        .stream()
        .findFirst();
  }

  /** The code of a building, deleted or not (rooms never belong to a deleted building). */
  @Override
  public Optional<String> buildingCode(UUID buildingId) {
    return jdbc
        .query(
            "SELECT code FROM building WHERE id = :building",
            new MapSqlParameterSource("building", buildingId),
            (rs, i) -> rs.getString(1))
        .stream()
        .findFirst();
  }
}
