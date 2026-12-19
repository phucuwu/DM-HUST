package vn.edu.hust.dmhust.modules.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T129: the reminder dates, by Vietnam calendar date (UTC+7, no daylight saving time). */
class ReminderOccurrenceTest {

  @Test
  @Tag("AC-S2-F17-004-01")
  void aReminderBeforeTheDueDateIsThreeDaysAheadAndNotTwoOrFour() {
    LocalDate today = LocalDate.of(2027, 3, 10);

    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(today)).isEqualTo(LocalDate.of(2027, 3, 13));
    assertThat(ReminderOccurrence.BEFORE_DUE.isDueOn(LocalDate.of(2027, 3, 13), today)).isTrue();
    assertThat(ReminderOccurrence.BEFORE_DUE.isDueOn(LocalDate.of(2027, 3, 12), today)).isFalse();
    assertThat(ReminderOccurrence.BEFORE_DUE.isDueOn(LocalDate.of(2027, 3, 14), today)).isFalse();
    assertThat(ReminderOccurrence.BEFORE_DUE.kind()).isEqualTo(NoticeKind.REMINDER_BEFORE_DUE);
  }

  @Test
  @Tag("AC-S2-F17-004-02")
  void aReminderOnTheFirstOverdueDayIsForYesterdaysDueDateOnly() {
    LocalDate today = LocalDate.of(2027, 3, 10);

    assertThat(ReminderOccurrence.FIRST_OVERDUE.dueDateOn(today))
        .isEqualTo(LocalDate.of(2027, 3, 9));
    assertThat(ReminderOccurrence.FIRST_OVERDUE.isDueOn(LocalDate.of(2027, 3, 10), today))
        .isFalse();
    assertThat(ReminderOccurrence.FIRST_OVERDUE.isDueOn(LocalDate.of(2027, 3, 8), today)).isFalse();
    assertThat(ReminderOccurrence.FIRST_OVERDUE.kind())
        .isEqualTo(NoticeKind.REMINDER_FIRST_OVERDUE);
  }

  @Test
  @Tag("AC-S2-F17-004-01")
  @Tag("AC-S2-F17-004-02")
  void theDatesCrossMonthAndYearEnds() {
    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(LocalDate.of(2026, 12, 30)))
        .isEqualTo(LocalDate.of(2027, 1, 2));
    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(LocalDate.of(2027, 2, 26)))
        .isEqualTo(LocalDate.of(2027, 3, 1));
    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(LocalDate.of(2028, 2, 26)))
        .isEqualTo(LocalDate.of(2028, 2, 29));
    assertThat(ReminderOccurrence.FIRST_OVERDUE.dueDateOn(LocalDate.of(2027, 1, 1)))
        .isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(ReminderOccurrence.FIRST_OVERDUE.dueDateOn(LocalDate.of(2027, 3, 1)))
        .isEqualTo(LocalDate.of(2027, 2, 28));
  }

  @Test
  @Tag("AC-S2-F17-004-01")
  @Tag("AC-S2-F17-004-02")
  void lateEveningAndEarlyMorningFallOnTheirVietnamDates() {
    // 23:30 on 31 December in Vietnam is 16:30 UTC the same day.
    Instant lateEvening = Instant.parse("2026-12-31T16:30:00Z");
    // 00:30 on 1 January in Vietnam is 17:30 UTC on 31 December.
    Instant earlyMorning = Instant.parse("2026-12-31T17:30:00Z");

    assertThat(ReminderOccurrence.vietnamDate(lateEvening)).isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(ReminderOccurrence.vietnamDate(earlyMorning)).isEqualTo(LocalDate.of(2027, 1, 1));
    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(ReminderOccurrence.vietnamDate(lateEvening)))
        .isEqualTo(LocalDate.of(2027, 1, 3));
    assertThat(
            ReminderOccurrence.FIRST_OVERDUE.dueDateOn(
                ReminderOccurrence.vietnamDate(earlyMorning)))
        .isEqualTo(LocalDate.of(2026, 12, 31));
  }

  @Test
  void eachOccurrenceOfAnInvoiceHasItsOwnEventId() {
    assertThat(ReminderOccurrence.BEFORE_DUE.eventId("INV-1")).isEqualTo("INV-1:BEFORE_DUE");
    assertThat(ReminderOccurrence.FIRST_OVERDUE.eventId("INV-1")).isEqualTo("INV-1:FIRST_OVERDUE");
  }
}
