package vn.edu.hust.dmhust.modules.accommodation.domain;

import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The business refusals of the accommodation module (contracts/http-api.md, student and staff error
 * codes). Each is answered with 409 and this code. A message never names another student or another
 * candidate.
 */
public enum AccommodationError {
  CANCELLATION_REQUEST_PENDING("A cancellation request for this assignment is already pending."),
  ASSIGNMENT_STATE_CONFLICT(
      "Only an allocated assignment, before check-in, can have a cancellation request."),
  CANCELLATION_REQUEST_STATE_CONFLICT("Only a pending cancellation request can be withdrawn."),

  // Allocation (contracts/http-api.md, "Staff error codes").
  CANDIDATE_OUT_OF_ORDER("A candidate ranked higher qualifies for this room."),
  APPLICATION_REVISION_CHANGED("The application has changed. Read the candidates again."),
  APPLICATION_NOT_APPROVED("The application is not approved."),
  APPLICATION_ALREADY_ALLOCATED("The application already has a room."),
  ALLOCATION_CLOSED("Allocation for this intake has closed."),
  STUDENT_NOT_STUDYING("The student's enrollment status is not STUDYING."),
  STUDENT_ACCOUNT_INACTIVE("The student's account is Inactive."),
  ALLOCATION_HELD("The facts needed to allocate are unavailable. Try again later."),
  ROOM_NOT_ALLOCATABLE("The room is not Available, or its current room type is not Active."),
  ROOM_CAPACITY_EXCEEDED("The room has no free bed for the whole stay."),
  STUDENT_ASSIGNMENT_OVERLAP("The student already has an assignment that overlaps this stay.");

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

  /** Whether {@code failure} is one of these refusals. */
  public static boolean isAny(RuntimeException failure) {
    for (AccommodationError error : values()) {
      if (error.is(failure)) {
        return true;
      }
    }
    return false;
  }
}
