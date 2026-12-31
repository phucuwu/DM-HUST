package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomCapacityReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomCapacityRow;

/** JDBC adapter of contract C-06. The {@code ORDER BY} of each lock query is its lock order. */
@Repository
public class RoomCapacityReadRepositoryAdapter implements RoomCapacityReadRepository {

  /** The associations in effect on {@code :first} or starting by {@code :last}. */
  private static final String ASSOCIATIONS =
      "SELECT r.id, r.building_id, r.status, t.id AS type_id, t.status AS type_status,"
          + " v.bed_capacity, a.effective_from FROM room r"
          + " LEFT JOIN room_type_association a ON a.room_id = r.id AND a.effective_from <= :last"
          + " AND a.effective_from >= COALESCE((SELECT max(p.effective_from)"
          + " FROM room_type_association p WHERE p.room_id = r.id"
          + " AND p.effective_from <= :first), a.effective_from)"
          + " LEFT JOIN room_type t ON t.id = a.room_type_id"
          + " LEFT JOIN room_type_capacity_version v ON v.id = a.capacity_version_id"
          + " WHERE r.id IN (:rooms) ORDER BY r.id, a.effective_from";

  private final NamedParameterJdbcOperations jdbc;

  public RoomCapacityReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void lockBuildingsOf(Collection<UUID> roomIds) {
    lock(
        "SELECT id FROM building WHERE id IN (SELECT building_id FROM room WHERE id IN (:ids))"
            + " ORDER BY id FOR SHARE",
        roomIds);
  }

  @Override
  public void lockTypes(Collection<UUID> roomTypeIds) {
    lock("SELECT id FROM room_type WHERE id IN (:ids) ORDER BY id FOR SHARE", roomTypeIds);
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-06 AC-S2-F14-001-07 AC-S2-F14-001-08
  @Override
  public void lockRooms(Collection<UUID> roomIds) {
    // Not FOR UPDATE: that also blocks the foreign key check of an invoice line. Billing holds the
    // student's guard while it writes the line, and a check-in holds the room while it waits for
    // that guard, so the two would deadlock.
    lock("SELECT id FROM room WHERE id IN (:ids) ORDER BY id FOR NO KEY UPDATE", roomIds);
  }

  private void lock(String sql, Collection<UUID> ids) {
    if (!ids.isEmpty()) {
      jdbc.queryForList(sql, new MapSqlParameterSource("ids", ids), UUID.class);
    }
  }

  @Override
  public List<RoomCapacityRow> associations(
      Collection<UUID> roomIds, LocalDate first, LocalDate last) {
    if (roomIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        ASSOCIATIONS,
        new MapSqlParameterSource("rooms", roomIds).addValue("first", first).addValue("last", last),
        (r, n) ->
            new RoomCapacityRow(
                r.getObject("id", UUID.class),
                r.getObject("building_id", UUID.class),
                r.getString("status"),
                r.getObject("type_id", UUID.class),
                r.getString("type_status"),
                r.getObject("bed_capacity", Integer.class),
                r.getObject("effective_from", LocalDate.class)));
  }
}
