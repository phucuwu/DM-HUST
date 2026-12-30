package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomInventoryReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.InventoryRoom;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.RoomBeds;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.RoomRent;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.Selection;

@Repository
public class RoomInventoryReadRepositoryAdapter implements RoomInventoryReadRepository {

  /** The selected rooms; the floor is text of digits, no higher than the building's count. */
  private static final String SELECTED =
      "WITH selected AS (SELECT r.id, b.code AS building, CAST(r.floor AS integer) AS floor,"
          + " r.room_number, r.status FROM room r"
          + " JOIN building b ON b.id = r.building_id AND b.is_deleted = false"
          + " WHERE (CAST(:code AS text) IS NULL OR b.code = :code)"
          + " AND (:campus OR b.id IN (:buildings)))";

  private static final String ROOMS =
      SELECTED
          + ", associations AS ("
          + HousingQuerySupport.CURRENT_ASSOCIATIONS
          + ") SELECT s.*, t.name AS type_name, t.status AS type_status, v.bed_capacity"
          + " FROM selected s LEFT JOIN associations a ON a.room_id = s.id"
          + " LEFT JOIN room_type t ON t.id = a.room_type_id"
          + " LEFT JOIN room_type_capacity_version v ON v.id = a.capacity_version_id"
          + " WHERE CAST(:status AS text) IS NULL OR s.status = :status"
          + " ORDER BY s.building, s.floor, s.room_number, s.id";

  private static final String BEDS =
      SELECTED
          + " SELECT s.*, t.name AS type_name, a.effective_from, v.bed_capacity FROM selected s"
          + " JOIN room_type_association a ON a.room_id = s.id"
          + " JOIN room_type t ON t.id = a.room_type_id"
          + " JOIN room_type_capacity_version v ON v.id = a.capacity_version_id"
          + " ORDER BY s.building, s.floor, s.room_number, s.id, a.effective_from";

  /**
   * A rent applies to a room where the period of its type overlaps the period of that type's rent.
   * An association that only changes the capacity version continues the same type period.
   */
  private static final String RENTS =
      SELECTED
          + ", marked AS (SELECT a.room_id, a.room_type_id, a.effective_from,"
          + " lag(a.room_type_id) OVER (PARTITION BY a.room_id ORDER BY a.effective_from) AS before"
          + " FROM room_type_association a JOIN selected s ON s.id = a.room_id),"
          + " types AS (SELECT room_id, room_type_id, effective_from,"
          + " lead(effective_from) OVER (PARTITION BY room_id ORDER BY effective_from) AS until"
          + " FROM marked WHERE before IS DISTINCT FROM room_type_id),"
          + " prices AS (SELECT room_type_id, monthly_rent, effective_from,"
          + " lead(effective_from) OVER (PARTITION BY room_type_id ORDER BY effective_from) AS until"
          + " FROM room_type_rent_price)"
          + " SELECT s.*, t.name AS type_name, p.monthly_rent,"
          + " greatest(y.effective_from, p.effective_from) AS effective_from"
          + " FROM selected s JOIN types y ON y.room_id = s.id"
          + " JOIN room_type t ON t.id = y.room_type_id"
          + " JOIN prices p ON p.room_type_id = y.room_type_id"
          + " AND (y.until IS NULL OR p.effective_from < y.until)"
          + " AND (p.until IS NULL OR y.effective_from < p.until)"
          + " ORDER BY s.building, s.floor, s.room_number, s.id, effective_from";

  private final NamedParameterJdbcOperations jdbc;

  public RoomInventoryReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<InventoryRoom> rooms(Selection selection, String roomStatus, LocalDate day) {
    return jdbc.query(
        ROOMS,
        params(selection).addValue("status", roomStatus).addValue("today", day),
        (r, n) ->
            new InventoryRoom(
                r.getObject("id", UUID.class),
                r.getString("building"),
                r.getInt("floor"),
                r.getString("room_number"),
                r.getString("status"),
                r.getString("type_name"),
                r.getString("type_status"),
                r.getObject("bed_capacity", Integer.class)));
  }

  @Override
  public List<RoomRent> rents(Selection selection) {
    return jdbc.query(
        RENTS,
        params(selection),
        (r, n) ->
            new RoomRent(
                r.getString("building"),
                r.getInt("floor"),
                r.getString("room_number"),
                r.getString("type_name"),
                effectiveFrom(r),
                r.getLong("monthly_rent")));
  }

  @Override
  public List<RoomBeds> beds(Selection selection) {
    return jdbc.query(
        BEDS,
        params(selection),
        (r, n) ->
            new RoomBeds(
                r.getString("building"),
                r.getInt("floor"),
                r.getString("room_number"),
                r.getString("type_name"),
                effectiveFrom(r),
                r.getInt("bed_capacity")));
  }

  private static MapSqlParameterSource params(Selection selection) {
    // The list is ignored for the campus; an IN list may not be empty.
    return new MapSqlParameterSource("code", selection.buildingCode())
        .addValue("campus", selection.buildings().isEmpty())
        .addValue(
            "buildings", selection.buildings().map(List::copyOf).orElse(List.of(new UUID(0, 0))));
  }

  private static LocalDate effectiveFrom(ResultSet row) throws SQLException {
    return row.getObject("effective_from", LocalDate.class);
  }
}
