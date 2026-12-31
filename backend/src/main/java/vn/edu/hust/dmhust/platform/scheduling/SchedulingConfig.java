package vn.edu.hust.dmhust.platform.scheduling;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Enables {@code @Scheduled} methods on a bounded pool so a slow job (such as SMTP delivery) never
 * blocks unrelated scheduled work. Jobs use {@code fixedDelay}, never {@code fixedRate}, and
 * serialize cluster-wide either through {@link SingleRunJobs} or through row-level claims ({@code
 * FOR UPDATE SKIP LOCKED}).
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {

  @Bean
  ThreadPoolTaskScheduler taskScheduler(
      @Value("${dms.scheduling.pool-size:4}") int poolSize,
      @Value("${dms.scheduling.await-termination-seconds:30}") int awaitTerminationSeconds) {
    if (poolSize < 1) {
      throw new IllegalArgumentException("dms.scheduling.pool-size must be at least 1");
    }
    if (awaitTerminationSeconds < 0) {
      throw new IllegalArgumentException("dms.scheduling.await-termination-seconds must be >= 0");
    }
    ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    scheduler.setPoolSize(poolSize);
    scheduler.setThreadNamePrefix("dms-scheduler-");
    scheduler.setWaitForTasksToCompleteOnShutdown(true);
    scheduler.setAwaitTerminationSeconds(awaitTerminationSeconds);
    return scheduler;
  }
}
