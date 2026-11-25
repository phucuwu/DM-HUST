package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.*;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.*;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.DirectoryViews.*;

@Repository
public class HousingDirectoryQueries implements HousingDirectoryRepository {
  private final NamedParameterJdbcTemplate jdbc;

  public HousingDirectoryQueries(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private static final String BUILDINGS =
      "SELECT b.id,b.code,b.address,b.floor_count,b.status,b.version FROM building b WHERE b.is_deleted=false";
  private static final String TYPES =
      """
      SELECT t.id,t.name,t.description,t.status,v.version_number AS capacity_version,v.bed_capacity,p.monthly_rent,p.effective_from AS rent_effective_from,t.version
      FROM room_type t
      JOIN LATERAL (SELECT * FROM room_type_capacity_version WHERE room_type_id=t.id ORDER BY version_number DESC LIMIT 1) v ON true
      LEFT JOIN LATERAL (SELECT * FROM room_type_rent_price WHERE room_type_id=t.id AND effective_from<=:today ORDER BY effective_from DESC LIMIT 1) p ON true
      WHERE true
      """;
  private static final String ROOMS =
      """
      SELECT r.id,r.building_id,b.code AS building_code,r.floor,r.room_number,r.status,t.id AS room_type_id,t.name AS room_type_name,v.version_number AS capacity_version,v.bed_capacity,p.monthly_rent,r.version
      FROM room r JOIN building b ON b.id=r.building_id AND b.is_deleted=false
      JOIN LATERAL (SELECT * FROM room_type_association WHERE room_id=r.id AND effective_from<=:today ORDER BY effective_from DESC LIMIT 1) a ON true
      JOIN room_type t ON t.id=a.room_type_id
      JOIN room_type_capacity_version v ON v.id=a.capacity_version_id
      LEFT JOIN LATERAL (SELECT * FROM room_type_rent_price WHERE room_type_id=t.id AND effective_from<=:today ORDER BY effective_from DESC LIMIT 1) p ON true
      WHERE true
      """;
  private static final RowMapper<BuildingView> BUILDING =
      (r, n) ->
          new BuildingView(
              r.getObject("id", UUID.class),
              r.getString("code"),
              r.getString("address"),
              r.getInt("floor_count"),
              RecordStatus.valueOf(r.getString("status")),
              r.getLong("version"));
  private static final RowMapper<RoomTypeView> TYPE =
      (r, n) ->
          new RoomTypeView(
              r.getObject("id", UUID.class),
              r.getString("name"),
              r.getString("description"),
              RecordStatus.valueOf(r.getString("status")),
              r.getInt("capacity_version"),
              r.getInt("bed_capacity"),
              r.getObject("monthly_rent", Long.class),
              r.getObject("rent_effective_from", LocalDate.class),
              r.getLong("version"));
  private static final RowMapper<RoomView> ROOM =
      (r, n) ->
          new RoomView(
              r.getObject("id", UUID.class),
              r.getObject("building_id", UUID.class),
              r.getString("building_code"),
              r.getString("floor"),
              r.getString("room_number"),
              RoomStatus.valueOf(r.getString("status")),
              r.getObject("room_type_id", UUID.class),
              r.getString("room_type_name"),
              r.getInt("capacity_version"),
              r.getInt("bed_capacity"),
              r.getObject("monthly_rent", Long.class),
              r.getLong("version"));

  public Slice<BuildingView> buildings(String status, Window page) {
    return page(
        BUILDINGS + (status == null ? "" : " AND b.status=:status"),
        new MapSqlParameterSource("status", status),
        page,
        BUILDING);
  }

  public Optional<BuildingView> building(UUID id) {
    return one(BUILDINGS + " AND b.id=:id", new MapSqlParameterSource("id", id), BUILDING);
  }

  public Slice<RoomTypeView> roomTypes(String status, LocalDate today, Window page) {
    return page(
        TYPES + (status == null ? "" : " AND t.status=:status"),
        new MapSqlParameterSource("status", status).addValue("today", today),
        page,
        TYPE);
  }

  public Optional<RoomTypeView> roomType(UUID id, LocalDate today) {
    return one(
        TYPES + " AND t.id=:id",
        new MapSqlParameterSource("id", id).addValue("today", today),
        TYPE);
  }

  public Slice<RoomView> rooms(
      UUID buildingId, String floor, String status, LocalDate today, Window page) {
    String sql =
        ROOMS
            + (buildingId == null ? "" : " AND r.building_id=:building")
            + (floor == null ? "" : " AND r.floor=:floor")
            + (status == null ? "" : " AND r.status=:status");
    return page(
        sql,
        new MapSqlParameterSource("building", buildingId)
            .addValue("floor", floor)
            .addValue("status", status)
            .addValue("today", today),
        page,
        ROOM);
  }

  public Optional<RoomView> room(UUID id, LocalDate today) {
    return one(
        ROOMS + " AND r.id=:id",
        new MapSqlParameterSource("id", id).addValue("today", today),
        ROOM);
  }

  private <T> Optional<T> one(String sql, MapSqlParameterSource params, RowMapper<T> mapper) {
    return jdbc.query(sql, params, mapper).stream().findFirst();
  }

  private <T> Slice<T> page(
      String sql, MapSqlParameterSource params, Window page, RowMapper<T> mapper) {
    long total =
        java.util.Objects.requireNonNull(
            jdbc.queryForObject("SELECT count(*) FROM (" + sql + ") directory", params, Long.class),
            "COUNT(*) must return a row");
    // Only the id sort is exposed by the HTTP contract; no caller string is inserted into SQL.
    String direction = page.descending() ? " DESC" : " ASC";
    var items =
        jdbc.query(
            "SELECT * FROM ("
                + sql
                + ") directory ORDER BY id"
                + direction
                + " LIMIT :limit OFFSET :offset",
            params.addValue("limit", page.size()).addValue("offset", page.offset()),
            mapper);
    return new Slice<>(items, total);
  }
}
