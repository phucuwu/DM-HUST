package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RentHistoryRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomRentHistoryReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeHistoryRow;

/** JDBC adapter of the FC-6 history reads. Plain {@code SELECT}s: no lock is taken. */
@Repository
public class RoomRentHistoryReadRepositoryAdapter implements RoomRentHistoryReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public RoomRentHistoryReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Set<UUID> existingRooms(Collection<UUID> roomIds) {
    if (roomIds.isEmpty()) {
      return Set.of();
    }
    return new HashSet<>(
        jdbc.queryForList(
            "SELECT id FROM room WHERE id IN (:ids)",
            new MapSqlParameterSource("ids", roomIds),
            UUID.class));
  }

  @Override
  public List<RoomTypeHistoryRow> associations(Collection<UUID> roomIds) {
    if (roomIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT id, room_id, room_type_id, effective_from, created_at FROM room_type_association"
            + " WHERE room_id IN (:ids) ORDER BY room_id, effective_from",
        new MapSqlParameterSource("ids", roomIds),
        (r, n) ->
            new RoomTypeHistoryRow(
                r.getObject("id", UUID.class),
                r.getObject("room_id", UUID.class),
                r.getObject("room_type_id", UUID.class),
                r.getObject("effective_from", LocalDate.class),
                instant(r.getObject("created_at", OffsetDateTime.class))));
  }

  @Override
  public List<RentHistoryRow> rentPrices(Collection<UUID> roomTypeIds) {
    if (roomTypeIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT id, room_type_id, monthly_rent, effective_from, created_at FROM room_type_rent_price"
            + " WHERE room_type_id IN (:ids) ORDER BY room_type_id, effective_from",
        new MapSqlParameterSource("ids", roomTypeIds),
        (r, n) ->
            new RentHistoryRow(
                r.getObject("id", UUID.class),
                r.getObject("room_type_id", UUID.class),
                r.getLong("monthly_rent"),
                r.getObject("effective_from", LocalDate.class),
                instant(r.getObject("created_at", OffsetDateTime.class))));
  }

  private static Instant instant(OffsetDateTime value) {
    return value.toInstant();
  }
}
