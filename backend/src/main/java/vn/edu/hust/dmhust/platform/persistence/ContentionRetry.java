package vn.edu.hust.dmhust.platform.persistence;

import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The platform contention policy (decision L-12, {@code backend/docs/architecture.md}): runs an
 * idempotent command in its own transaction and, after a lock timeout, deadlock or serialization
 * failure, retries it at most twice, 100 ms and then 300 ms after a complete rollback. Each attempt
 * is a fresh transaction, so the command must re-read and re-authorize everything it uses. When the
 * retries are exhausted the failure propagates and the web layer answers {@code 409
 * CONCURRENT_RETRY}.
 *
 * <p>It refuses to run inside an active transaction: the caller then owns the outer transaction,
 * which must fail as a whole rather than be retried in part.
 */
@Component
public class ContentionRetry {

  static final List<Duration> BACKOFF = List.of(Duration.ofMillis(100), Duration.ofMillis(300));

  private final PlatformTransactionManager transactions;
  private final Sleeper sleeper;

  @Autowired
  public ContentionRetry(PlatformTransactionManager transactions) {
    this(transactions, Sleeper.THREAD);
  }

  ContentionRetry(PlatformTransactionManager transactions, Sleeper sleeper) {
    this.transactions = transactions;
    this.sleeper = sleeper;
  }

  /** Runs {@code command} under the policy and returns its result. */
  public <T> T execute(TransactionCallback<T> command) {
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException(
          "ContentionRetry starts its own transaction; an outer transaction is active");
    }
    TransactionTemplate template = new TransactionTemplate(transactions);
    for (int attempt = 0; ; attempt++) {
      try {
        return template.execute(command);
      } catch (PessimisticLockingFailureException e) {
        if (attempt >= BACKOFF.size()) {
          throw e;
        }
        sleeper.sleep(BACKOFF.get(attempt));
      }
    }
  }

  /** Waits between attempts; replaced in tests. */
  @FunctionalInterface
  interface Sleeper {
    Sleeper THREAD =
        duration -> {
          try {
            Thread.sleep(duration.toMillis());
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to retry", e);
          }
        };

    void sleep(Duration duration);
  }
}
