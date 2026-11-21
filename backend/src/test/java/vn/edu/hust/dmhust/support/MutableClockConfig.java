package vn.edu.hust.dmhust.support;

import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Replaces the application clock with a {@link MutableClock} that the test moves. Every bean that
 * takes a {@code Clock} gets this one. Tests sharing the context must set it before use.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MutableClockConfig {

  @Bean
  @Primary
  MutableClock mutableClock() {
    return new MutableClock(Instant.now());
  }
}
