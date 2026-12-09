package vn.edu.hust.dmhust.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/** The contention policy of decision L-12: at most two retries, 100 ms then 300 ms. */
class ContentionRetryTest {

  private final List<Duration> waits = new ArrayList<>();
  private final NoOpTransactions transactions = new NoOpTransactions();
  private final ContentionRetry retry = new ContentionRetry(transactions, waits::add);

  @Test
  void aCommandThatSucceedsRunsOnceWithoutWaiting() {
    AtomicInteger attempts = new AtomicInteger();
    String result = retry.execute(status -> "ok" + attempts.incrementAndGet());
    assertThat(result).isEqualTo("ok1");
    assertThat(waits).isEmpty();
    assertThat(transactions.rollbacks).isZero();
  }

  @Test
  void twoContentionFailuresAreRetriedAfter100And300Milliseconds() {
    AtomicInteger attempts = new AtomicInteger();
    String result =
        retry.execute(status -> {
          if (attempts.incrementAndGet() < 3) {
            throw new CannotAcquireLockException("lock_timeout");
          }
          return "done";
        });
    assertThat(result).isEqualTo("done");
    assertThat(attempts).hasValue(3);
    assertThat(waits).containsExactly(Duration.ofMillis(100), Duration.ofMillis(300));
    assertThat(transactions.rollbacks).isEqualTo(2);
  }

  @Test
  void aThirdFailurePropagatesAfterTheTwoRetries() {
    AtomicInteger attempts = new AtomicInteger();
    assertThatThrownBy(() ->
            retry.execute(status -> {
              attempts.incrementAndGet();
              throw new PessimisticLockingFailureException("deadlock");
            }))
        .isInstanceOf(PessimisticLockingFailureException.class);
    assertThat(attempts).hasValue(3);
    assertThat(waits).containsExactly(Duration.ofMillis(100), Duration.ofMillis(300));
  }

  @Test
  void otherFailuresAreNeverRetried() {
    AtomicInteger attempts = new AtomicInteger();
    assertThatThrownBy(() ->
            retry.execute(status -> {
              attempts.incrementAndGet();
              throw new OptimisticLockingFailureException("stale version");
            }))
        .isInstanceOf(OptimisticLockingFailureException.class);
    assertThat(attempts).hasValue(1);
    assertThat(waits).isEmpty();
  }

  @Test
  void itRefusesToRunInsideAnOuterTransaction() {
    AtomicInteger attempts = new AtomicInteger();
    new TransactionTemplate(transactions)
        .executeWithoutResult(outer ->
            assertThatThrownBy(() -> retry.execute(status -> attempts.incrementAndGet()))
                .isInstanceOf(IllegalStateException.class));
    assertThat(attempts).hasValue(0);
  }

  /** A transaction manager with real synchronization and no resource. */
  static final class NoOpTransactions extends AbstractPlatformTransactionManager {
    int rollbacks;

    @Override
    protected Object doGetTransaction() {
      return new Object();
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {}

    @Override
    protected void doCommit(DefaultTransactionStatus status) {}

    @Override
    protected void doRollback(DefaultTransactionStatus status) {
      rollbacks++;
    }
  }
}
