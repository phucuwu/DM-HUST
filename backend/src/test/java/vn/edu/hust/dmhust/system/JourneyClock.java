package vn.edu.hust.dmhust.system;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * The application clock of the system tests, moved by {@link JourneySupport#moveClockTo}. It is
 * {@code support.MutableClock} with {@link #withZone} supported, which {@code BusinessCalendar}
 * needs for the business date (as {@code accommodation.support.SettableClock}): every zone view
 * shares the same instant.
 */
public final class JourneyClock extends Clock {

  private final AtomicReference<Instant> now;
  private final ZoneId zone;

  public JourneyClock(Instant start) {
    this(new AtomicReference<>(start), ZoneOffset.UTC);
  }

  private JourneyClock(AtomicReference<Instant> now, ZoneId zone) {
    this.now = now;
    this.zone = zone;
  }

  public void set(Instant instant) {
    now.set(instant);
  }

  @Override
  public Instant instant() {
    return now.get();
  }

  @Override
  public ZoneId getZone() {
    return zone;
  }

  @Override
  public Clock withZone(ZoneId other) {
    return new JourneyClock(now, other);
  }

  /** Replaces the application clock with one {@link JourneyClock}. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {
    @Bean
    @Primary
    JourneyClock journeyClock() {
      return new JourneyClock(Instant.now());
    }
  }
}
