package vn.edu.hust.dmhust.platform.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.support.PostgresIT;

/** S2-F17 T008: one run of a job at a time, on a real PostgreSQL advisory lock. */
class SingleRunJobsIT extends PostgresIT {

  @Autowired private SingleRunJobs jobs;

  @Test
  @Tag("AC-S2-F17-001-02")
  void aSecondRunOfTheSameJobIsSkippedWhileTheFirstRuns() throws Exception {
    ExecutorService pool = Executors.newSingleThreadExecutor();
    CountDownLatch started = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    AtomicInteger runs = new AtomicInteger();
    try {
      Future<Boolean> first =
          pool.submit(() ->
              jobs.runOnce(
                  "test.same",
                  () -> {
                    runs.incrementAndGet();
                    started.countDown();
                    await(release);
                  }));
      assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();

      boolean second = jobs.runOnce("test.same", runs::incrementAndGet);
      boolean other = jobs.runOnce("test.other", () -> {});

      release.countDown();
      assertThat(first.get(10, TimeUnit.SECONDS)).isTrue();
      assertThat(second).isFalse();
      assertThat(other).isTrue();
      assertThat(runs).hasValue(1);
      assertThat(jobs.runOnce("test.same", runs::incrementAndGet)).isTrue();
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
