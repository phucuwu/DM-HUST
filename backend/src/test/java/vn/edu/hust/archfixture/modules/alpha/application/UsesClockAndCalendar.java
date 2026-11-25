package vn.edu.hust.archfixture.modules.alpha.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** Allowed: deterministic time via {@link Clock} and {@link BusinessCalendar}. */
public class UsesClockAndCalendar {
  private final Clock clock;
  private final BusinessCalendar calendar;

  public UsesClockAndCalendar(Clock clock, BusinessCalendar calendar) {
    this.clock = clock;
    this.calendar = calendar;
  }

  public Instant now() {
    return Instant.now(clock);
  }

  public LocalDate today() {
    return calendar.today();
  }
}
