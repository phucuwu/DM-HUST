package vn.edu.hust.dmhust.modules.notification.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * The two payment reminders of an invoice, by Vietnam calendar date (AC-S2-F17-004-01,
 * AC-S2-F17-004-02): three days before the due date, and on the first day after it.
 */
// TRACE: US-S2-F17-004 AC-S2-F17-004-01 AC-S2-F17-004-02
public enum ReminderOccurrence {
  BEFORE_DUE(NoticeKind.REMINDER_BEFORE_DUE, -3),
  FIRST_OVERDUE(NoticeKind.REMINDER_FIRST_OVERDUE, 1);

  /** Vietnam has one offset all year, UTC+7, and no daylight saving time. */
  public static final ZoneId VIETNAM = BusinessCalendar.defaultZone();

  private final NoticeKind kind;
  private final int daysFromDue;

  ReminderOccurrence(NoticeKind kind, int daysFromDue) {
    this.kind = kind;
    this.daysFromDue = daysFromDue;
  }

  public NoticeKind kind() {
    return kind;
  }

  /** The Vietnam calendar date of an instant. */
  public static LocalDate vietnamDate(Instant instant) {
    return instant.atZone(VIETNAM).toLocalDate();
  }

  /**
   * The due date whose invoices call for this reminder on the Vietnam date {@code today}: {@code
   * today + 3} days for {@link #BEFORE_DUE}, {@code today - 1} day for {@link #FIRST_OVERDUE}.
   */
  // TRACE: US-S2-F17-004 AC-S2-F17-004-01 AC-S2-F17-004-02
  public LocalDate dueDateOn(LocalDate today) {
    Objects.requireNonNull(today, "today");
    return today.minusDays(daysFromDue);
  }

  /** Whether an invoice due on {@code dueDate} calls for this reminder on {@code today}. */
  // TRACE: US-S2-F17-004 AC-S2-F17-004-01 AC-S2-F17-004-02
  public boolean isDueOn(LocalDate dueDate, LocalDate today) {
    Objects.requireNonNull(dueDate, "dueDate");
    return dueDateOn(today).equals(dueDate);
  }

  /** The source event id of this reminder for an invoice: {@code <invoiceId>:<occurrence>}. */
  public String eventId(String invoiceId) {
    Objects.requireNonNull(invoiceId, "invoiceId");
    return invoiceId + ":" + name();
  }
}
