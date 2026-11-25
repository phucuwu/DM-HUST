package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.BuildingEntity;

@Repository
public class BuildingWriteAdapter implements BuildingWriteRepository {

  private final BuildingRepository repository;
  private final NamedParameterJdbcTemplate jdbc;

  public BuildingWriteAdapter(BuildingRepository repository, NamedParameterJdbcTemplate jdbc) {
    this.repository = repository;
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Versioned<Building>> findForUpdate(UUID id) {
    return repository
        .findForUpdate(id)
        .map(entity -> new Versioned<>(entity.toDomain(), entity.getVersion()));
  }

  @Override
  public Optional<Building> findForShare(UUID id) {
    return repository.findForShare(id).map(BuildingEntity::toDomain);
  }

  /** The highest floor a room of the building uses, compared as integers; 0 when none. */
  @Override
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

  @Override
  public boolean hasNonInactiveRoom(UUID buildingId) {
    return exists(
        "SELECT 1 FROM room WHERE building_id = :building AND status <> 'INACTIVE'",
        new MapSqlParameterSource("building", buildingId));
  }

  /** Rooms are never deleted, so this equals "the building ever had a room" (BQ-12). */
  @Override
  public boolean hasAnyRoom(UUID buildingId) {
    return exists(
        "SELECT 1 FROM room WHERE building_id = :building",
        new MapSqlParameterSource("building", buildingId));
  }

  @Override
  public boolean codeTaken(String code, UUID exceptId) {
    return exists(
        "SELECT 1 FROM building WHERE lower(code) = lower(:code) AND is_deleted = false"
            + " AND id <> :except",
        new MapSqlParameterSource("code", code).addValue("except", exceptId));
  }

  private boolean exists(String sql, MapSqlParameterSource params) {
    Boolean found = jdbc.queryForObject("SELECT EXISTS (" + sql + ")", params, Boolean.class);
    return Boolean.TRUE.equals(found);
  }
}
