package vn.edu.hust.dmhust.modules.accommodation.domain;

import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The business refusals of the accommodation module (contracts/http-api.md, "Errors (student)").
 * Each is answered with 409 and this code. Messages name only the caller's own record, never
 * another student's.
 */
public enum AccommodationError {
  CANCELLATION_REQUEST_PENDING("A cancellation request for this assignment is already pending."),
  ASSIGNMENT_STATE_CONFLICT(
      "Only an allocated assignment, before check-in, can have a cancellation request."),
  CANCELLATION_REQUEST_STATE_CONFLICT("Only a pending cancellation request can be withdrawn.");

  private final String message;

  AccommodationError(String message) {
    this.message = message;
  }

  public String message() {
    return message;
  }

  /** The 409 exception carrying this code. */
  public DomainException exception() {
    return DomainException.conflict(name(), message);
  }

  /** Whether {@code failure} is this refusal. */
  public boolean is(RuntimeException failure) {
    return failure instanceof DomainException rule && name().equals(rule.code());
  }
}
