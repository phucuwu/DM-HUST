package vn.edu.hust.dmhust.platform.time;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The one business calendar (research R10, Constitution V). Instants are stored in UTC; every
 * business date, written or read, is taken in the single business zone, {@code
 * DMS_BUSINESS_TIMEZONE} (default {@value #DEFAULT_ZONE}, Q-17). Never call {@code LocalDate.now()}
 * in business code: use {@link #today()}.
 */
// TRACE: US-S1-F01-006 AC-S1-F01-006-01
public final class BusinessCalendar {

  public static final String DEFAULT_ZONE = "Asia/Ho_Chi_Minh";

  private static final ZoneId DEFAULT_ZONE_ID = ZoneId.of(DEFAULT_ZONE);

  private final Clock clock;
  private final ZoneId zone;

  /** The default business zone. */
  public BusinessCalendar(Clock clock) {
    this(clock, DEFAULT_ZONE);
  }

  /**
   * @throws IllegalStateException if {@code zoneId} is not a valid zone ID
   */
  public BusinessCalendar(Clock clock, String zoneId) {
    this.clock = clock;
    this.zone = parse(zoneId);
  }

  /** Today's business date. */
  public LocalDate today() {
    return LocalDate.now(clock.withZone(zone));
  }

  /** The business date of a stored instant. */
  public LocalDate dateOf(Instant instant) {
    return LocalDate.ofInstant(instant, zone);
  }

  public ZoneId zone() {
    return zone;
  }

  /**
   * {@link #DEFAULT_ZONE} as a {@link ZoneId}, for code that fixes the business zone statically
   * instead of taking it from a calendar bean. Modules never call {@code ZoneId.of} themselves
   * (S3-F19 RF-05).
   */
  // TRACE: US-S3-F19-003 AC-S3-F19-003-04
  public static ZoneId defaultZone() {
    return DEFAULT_ZONE_ID;
  }

  private static ZoneId parse(String zoneId) {
    if (zoneId == null || zoneId.isBlank()) {
      throw new IllegalStateException(
          "DMS_BUSINESS_TIMEZONE is blank. Unset it to use "
              + DEFAULT_ZONE
              + ", or set a zone ID.");
    }
    try {
      return ZoneId.of(zoneId.trim());
    } catch (DateTimeException e) {
      throw new IllegalStateException(
          "DMS_BUSINESS_TIMEZONE is not a valid zone ID: '" + zoneId + "'.", e);
    }
  }
}
