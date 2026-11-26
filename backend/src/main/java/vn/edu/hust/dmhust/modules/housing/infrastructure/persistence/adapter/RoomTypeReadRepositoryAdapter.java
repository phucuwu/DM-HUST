package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeFiguresRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeRow;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

@Repository
public class RoomTypeReadRepositoryAdapter implements RoomTypeReadRepository {

  private static final String TYPES =
      """
      SELECT t.id,t.name,t.description,t.status,v.version_number AS capacity_version,v.bed_capacity,p.monthly_rent,p.effective_from AS rent_effective_from,t.version
      FROM room_type t
      JOIN LATERAL (SELECT * FROM room_type_capacity_version WHERE room_type_id=t.id ORDER BY version_number DESC LIMIT 1) v ON true
      LEFT JOIN LATERAL (SELECT * FROM room_type_rent_price WHERE room_type_id=t.id AND effective_from<=:today ORDER BY effective_from DESC LIMIT 1) p ON true
      WHERE true
      """;

  private static final RowMapper<RoomTypeRow> TYPE =
      (r, n) ->
          new RoomTypeRow(
              r.getObject("id", UUID.class),
              r.getString("name"),
              r.getString("description"),
              RecordStatus.valueOf(r.getString("status")),
              r.getInt("capacity_version"),
              r.getInt("bed_capacity"),
              r.getObject("monthly_rent", Long.class),
              r.getObject("rent_effective_from", LocalDate.class),
              r.getLong("version"));

  private final NamedParameterJdbcTemplate jdbc;

  public RoomTypeReadRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public ReadSlice<RoomTypeRow> roomTypes(String status, LocalDate today, ReadWindow page) {
    return HousingQuerySupport.page(
        jdbc,
        TYPES + (status == null ? "" : " AND t.status=:status"),
        new MapSqlParameterSource("status", status).addValue("today", today),
        page,
        TYPE);
  }

  @Override
  public Optional<RoomTypeRow> roomType(UUID id, LocalDate today) {
    return HousingQuerySupport.one(
        jdbc,
        TYPES + " AND t.id=:id",
        new MapSqlParameterSource("id", id).addValue("today", today),
        TYPE);
  }

  /** A type's latest capacity version and its rent at {@code today}. */
  @Override
  public Optional<RoomTypeFiguresRow> typeFigures(UUID roomTypeId, LocalDate today) {
    return jdbc
        .query(
            "SELECT v.version_number, v.bed_capacity, "
                + HousingQuerySupport.CURRENT_RENT
                + " AS monthly_rent,"
                + " (SELECT p.effective_from FROM room_type_rent_price p WHERE p.room_type_id ="
                + " t.id AND p.effective_from <= :today ORDER BY p.effective_from DESC LIMIT 1)"
                + " FROM room_type t JOIN room_type_capacity_version v ON v.room_type_id = t.id"
                + " WHERE t.id = :type ORDER BY v.version_number DESC LIMIT 1",
            new MapSqlParameterSource("type", roomTypeId).addValue("today", today),
            (rs, i) ->
                new RoomTypeFiguresRow(
                    rs.getInt(1),
                    rs.getInt(2),
                    rs.getObject(3, Long.class),
                    rs.getObject(4, LocalDate.class)))
        .stream()
        .findFirst();
  }
}
