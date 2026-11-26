package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.RentPrice;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.HousingConstraintTranslator;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RentPriceEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RoomTypeEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.jpa.RoomTypeJpaRepository;

@Repository
public class RoomTypeWriteRepositoryAdapter implements RoomTypeWriteRepository {

  private final RoomTypeJpaRepository repository;
  private final NamedParameterJdbcTemplate jdbc;
  private final EntityManager entityManager;
  private final HousingConstraintTranslator translator;

  public RoomTypeWriteRepositoryAdapter(
      RoomTypeJpaRepository repository,
      NamedParameterJdbcTemplate jdbc,
      EntityManager entityManager,
      HousingConstraintTranslator translator) {
    this.repository = repository;
    this.jdbc = jdbc;
    this.entityManager = entityManager;
    this.translator = translator;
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
    return HousingQuerySupport.exists(
        jdbc,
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
    return HousingQuerySupport.exists(
            jdbc,
            "SELECT 1 FROM ("
                + HousingQuerySupport.CURRENT_ASSOCIATIONS
                + ") cur WHERE cur.room_type_id = :type",
            params)
        || hasPendingIncoming(roomTypeId, today);
  }

  /** Whether an association effective after today targets the type (BR-RT-23). */
  @Override
  public boolean hasPendingIncoming(UUID roomTypeId, LocalDate today) {
    return HousingQuerySupport.exists(
        jdbc,
        "SELECT 1 FROM room_type_association WHERE room_type_id = :type AND effective_from >"
            + " :today",
        new MapSqlParameterSource("type", roomTypeId).addValue("today", today));
  }

  @Override
  public long create(RoomType type, UUID actor, Instant now) {
    RoomTypeEntity entity = RoomTypeEntity.created(type, actor, now);
    HousingQuerySupport.persistAndFlush(entityManager, translator, entity);
    return entity.getVersion();
  }

  @Override
  public long update(RoomType type, UUID actor, Instant now) {
    RoomTypeEntity entity = entityManager.find(RoomTypeEntity.class, type.id());
    if (entity == null) {
      throw new IllegalStateException("RoomType not loaded in persistence context: " + type.id());
    }
    entity.apply(type, actor, now);
    HousingQuerySupport.flush(entityManager, translator);
    return entity.getVersion();
  }

  @Override
  public void persist(CapacityVersion version, UUID actor, Instant now) {
    HousingQuerySupport.persistAndFlush(
        entityManager, translator, new CapacityVersionEntity(version, actor, now));
  }

  @Override
  public void persist(RentPrice rent, UUID actor, Instant now) {
    HousingQuerySupport.persistAndFlush(
        entityManager, translator, new RentPriceEntity(rent, actor, now));
  }
}
