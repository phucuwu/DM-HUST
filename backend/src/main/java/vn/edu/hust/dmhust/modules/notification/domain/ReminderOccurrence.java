package vn.edu.hust.dmhust.modules.notification.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The two payment-reminder occurrences of an invoice, by Vietnam calendar date (AC-S2-F17-004-01,
 * 004-02): three days before its due date, and its first overdue day, which is the day after the
 * due date under the 2.06 due-date boundary.
 */
public enum ReminderOccurrence {
  BEFORE_DUE(NoticeKind.REMINDER_BEFORE_DUE, 3),
  FIRST_OVERDUE(NoticeKind.REMINDER_FIRST_OVERDUE, -1);

  /** Calendar dates of DMS. */
  public static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

  private final NoticeKind kind;
  private final int daysToDue;

  ReminderOccurrence(NoticeKind kind, int daysToDue) {
    this.kind = kind;
    this.daysToDue = daysToDue;
  }

  public NoticeKind kind() {
    return kind;
  }

  /** The due date whose invoices get this reminder on {@code vietnamDate}. */
  // TRACE: US-S2-F17-004 AC-S2-F17-004-01 AC-S2-F17-004-02
  public LocalDate dueDateOn(LocalDate vietnamDate) {
    return vietnamDate.plusDays(daysToDue);
  }

  /** The event id of this occurrence for an invoice, one notice each (AC-S2-F17-004-04). */
  public String eventId(String invoiceRef) {
    return invoiceRef + ":" + name();
  }

  /** The Vietnam calendar date of an instant. */
  public static LocalDate vietnamDate(Instant instant) {
    return instant.atZone(VIETNAM).toLocalDate();
  }
}
