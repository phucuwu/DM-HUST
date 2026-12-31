package vn.edu.hust.dmhust.platform.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** Verifies {@link SchedulingConfig} runs scheduled tasks on a bounded pool without blocking. */
class SchedulingConfigTest {

  @Test
  void configuresBoundedPoolWithPrefixAndGracefulShutdown() {
    SchedulingConfig config = new SchedulingConfig();
    ThreadPoolTaskScheduler scheduler = config.taskScheduler(4, 30);
    scheduler.initialize();
    try {
      assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(4);
      assertThat(scheduler.getThreadNamePrefix()).isEqualTo("dms-scheduler-");
    } finally {
      scheduler.shutdown();
    }
  }

  @Test
  void aStalledTaskDoesNotBlockAnotherScheduledTask() throws Exception {
    SchedulingConfig config = new SchedulingConfig();
    ThreadPoolTaskScheduler scheduler = config.taskScheduler(4, 5);
    scheduler.initialize();
    CountDownLatch stalled = new CountDownLatch(1);
    CountDownLatch releaseStalled = new CountDownLatch(1);
    CountDownLatch otherRan = new CountDownLatch(1);
    AtomicReference<String> stalledThread = new AtomicReference<>();
    AtomicReference<String> otherThread = new AtomicReference<>();
    try {
      scheduler.schedule(
          () -> {
            stalledThread.set(Thread.currentThread().getName());
            stalled.countDown();
            try {
              releaseStalled.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
            }
          },
          Instant.now());
      assertThat(stalled.await(2, TimeUnit.SECONDS)).isTrue();

      scheduler.schedule(
          () -> {
            otherThread.set(Thread.currentThread().getName());
            otherRan.countDown();
          },
          Instant.now());

      assertThat(otherRan.await(2, TimeUnit.SECONDS)).isTrue();
      assertThat(stalledThread.get()).startsWith("dms-scheduler-");
      assertThat(otherThread.get()).startsWith("dms-scheduler-");
      assertThat(otherThread.get()).isNotEqualTo(stalledThread.get());
    } finally {
      releaseStalled.countDown();
      scheduler.shutdown();
    }
  }

  @Test
  void rejectsInvalidPoolSizeOrTerminationTimeout() {
    SchedulingConfig config = new SchedulingConfig();
    assertThatThrownBy(() -> config.taskScheduler(0, 30))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> config.taskScheduler(4, -1))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
