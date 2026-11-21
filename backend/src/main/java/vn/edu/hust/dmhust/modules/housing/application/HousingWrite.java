package vn.edu.hust.dmhust.modules.housing.application;

import jakarta.persistence.EntityManager;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.HousingConstraintTranslator;

/**
 * The one write path of the housing use cases: one READ COMMITTED transaction (the PostgreSQL
 * default; ERD v1 §11) whose pending changes are flushed before it returns, so a unique violation
 * that passed a pre-check surfaces here and becomes its 409 (research R6).
 */
@Component
class HousingWrite {

  private final TransactionTemplate transaction;
  private final EntityManager entityManager;
  private final HousingConstraintTranslator translator;

  HousingWrite(
      PlatformTransactionManager transactions,
      EntityManager entityManager,
      HousingConstraintTranslator translator) {
    this.transaction = new TransactionTemplate(transactions);
    this.entityManager = entityManager;
    this.translator = translator;
  }

  /** Runs {@code work} in a transaction; joins the caller's transaction if one is open. */
  <T> T run(Supplier<T> work) {
    try {
      return transaction.execute(status -> work.get());
    } catch (RuntimeException failure) {
      throw translator.translate(failure);
    }
  }

  void persist(Object entity) {
    entityManager.persist(entity);
  }

  /** Writes pending changes now, so versions are current and constraints are checked. */
  void flush() {
    entityManager.flush();
  }
}
