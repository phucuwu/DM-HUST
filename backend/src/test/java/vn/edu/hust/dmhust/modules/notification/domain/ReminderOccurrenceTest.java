package vn.edu.hust.dmhust.modules.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T129: reminder dates by Vietnam calendar date. */
class ReminderOccurrenceTest {

  @Test
  @Tag("AC-S2-F17-004-01")
  void threeDaysBeforeTheDueDateAcrossMonthAndYearEnds() {
    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(LocalDate.of(2026, 12, 5)))
        .isEqualTo(LocalDate.of(2026, 12, 8));
    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(LocalDate.of(2026, 11, 29)))
        .isEqualTo(LocalDate.of(2026, 12, 2));
    assertThat(ReminderOccurrence.BEFORE_DUE.dueDateOn(LocalDate.of(2026, 12, 30)))
        .isEqualTo(LocalDate.of(2027, 1, 2));
  }

  @Test
  @Tag("AC-S2-F17-004-02")
  void theFirstOverdueDayIsTheDayAfterTheDueDate() {
    assertThat(ReminderOccurrence.FIRST_OVERDUE.dueDateOn(LocalDate.of(2027, 1, 1)))
        .isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(ReminderOccurrence.FIRST_OVERDUE.dueDateOn(LocalDate.of(2027, 3, 1)))
        .isEqualTo(LocalDate.of(2027, 2, 28));
  }

  @Test
  @Tag("AC-S2-F17-004-01")
  void theVietnamDateNotTheUtcDateCounts() {
    // 23:30 and 00:30 in Vietnam (UTC+7)
    assertThat(ReminderOccurrence.vietnamDate(Instant.parse("2026-12-07T16:30:00Z")))
        .isEqualTo(LocalDate.of(2026, 12, 7));
    assertThat(ReminderOccurrence.vietnamDate(Instant.parse("2026-12-07T17:30:00Z")))
        .isEqualTo(LocalDate.of(2026, 12, 8));
  }

  @Test
  @Tag("AC-S2-F17-004-04")
  void eachInvoiceOccurrenceHasItsOwnEventId() {
    assertThat(ReminderOccurrence.BEFORE_DUE.eventId("INV-1")).isEqualTo("INV-1:BEFORE_DUE");
    assertThat(ReminderOccurrence.FIRST_OVERDUE.eventId("INV-1")).isEqualTo("INV-1:FIRST_OVERDUE");
  }
}
