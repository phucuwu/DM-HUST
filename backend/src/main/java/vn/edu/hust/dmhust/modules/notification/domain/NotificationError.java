package vn.edu.hust.dmhust.modules.notification.domain;

import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The business refusals of the notification module (contracts/http-api.md §5). Each is answered
 * with 409 and this code.
 */
public enum NotificationError {
  REPORT_CHANGED("The report changed since it was viewed. Refresh the report and export again."),
  REPORT_INCOMPLETE("A needed balance is incomplete or unreconciled, so no CSV is given.");

  private final String message;

  NotificationError(String message) {
    this.message = message;
  }

  public String message() {
    return message;
  }

  /** The 409 exception carrying this code. */
  public DomainException exception() {
    return DomainException.conflict(name(), message);
  }
}
