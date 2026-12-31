package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeAtRow;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

@Repository
public class RoomReadRepositoryAdapter implements RoomReadRepository {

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

  // Non-null foreign keys guarantee the type and capacity joins. Rent is optional.
  // Any effective association suffices, even when the room has several past versions.
  private static final String ROOM_COUNT =
      """
      SELECT count(*)
      FROM room r JOIN building b ON b.id=r.building_id AND b.is_deleted=false
      JOIN LATERAL (
        SELECT 1 FROM room_type_association
        WHERE room_id=r.id AND effective_from<=:today
        ORDER BY effective_from DESC
        LIMIT 1
      ) a ON true
      WHERE true
      """;

  private static final RowMapper<RoomRow> ROOM =
      (r, n) ->
          new RoomRow(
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

  private final NamedParameterJdbcTemplate jdbc;

  public RoomReadRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public ReadSlice<RoomRow> rooms(
      UUID buildingId, String floor, String status, LocalDate today, ReadWindow page) {
    String filters =
        (buildingId == null ? "" : " AND r.building_id=:building")
            + (floor == null ? "" : " AND r.floor=:floor")
            + (status == null ? "" : " AND r.status=:status");
    return HousingQuerySupport.page(
        jdbc,
        ROOMS + filters,
        ROOM_COUNT + filters,
        new MapSqlParameterSource("building", buildingId)
            .addValue("floor", floor)
            .addValue("status", status)
            .addValue("today", today),
        page,
        ROOM);
  }

  @Override
  public Optional<RoomRow> room(UUID id, LocalDate today) {
    return HousingQuerySupport.one(
        jdbc,
        ROOMS + " AND r.id=:id",
        new MapSqlParameterSource("id", id).addValue("today", today),
        ROOM);
  }

  /** The room's current type, capacity and rent at {@code today}. */
  @Override
  public Optional<RoomTypeAtRow> roomTypeAt(UUID roomId, LocalDate today) {
    return jdbc
        .query(
            "SELECT t.id, t.name, v.version_number, v.bed_capacity, "
                + HousingQuerySupport.CURRENT_RENT
                + " AS monthly_rent FROM ("
                + HousingQuerySupport.CURRENT_ASSOCIATIONS
                + ") cur JOIN room_type t ON t.id = cur.room_type_id"
                + " JOIN room_type_capacity_version v ON v.id = cur.capacity_version_id"
                + " WHERE cur.room_id = :room",
            new MapSqlParameterSource("room", roomId).addValue("today", today),
            (rs, i) ->
                new RoomTypeAtRow(
                    rs.getObject(1, UUID.class),
                    rs.getString(2),
                    rs.getInt(3),
                    rs.getInt(4),
                    rs.getObject(5, Long.class)))
        .stream()
        .findFirst();
  }

  /** One query, no {@code FOR} clause: labels never lock (contract C-17). */
  @Override
  public List<RoomDirectoryQuery.RoomLabel> labels(Collection<UUID> roomIds) {
    if (roomIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT r.id, r.building_id, b.code, r.floor, r.room_number, r.status"
            + " FROM room r JOIN building b ON b.id = r.building_id WHERE r.id IN (:ids)",
        new MapSqlParameterSource("ids", roomIds),
        (r, n) ->
            new RoomDirectoryQuery.RoomLabel(
                r.getObject("id", UUID.class),
                r.getObject("building_id", UUID.class),
                r.getString("code"),
                r.getString("floor"),
                r.getString("room_number"),
                r.getString("status")));
  }

  @Override
  public Set<UUID> roomIdsIn(Collection<UUID> buildingIds) {
    return Set.copyOf(
        jdbc.queryForList(
            "SELECT id FROM room WHERE building_id IN (:buildings)",
            new MapSqlParameterSource("buildings", buildingIds),
            UUID.class));
  }
}
