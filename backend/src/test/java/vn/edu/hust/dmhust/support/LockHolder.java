package vn.edu.hust.dmhust.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** A transaction held open on purpose until another one waits for its locks. */
public final class LockHolder {

  private LockHolder() {}

  /**
   * Runs {@code holder} in a transaction that stays open until {@code waiter} waits for a lock,
   * then runs {@code meanwhile}, commits the holder and returns what the waiter answered.
   *
   * @throws java.util.concurrent.ExecutionException when either side fails
   */
  public static <T> T whileHolding(
      JdbcTemplate jdbc,
      PlatformTransactionManager transactions,
      Runnable holder,
      Callable<T> waiter,
      Runnable meanwhile)
      throws Exception {
    CountDownLatch held = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<?> first =
          pool.submit(() ->
              new TransactionTemplate(transactions)
                  .executeWithoutResult(s -> {
                    holder.run();
                    held.countDown();
                    awaitRelease(release);
                  }));
      if (!held.await(10, TimeUnit.SECONDS)) {
        first.get(1, TimeUnit.SECONDS); // reports why the holder never got its locks
      }
      Future<T> second = pool.submit(waiter);
      LockWaits.awaitWaiters(jdbc, 1);
      meanwhile.run();
      release.countDown();
      first.get(10, TimeUnit.SECONDS);
      return second.get(10, TimeUnit.SECONDS);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  private static void awaitRelease(CountDownLatch release) {
    try {
      assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
