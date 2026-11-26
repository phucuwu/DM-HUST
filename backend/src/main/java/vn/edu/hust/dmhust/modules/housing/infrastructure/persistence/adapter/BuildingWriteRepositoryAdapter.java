package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.HousingConstraintTranslator;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.BuildingEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.jpa.BuildingJpaRepository;

@Repository
public class BuildingWriteRepositoryAdapter implements BuildingWriteRepository {

  private final BuildingJpaRepository repository;
  private final NamedParameterJdbcTemplate jdbc;
  private final EntityManager entityManager;
  private final HousingConstraintTranslator translator;

  public BuildingWriteRepositoryAdapter(
      BuildingJpaRepository repository,
      NamedParameterJdbcTemplate jdbc,
      EntityManager entityManager,
      HousingConstraintTranslator translator) {
    this.repository = repository;
    this.jdbc = jdbc;
    this.entityManager = entityManager;
    this.translator = translator;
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
    return HousingQuerySupport.exists(
        jdbc,
        "SELECT 1 FROM room WHERE building_id = :building AND status <> 'INACTIVE'",
        new MapSqlParameterSource("building", buildingId));
  }

  /** Rooms are never deleted, so this equals "the building ever had a room" (BQ-12). */
  @Override
  public boolean hasAnyRoom(UUID buildingId) {
    return HousingQuerySupport.exists(
        jdbc,
        "SELECT 1 FROM room WHERE building_id = :building",
        new MapSqlParameterSource("building", buildingId));
  }

  @Override
  public boolean codeTaken(String code, UUID exceptId) {
    return HousingQuerySupport.exists(
        jdbc,
        "SELECT 1 FROM building WHERE lower(code) = lower(:code) AND is_deleted = false"
            + " AND id <> :except",
        new MapSqlParameterSource("code", code).addValue("except", exceptId));
  }

  @Override
  public long create(Building building, UUID actor, Instant now) {
    BuildingEntity entity = BuildingEntity.created(building, actor, now);
    HousingQuerySupport.persistAndFlush(entityManager, translator, entity);
    return entity.getVersion();
  }

  @Override
  public long update(Building building, UUID actor, Instant now) {
    BuildingEntity entity = findLoaded(building.id());
    entity.apply(building, actor, now);
    HousingQuerySupport.flush(entityManager, translator);
    return entity.getVersion();
  }

  @Override
  public void softDelete(UUID id, UUID actor, Instant now) {
    BuildingEntity entity = findLoaded(id);
    entity.markDeleted(actor, now);
    entity.stamp(actor, now);
    HousingQuerySupport.flush(entityManager, translator);
  }

  private BuildingEntity findLoaded(UUID id) {
    BuildingEntity entity = entityManager.find(BuildingEntity.class, id);
    if (entity == null) {
      throw new IllegalStateException("Building not loaded in persistence context: " + id);
    }
    return entity;
  }
}
