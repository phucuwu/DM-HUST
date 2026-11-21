package vn.edu.hust.dmhust.platform.time;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The application clock, always UTC, and the business calendar built on it (research R10). Tests
 * replace the {@link Clock} with a fixed one.
 */
// TRACE: US-S1-F01-006 AC-S1-F01-006-01
@Configuration(proxyBeanMethods = false)
public class TimeConfig {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  /** An invalid {@code dms.business-timezone} stops startup here. */
  @Bean
  BusinessCalendar businessCalendar(
      Clock clock,
      @Value("${dms.business-timezone:" + BusinessCalendar.DEFAULT_ZONE + "}") String zone) {
    return new BusinessCalendar(clock, zone);
  }
}
