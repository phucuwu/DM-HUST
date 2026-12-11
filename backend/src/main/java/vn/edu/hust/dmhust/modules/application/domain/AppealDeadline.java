package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * The formal appeal period (BSP 2.04 §2.5): through the seventh day after the business date of the
 * rejection, so open until 00:00 of that date plus eight days, in the business zone.
 */
public final class AppealDeadline {

  private static final int DAYS = 8;

  private AppealDeadline() {}

  /**
   * The first instant at which an appeal against a rejection made at {@code rejectedAt} is late.
   */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-01
  public static Instant openUntil(Instant rejectedAt, BusinessCalendar calendar) {
    return calendar.dateOf(rejectedAt).plusDays(DAYS).atStartOfDay(calendar.zone()).toInstant();
  }

  /** Whether an appeal filed at {@code at} is in time. */
  public static boolean isOpen(Instant rejectedAt, Instant at, BusinessCalendar calendar) {
    return at.isBefore(openUntil(rejectedAt, calendar));
  }

  /**
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code APPEAL_WINDOW_CLOSED} when
   *     {@code at} is at or after {@link #openUntil}
   */
  public static void requireOpen(Instant rejectedAt, Instant at, BusinessCalendar calendar) {
    if (!isOpen(rejectedAt, at, calendar)) {
      throw ApplicationError.APPEAL_WINDOW_CLOSED.exception();
    }
  }
}
