package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RoomTypeEntity;

@Repository
public class RoomTypeWriteAdapter implements RoomTypeWriteRepository {

  private final RoomTypeRepository repository;
  private final NamedParameterJdbcTemplate jdbc;

  public RoomTypeWriteAdapter(RoomTypeRepository repository, NamedParameterJdbcTemplate jdbc) {
    this.repository = repository;
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Versioned<RoomType>> findForUpdate(UUID id) {
    return repository
        .findForUpdate(id)
        .map(entity -> new Versioned<>(entity.toDomain(), entity.getVersion()));
  }

  @Override
  public Optional<RoomType> findForShare(UUID id) {
    return repository.findForShare(id).map(RoomTypeEntity::toDomain);
  }

  @Override
  public Optional<CapacityVersion> latestCapacityVersion(UUID roomTypeId) {
    return repository.latestCapacityVersion(roomTypeId).map(CapacityVersionEntity::toDomain);
  }

  @Override
  public boolean nameTaken(String name, UUID exceptId) {
    return exists(
        "SELECT 1 FROM room_type WHERE lower(name) = lower(:name) AND id <> :except",
        new MapSqlParameterSource("name", name).addValue("except", exceptId));
  }

  /**
   * Whether a room's current association names the type, or any pending association (effective
   * after today) does (BR-RT-18; ERD v1 §8).
   */
  @Override
  public boolean isReferenced(UUID roomTypeId, LocalDate today) {
    MapSqlParameterSource params =
        new MapSqlParameterSource("type", roomTypeId).addValue("today", today);
    return exists(
            "SELECT 1 FROM ("
                + HousingReadQueries.CURRENT_ASSOCIATIONS
                + ") cur WHERE cur.room_type_id = :type",
            params)
        || hasPendingIncoming(roomTypeId, today);
  }

  /** Whether an association effective after today targets the type (BR-RT-23). */
  @Override
  public boolean hasPendingIncoming(UUID roomTypeId, LocalDate today) {
    return exists(
        "SELECT 1 FROM room_type_association WHERE room_type_id = :type AND effective_from >"
            + " :today",
        new MapSqlParameterSource("type", roomTypeId).addValue("today", today));
  }

  private boolean exists(String sql, MapSqlParameterSource params) {
    Boolean found = jdbc.queryForObject("SELECT EXISTS (" + sql + ")", params, Boolean.class);
    return Boolean.TRUE.equals(found);
  }
}
