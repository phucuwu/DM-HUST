package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.RentPrice;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.TypeAssociation;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.HousingWrite;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.BuildingEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RentPriceEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RoomEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.RoomTypeEntity;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.entity.TypeAssociationEntity;

/**
 * The one write path of the housing use cases: one READ COMMITTED transaction (the PostgreSQL
 * default; ERD v1 §11) whose pending changes are flushed before it returns, so a unique violation
 * that passed a pre-check surfaces here and becomes its 409 (research R6).
 */
@Component
public class HousingWriteAdapter implements HousingWrite {

  private final TransactionTemplate transaction;
  private final EntityManager entityManager;
  private final HousingConstraintTranslator translator;

  public HousingWriteAdapter(
      PlatformTransactionManager transactions,
      EntityManager entityManager,
      HousingConstraintTranslator translator) {
    this.transaction = new TransactionTemplate(transactions);
    this.entityManager = entityManager;
    this.translator = translator;
  }

  /** Runs {@code work} in a transaction; joins the caller's transaction if one is open. */
  @Override
  public <T> T run(Supplier<T> work) {
    try {
      return transaction.execute(status -> work.get());
    } catch (RuntimeException failure) {
      throw translator.translate(failure);
    }
  }

  @Override
  public long create(Building building, UUID actor, Instant now) {
    BuildingEntity entity = BuildingEntity.created(building, actor, now);
    entityManager.persist(entity);
    entityManager.flush();
    return entity.getVersion();
  }

  @Override
  public long update(Building building, UUID actor, Instant now) {
    BuildingEntity entity = entityManager.find(BuildingEntity.class, building.id());
    if (entity == null) {
      throw new IllegalStateException(
          "Building not loaded in persistence context: " + building.id());
    }
    entity.apply(building, actor, now);
    entityManager.flush();
    return entity.getVersion();
  }

  @Override
  public void softDeleteBuilding(UUID id, UUID actor, Instant now) {
    BuildingEntity entity = entityManager.find(BuildingEntity.class, id);
    if (entity == null) {
      throw new IllegalStateException("Building not loaded in persistence context: " + id);
    }
    entity.markDeleted(actor, now);
    entity.stamp(actor, now);
    entityManager.flush();
  }

  @Override
  public long create(Room room, UUID actor, Instant now) {
    RoomEntity entity = RoomEntity.created(room, actor, now);
    entityManager.persist(entity);
    entityManager.flush();
    return entity.getVersion();
  }

  @Override
  public long update(Room room, UUID actor, Instant now) {
    RoomEntity entity = entityManager.find(RoomEntity.class, room.id());
    if (entity == null) {
      throw new IllegalStateException("Room not loaded in persistence context: " + room.id());
    }
    entity.apply(room, actor, now);
    entityManager.flush();
    return entity.getVersion();
  }

  @Override
  public long create(RoomType type, UUID actor, Instant now) {
    RoomTypeEntity entity = RoomTypeEntity.created(type, actor, now);
    entityManager.persist(entity);
    entityManager.flush();
    return entity.getVersion();
  }

  @Override
  public long update(RoomType type, UUID actor, Instant now) {
    RoomTypeEntity entity = entityManager.find(RoomTypeEntity.class, type.id());
    if (entity == null) {
      throw new IllegalStateException("RoomType not loaded in persistence context: " + type.id());
    }
    entity.apply(type, actor, now);
    entityManager.flush();
    return entity.getVersion();
  }

  @Override
  public void persist(CapacityVersion version, UUID actor, Instant now) {
    entityManager.persist(new CapacityVersionEntity(version, actor, now));
  }

  @Override
  public void persist(RentPrice rent, UUID actor, Instant now) {
    entityManager.persist(new RentPriceEntity(rent, actor, now));
  }

  @Override
  public void persist(TypeAssociation association, UUID actor, Instant now) {
    entityManager.persist(new TypeAssociationEntity(association, actor, now));
  }

  /** Writes pending changes now, so versions are current and constraints are checked. */
  @Override
  public void flush() {
    entityManager.flush();
  }
}
