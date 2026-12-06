package vn.edu.hust.dmhust.support;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Two operations started together behind a latch, each on its own thread: concurrency proven by
 * real races, never by mocks. Shared by every module's tests (lead decision L-4 in {@code
 * backend/docs/reviews/sprint2/07-approval-record-s2-f12.md}); a module that needs a signed-in
 * principal or tolerated refusals wraps its operations, as {@code housing.support.Race} does.
 */
public final class Race {

  private Race() {}

  /**
   * Runs {@code a} and {@code b} at the same time and waits for both, at most 30 s each.
   *
   * @throws IllegalStateException when either side fails or does not finish; the cause is the first
   *     failure and the other is suppressed
   */
  public static void run(Runnable a, Runnable b) {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch go = new CountDownLatch(1);
    try {
      List<Future<?>> futures =
          List.of(pool.submit(side(a, ready, go)), pool.submit(side(b, ready, go)));
      if (!ready.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("race sides did not start");
      }
      go.countDown();
      Throwable failure = null;
      for (Future<?> future : futures) {
        try {
          future.get(30, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException e) {
          Throwable cause = e instanceof ExecutionException ? e.getCause() : e;
          if (failure == null) {
            failure = cause;
          } else {
            failure.addSuppressed(cause);
          }
        }
      }
      if (failure != null) {
        throw new IllegalStateException("race side failed", failure);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("race interrupted", e);
    } finally {
      pool.shutdownNow();
    }
  }

  private static Callable<Void> side(Runnable operation, CountDownLatch ready, CountDownLatch go) {
    return () -> {
      ready.countDown();
      go.await();
      operation.run();
      return null;
    };
  }
}
