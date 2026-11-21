package vn.edu.hust.dmhust.platform.time;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * AC-S1-F01-006-01: one business calendar. With the clock at 2026-12-31T17:30Z, the business date
 * is 2027-01-01 in the default zone (Asia/Ho_Chi_Minh, UTC+7) and 2026-12-31 in UTC.
 */
class BusinessCalendarTest {

  private static final Instant NEW_YEAR_EVE_UTC = Instant.parse("2026-12-31T17:30:00Z");
  private static final Clock FIXED = Clock.fixed(NEW_YEAR_EVE_UTC, ZoneOffset.UTC);

  @Test
  @Tag("AC-S1-F01-006-01")
  void withoutAZoneTheBusinessDateIsHoChiMinhCity() {
    BusinessCalendar calendar = new BusinessCalendar(FIXED);

    assertThat(calendar.zone()).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
    assertThat(calendar.today()).isEqualTo(LocalDate.of(2027, 1, 1));
  }

  @Test
  @Tag("AC-S1-F01-006-01")
  void anotherZoneIsUsedForWritingAndReadingDates() {
    BusinessCalendar calendar = new BusinessCalendar(FIXED, "UTC");

    assertThat(calendar.today()).isEqualTo(LocalDate.of(2026, 12, 31));
    // Reading: the same instant, stored in UTC, maps to the same business date.
    assertThat(calendar.dateOf(NEW_YEAR_EVE_UTC)).isEqualTo(calendar.today());
    assertThat(new BusinessCalendar(FIXED).dateOf(NEW_YEAR_EVE_UTC))
        .isEqualTo(LocalDate.of(2027, 1, 1));
  }

  @Test
  @Tag("AC-S1-F01-006-01")
  void theClockZoneDoesNotMatter() {
    // A clock in any zone gives the same business date: only the instant counts.
    Clock tokyo = Clock.fixed(NEW_YEAR_EVE_UTC, ZoneId.of("Asia/Tokyo"));
    assertThat(new BusinessCalendar(tokyo, "UTC").today()).isEqualTo(LocalDate.of(2026, 12, 31));
  }

  @Test
  @Tag("AC-S1-F01-006-01")
  void anInvalidZoneFailsAtConstruction() {
    for (String zone : new String[] {"Asia/Hanoi-Typo", "", " ", "+25:00"}) {
      assertThatThrownBy(() -> new BusinessCalendar(FIXED, zone))
          .as("[%s]", zone)
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("DMS_BUSINESS_TIMEZONE");
    }
  }

  @Test
  @Tag("AC-S1-F01-006-01")
  void theApplicationUsesAUtcClockAndTheConfiguredZone() {
    ApplicationContextRunner runner =
        new ApplicationContextRunner().withUserConfiguration(TimeConfig.class);

    runner.run(context -> {
      assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC);
      assertThat(context.getBean(BusinessCalendar.class).zone())
          .isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
    });
    runner
        .withPropertyValues("dms.business-timezone=Europe/Paris")
        .run(context ->
            assertThat(context.getBean(BusinessCalendar.class).zone())
                .isEqualTo(ZoneId.of("Europe/Paris")));
    runner
        .withPropertyValues("dms.business-timezone=Not/AZone")
        .run(context ->
            assertThat(context)
                .hasFailed()
                .getFailure()
                .hasStackTraceContaining("DMS_BUSINESS_TIMEZONE"));
  }
}
