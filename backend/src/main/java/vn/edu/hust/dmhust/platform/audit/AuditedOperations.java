package vn.edu.hust.dmhust.platform.audit;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs an operation that must leave an audit row even when it is rejected (AC-S1-F01-005-02;
 * research R9, ERD v1 §1, FND-39):
 *
 * <ol>
 *   <li>the operation runs in its own transaction;
 *   <li>if it throws, that transaction rolls back and its connection returns to the pool;
 *   <li>if the exception is a declared rejection, a <b>new</b> transaction then writes the REJECTED
 *       row;
 *   <li>the original exception is rethrown.
 * </ol>
 *
 * The two transactions never overlap, so the operation never needs a second pooled connection.
 * Calling {@link #run} inside an existing transaction is refused: the rollback would only mark the
 * outer transaction, and the REJECTED row would have to nest.
 */
// TRACE: US-S1-F01-005 AC-S1-F01-005-02
@Component
public class AuditedOperations {

  private static final Logger LOG = LoggerFactory.getLogger(AuditedOperations.class);

  /** The REJECTED row to write for a declared rejection, and its reason. */
  public record Rejection(AuditEntry entry, String reason) {}

  private final TransactionTemplate operationTransaction;
  private final TransactionTemplate rejectionTransaction;
  private final AuditRecorder recorder;

  public AuditedOperations(PlatformTransactionManager transactions, AuditRecorder recorder) {
    this.operationTransaction = new TransactionTemplate(transactions);
    this.rejectionTransaction = new TransactionTemplate(transactions);
    this.recorder = recorder;
  }

  // TRACE: US-S1-F01-005 AC-S1-F01-005-02
  /**
   * @param operation the business change; a success records its own audit row with {@link
   *     AuditRecorder#record}
   * @param rejections maps a failure to the REJECTED row to write, or empty when the failure is not
   *     a declared rejection
   */
  public <T> T run(
      Supplier<T> operation, Function<? super RuntimeException, Optional<Rejection>> rejections) {
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException(
          "An audited operation must not run inside a transaction: its REJECTED row is written"
              + " after the rollback, never nested (FND-39).");
    }
    try {
      return operationTransaction.execute(status -> operation.get());
    } catch (RuntimeException failure) {
      // The operation's transaction has rolled back and released its connection here.
      Optional<Rejection> rejection = rejections.apply(failure);
      if (rejection.isPresent()) {
        try {
          rejectionTransaction.executeWithoutResult(
              status -> recorder.recordRejected(rejection.get().entry(), rejection.get().reason()));
        } catch (RuntimeException auditFailure) {
          LOG.error("Could not write the REJECTED audit row", auditFailure);
          failure.addSuppressed(auditFailure);
        }
      }
      throw failure;
    }
  }
}
