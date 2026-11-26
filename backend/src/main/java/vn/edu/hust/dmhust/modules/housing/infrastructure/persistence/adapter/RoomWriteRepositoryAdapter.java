package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.TypeAssociation;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.HousingConstraintTranslator;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RoomEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.TypeAssociationEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.jpa.RoomJpaRepository;

@Repository
public class RoomWriteRepositoryAdapter implements RoomWriteRepository {

  private final RoomJpaRepository repository;
  private final NamedParameterJdbcTemplate jdbc;
  private final EntityManager entityManager;
  private final HousingConstraintTranslator translator;

  public RoomWriteRepositoryAdapter(
      RoomJpaRepository repository,
      NamedParameterJdbcTemplate jdbc,
      EntityManager entityManager,
      HousingConstraintTranslator translator) {
    this.repository = repository;
    this.jdbc = jdbc;
    this.entityManager = entityManager;
    this.translator = translator;
  }

  @Override
  public Optional<Versioned<Room>> findForUpdate(UUID id) {
    return repository
        .findForUpdate(id)
        .map(entity -> new Versioned<>(entity.toDomain(), entity.getVersion()));
  }

  @Override
  public Optional<UUID> buildingOf(UUID id) {
    return repository.buildingOf(id);
  }

  @Override
  public boolean numberTaken(UUID buildingId, String number, UUID exceptId) {
    return HousingQuerySupport.exists(
        jdbc,
        "SELECT 1 FROM room WHERE building_id = :building"
            + " AND lower(room_number) = lower(:number) AND id <> :except",
        new MapSqlParameterSource("building", buildingId)
            .addValue("number", number)
            .addValue("except", exceptId));
  }

  @Override
  public long create(Room room, UUID actor, Instant now) {
    RoomEntity entity = RoomEntity.created(room, actor, now);
    HousingQuerySupport.persistAndFlush(entityManager, translator, entity);
    return entity.getVersion();
  }

  @Override
  public long update(Room room, UUID actor, Instant now) {
    RoomEntity entity = entityManager.find(RoomEntity.class, room.id());
    if (entity == null) {
      throw new IllegalStateException("Room not loaded in persistence context: " + room.id());
    }
    entity.apply(room, actor, now);
    HousingQuerySupport.flush(entityManager, translator);
    return entity.getVersion();
  }

  @Override
  public void persist(TypeAssociation association, UUID actor, Instant now) {
    HousingQuerySupport.persistAndFlush(
        entityManager, translator, new TypeAssociationEntity(association, actor, now));
  }
}
