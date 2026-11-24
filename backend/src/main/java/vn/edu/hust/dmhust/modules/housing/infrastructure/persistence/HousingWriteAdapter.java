package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.domain.entity.BuildingEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RentPriceEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomTypeEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.TypeAssociationEntity;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.HousingWrite;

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
  public <T> T run(Supplier<T> work) {
    try {
      return transaction.execute(status -> work.get());
    } catch (RuntimeException failure) {
      throw translator.translate(failure);
    }
  }

  @Override
  public void persist(BuildingEntity entity) {
    entityManager.persist(entity);
  }

  @Override
  public void persist(RoomEntity entity) {
    entityManager.persist(entity);
  }

  @Override
  public void persist(RoomTypeEntity entity) {
    entityManager.persist(entity);
  }

  @Override
  public void persist(CapacityVersionEntity entity) {
    entityManager.persist(entity);
  }

  @Override
  public void persist(RentPriceEntity entity) {
    entityManager.persist(entity);
  }

  @Override
  public void persist(TypeAssociationEntity entity) {
    entityManager.persist(entity);
  }

  /** Writes pending changes now, so versions are current and constraints are checked. */
  public void flush() {
    entityManager.flush();
  }
}
