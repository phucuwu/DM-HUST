package vn.edu.hust.dmhust.platform.persistence.softdelete;

import jakarta.persistence.EntityManager;
import java.util.function.Supplier;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The one explicit way to read soft-deleted rows, for audit and history reads (DEC §4.8, method 2).
 *
 * <p>{@link #includingDeleted} runs the supplier in its <b>own</b> read-only transaction, with the
 * filter disabled on that transaction's session and re-enabled in {@code finally}. Deleted entities
 * loaded during the bypass therefore never stay in a persistence context that later code shares
 * (DEC R-9: entities already in the context are returned without the filter).
 *
 * <p>Called inside another transaction, it suspends that transaction and uses a second pooled
 * connection until it returns.
 */
// TRACE: US-S1-F01-004 AC-S1-F01-004-02
@Component
public class SoftDeleteBypass {

  private final EntityManager entityManager;
  private final TransactionTemplate readOnly;

  public SoftDeleteBypass(EntityManager entityManager, PlatformTransactionManager transactions) {
    this.entityManager = entityManager;
    this.readOnly = new TransactionTemplate(transactions);
    readOnly.setReadOnly(true);
    readOnly.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  /** Runs {@code reads} with deleted rows visible. */
  public <T> T includingDeleted(Supplier<T> reads) {
    return readOnly.execute(
        status -> withFilterDisabled(entityManager.unwrap(Session.class), reads));
  }

  /** Disables the filter on {@code session} for {@code reads} only, even when they throw. */
  static <T> T withFilterDisabled(Session session, Supplier<T> reads) {
    session.disableFilter(SoftDeletableEntity.FILTER);
    try {
      return reads.get();
    } finally {
      session.enableFilter(SoftDeletableEntity.FILTER);
    }
  }
}
