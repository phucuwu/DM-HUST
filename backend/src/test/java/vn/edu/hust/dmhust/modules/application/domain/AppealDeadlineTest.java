package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.TimeZone;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** S2-F13 T010: an appeal is open until 00:00 of the eighth day after the rejection date. */
class AppealDeadlineTest {

  private static final BusinessCalendar CALENDAR =
      new BusinessCalendar(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

  /** A Vietnam local time as an instant (UTC+7, no daylight saving). */
  private static Instant vn(String localDateTime) {
    return java.time.LocalDateTime.parse(localDateTime).toInstant(ZoneOffset.ofHours(7));
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void theSpecExampleIsOpenUntilMidnightStartingTheEighthDay() {
    Instant rejected = vn("2026-11-24T07:00:00");

    assertThat(AppealDeadline.openUntil(rejected, CALENDAR)).isEqualTo(vn("2026-12-02T00:00:00"));
    assertThat(AppealDeadline.isOpen(rejected, vn("2026-12-01T23:59:00"), CALENDAR)).isTrue();
    assertThat(AppealDeadline.isOpen(rejected, vn("2026-12-01T23:59:59.999"), CALENDAR)).isTrue();
    assertThat(AppealDeadline.isOpen(rejected, vn("2026-12-02T00:00:00"), CALENDAR)).isFalse();
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void theRejectionDateIsTakenInVietnamTime() {
    // 23:59 Vietnam time is still 24 November, although it is 16:59 UTC.
    assertThat(AppealDeadline.openUntil(vn("2026-11-24T23:59:00"), CALENDAR))
        .isEqualTo(vn("2026-12-02T00:00:00"));
    // 00:30 Vietnam time on 25 November is 24 November in UTC.
    assertThat(AppealDeadline.openUntil(vn("2026-11-25T00:30:00"), CALENDAR))
        .isEqualTo(vn("2026-12-03T00:00:00"));
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void monthAndYearEndsCarryOver() {
    assertThat(AppealDeadline.openUntil(vn("2027-02-28T10:00:00"), CALENDAR))
        .isEqualTo(vn("2027-03-08T00:00:00"));
    assertThat(AppealDeadline.openUntil(vn("2026-12-27T10:00:00"), CALENDAR))
        .isEqualTo(vn("2027-01-04T00:00:00"));
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void theJvmDefaultZoneDoesNotMatter() {
    TimeZone saved = TimeZone.getDefault();
    try {
      TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
      assertThat(AppealDeadline.openUntil(vn("2026-11-24T07:00:00"), CALENDAR))
          .isEqualTo(vn("2026-12-02T00:00:00"));
    } finally {
      TimeZone.setDefault(saved);
    }
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void aLateAppealIsRefusedWithItsCode() {
    Instant rejected = vn("2026-11-24T07:00:00");

    AppealDeadline.requireOpen(rejected, vn("2026-12-01T23:59:00"), CALENDAR);
    assertThatThrownBy(
            () -> AppealDeadline.requireOpen(rejected, vn("2026-12-02T00:00:00"), CALENDAR))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("APPEAL_WINDOW_CLOSED"));
  }
}
