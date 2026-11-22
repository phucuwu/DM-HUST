package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The guarding and derived reads of research R9 and ERD v1 §8. Every guard is called after the
 * operation's locks are held, so it sees the committed state (READ COMMITTED; ERD v1 §11).
 */
@Component
public class HousingReadQueries {

  /** A room's current type, capacity and rent (ERD v1 §8). */
  public record RoomTypeAt(
      UUID roomTypeId,
      String roomTypeName,
      int capacityVersion,
      int bedCapacity,
      Long monthlyRent) {}

  /** A type's latest capacity and its current rent. */
  public record TypeFigures(
      int capacityVersion, int bedCapacity, Long monthlyRent, LocalDate rentEffectiveFrom) {}

  /** The current association of each room: the greatest {@code effective_from <= today}. */
  private static final String CURRENT_ASSOCIATIONS =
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

  /** The highest floor a room of the building uses, compared as integers; 0 when none. */
  public long highestUsedFloor(UUID buildingId) {
    BigDecimal max =
        jdbc.queryForObject(
            "SELECT max(floor::numeric) FROM room WHERE building_id = :building",
            new MapSqlParameterSource("building", buildingId),
            BigDecimal.class);
    if (max == null) {
      return 0;
    }
    return max.min(BigDecimal.valueOf(Long.MAX_VALUE)).longValue();
  }

  public boolean buildingHasNonInactiveRoom(UUID buildingId) {
    return exists(
        "SELECT 1 FROM room WHERE building_id = :building AND status <> 'INACTIVE'",
        new MapSqlParameterSource("building", buildingId));
  }

  /** Rooms are never deleted, so this equals "the building ever had a room" (BQ-12). */
  public boolean buildingHasAnyRoom(UUID buildingId) {
    return exists(
        "SELECT 1 FROM room WHERE building_id = :building",
        new MapSqlParameterSource("building", buildingId));
  }

  public boolean buildingCodeTaken(String code, UUID exceptId) {
    return exists(
        "SELECT 1 FROM building WHERE lower(code) = lower(:code) AND is_deleted = false"
            + " AND id <> :except",
        new MapSqlParameterSource("code", code).addValue("except", exceptId));
  }

  public boolean roomTypeNameTaken(String name, UUID exceptId) {
    return exists(
        "SELECT 1 FROM room_type WHERE lower(name) = lower(:name) AND id <> :except",
        new MapSqlParameterSource("name", name).addValue("except", exceptId));
  }

  public boolean roomNumberTaken(UUID buildingId, String number, UUID exceptId) {
    return exists(
        "SELECT 1 FROM room WHERE building_id = :building AND lower(room_number) = lower(:number)"
            + " AND id <> :except",
        new MapSqlParameterSource("building", buildingId)
            .addValue("number", number)
            .addValue("except", exceptId));
  }

  /**
   * Whether a room's current association names the type, or any pending association (effective
   * after today) does (BR-RT-18; ERD v1 §8).
   */
  public boolean typeReferenced(UUID roomTypeId, LocalDate today) {
    MapSqlParameterSource params =
        new MapSqlParameterSource("type", roomTypeId).addValue("today", today);
    return exists(
            "SELECT 1 FROM (" + CURRENT_ASSOCIATIONS + ") cur WHERE cur.room_type_id = :type",
            params)
        || pendingIncoming(roomTypeId, today);
  }

  /** Whether an association effective after today targets the type (BR-RT-23). */
  public boolean pendingIncoming(UUID roomTypeId, LocalDate today) {
    return exists(
        "SELECT 1 FROM room_type_association WHERE room_type_id = :type AND effective_from > :today",
        new MapSqlParameterSource("type", roomTypeId).addValue("today", today));
  }

  /** The room's current type, capacity and rent at {@code today}. */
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
  public TypeFigures typeFigures(UUID roomTypeId, LocalDate today) {
    return jdbc.queryForObject(
        "SELECT v.version_number, v.bed_capacity, "
            + CURRENT_RENT
            + " AS monthly_rent,"
            + " (SELECT p.effective_from FROM room_type_rent_price p WHERE p.room_type_id = t.id"
            + " AND p.effective_from <= :today ORDER BY p.effective_from DESC LIMIT 1)"
            + " FROM room_type t JOIN room_type_capacity_version v ON v.room_type_id = t.id"
            + " WHERE t.id = :type ORDER BY v.version_number DESC LIMIT 1",
        new MapSqlParameterSource("type", roomTypeId).addValue("today", today),
        (rs, i) ->
            new TypeFigures(
                rs.getInt(1),
                rs.getInt(2),
                rs.getObject(3, Long.class),
                rs.getObject(4, LocalDate.class)));
  }

  /** The code of a building, deleted or not (rooms never belong to a deleted building). */
  public String buildingCode(UUID buildingId) {
    return jdbc.queryForObject(
        "SELECT code FROM building WHERE id = :building",
        new MapSqlParameterSource("building", buildingId),
        String.class);
  }

  private boolean exists(String sql, MapSqlParameterSource params) {
    Boolean found = jdbc.queryForObject("SELECT EXISTS (" + sql + ")", params, Boolean.class);
    return Boolean.TRUE.equals(found);
  }
}
