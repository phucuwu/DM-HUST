package vn.edu.hust.dmhust.platform.persistence.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.Race;

/**
 * S2-F14 T004: {@link TransactionKeyLock} on a real PostgreSQL (contract C-14). Every hold ends
 * well within {@code lock_timeout}: the holder is released as soon as the waiter is seen.
 */
class TransactionKeyLockIT extends PostgresIT {

  private static final String NAMESPACE = "student-residency";

  @Autowired private TransactionKeyLock keyLock;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private PlatformTransactionManager transactions;

  private TransactionTemplate tx;
  private ExecutorService pool;

  @BeforeEach
  void setUp() {
    tx = new TransactionTemplate(transactions);
    pool = Executors.newFixedThreadPool(2);
  }

  @AfterEach
  void tearDown() {
    pool.shutdownNow();
  }

  @Test
  void lockOutsideATransactionIsRefused() {
    assertThatThrownBy(() -> keyLock.lock(NAMESPACE, UUID.randomUUID()))
        .isInstanceOf(IllegalTransactionStateException.class);
  }

  @Test
  void sameKeyWaitsUntilTheHolderCommits() throws Exception {
    UUID student = UUID.randomUUID();
    Holder holder = hold(NAMESPACE, student, false);

    Future<?> waiter =
        pool.submit(() -> tx.executeWithoutResult(s -> keyLock.lock(NAMESPACE, student)));
    LockWaits.awaitWaiters(jdbc, 1);
    assertThat(waiter.isDone()).isFalse();

    holder.release();
    waiter.get(5, TimeUnit.SECONDS);
    holder.done().get(5, TimeUnit.SECONDS);
  }

  @Test
  void otherKeyOrNamespaceDoesNotWait() throws Exception {
    UUID student = UUID.randomUUID();
    Holder holder = hold(NAMESPACE, student, false);
    try {
      tx.executeWithoutResult(s -> keyLock.lock(NAMESPACE, UUID.randomUUID()));
      tx.executeWithoutResult(s -> keyLock.lock("other", student));
    } finally {
      holder.release();
    }
    holder.done().get(5, TimeUnit.SECONDS);
  }

  @Test
  void rollbackReleasesTheLock() throws Exception {
    UUID student = UUID.randomUUID();
    Holder holder = hold(NAMESPACE, student, true);

    Future<?> waiter =
        pool.submit(() -> tx.executeWithoutResult(s -> keyLock.lock(NAMESPACE, student)));
    LockWaits.awaitWaiters(jdbc, 1);

    holder.release();
    holder.done().get(5, TimeUnit.SECONDS);
    waiter.get(5, TimeUnit.SECONDS);
    assertThat(tryLock(NAMESPACE, student)).isTrue();
  }

  @Test
  void commitReleasesTheLock() throws Exception {
    UUID student = UUID.randomUUID();
    tx.executeWithoutResult(s -> keyLock.lock(NAMESPACE, student));
    assertThat(tryLock(NAMESPACE, student)).isTrue();
  }

  @Test
  void racesOnOneKeyNeverOverlapOrFail() {
    UUID student = UUID.randomUUID();
    AtomicInteger inside = new AtomicInteger();
    AtomicInteger maxInside = new AtomicInteger();
    AtomicInteger completed = new AtomicInteger();
    Runnable side =
        () ->
            tx.executeWithoutResult(s -> {
              keyLock.lock(NAMESPACE, student);
              maxInside.accumulateAndGet(inside.incrementAndGet(), Math::max);
              jdbc.queryForObject("SELECT pg_sleep(0.01)", Object.class);
              inside.decrementAndGet();
              completed.incrementAndGet();
            });
    for (int i = 0; i < 20; i++) {
      Race.run(side, side);
    }
    assertThat(completed).hasValue(40);
    assertThat(maxInside).hasValue(1);
  }

  /** Takes the lock on another thread and holds it until {@link Holder#release()}. */
  private Holder hold(String namespace, UUID id, boolean rollback) throws InterruptedException {
    CountDownLatch acquired = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    Future<?> done =
        pool.submit(() ->
            tx.executeWithoutResult(status -> {
              keyLock.lock(namespace, id);
              acquired.countDown();
              await(release);
              if (rollback) {
                status.setRollbackOnly();
              }
            }));
    assertThat(acquired.await(5, TimeUnit.SECONDS)).as("holder took the lock").isTrue();
    return new Holder(release, done);
  }

  private boolean tryLock(String namespace, UUID id) {
    Boolean taken =
        tx.execute(s ->
            jdbc.queryForObject(
                "SELECT pg_try_advisory_xact_lock(?)",
                Boolean.class,
                TransactionKeyLock.key(namespace, id)));
    return Boolean.TRUE.equals(taken);
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(5, TimeUnit.SECONDS)) {
        throw new IllegalStateException("holder was never released");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private record Holder(CountDownLatch latch, Future<?> done) {
    void release() {
      latch.countDown();
    }
  }
}
