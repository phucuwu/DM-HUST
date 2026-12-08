package vn.edu.hust.dmhust.modules.application.domain;

import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Conflicts the applications module answers with 409 (contracts/http-api.md, error codes). Other
 * codes are added with the slice that first returns them.
 */
public enum ApplicationError {
  APPLICATION_STATE_CONFLICT("The application's status does not allow this action."),
  APPLICATION_ALLOCATED("The application has been allocated, so it can no longer change."),
  APPEAL_WINDOW_CLOSED("The appeal period for this rejection has ended.");

  private final String message;

  ApplicationError(String message) {
    this.message = message;
  }

  public String message() {
    return message;
  }

  public DomainException exception() {
    return DomainException.conflict(name(), message);
  }
}
