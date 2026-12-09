package vn.edu.hust.dmhust.platform.scheduling;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables {@code @Scheduled} methods. Jobs use {@code fixedDelay}, never {@code fixedRate}, and run
 * their body through {@link SingleRunJobs} so that several instances never run one job at once.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {}
