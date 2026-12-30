package vn.edu.hust.dmhust.modules.accommodation.domain;

import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The business refusals of the accommodation module (contracts/http-api.md, student and staff error
 * codes). Each is answered with 409 and this code. A message never names another student or another
 * candidate.
 */
public enum AccommodationError {
  CANCELLATION_REQUEST_PENDING("A cancellation request for this assignment is already pending."),
  ASSIGNMENT_STATE_CONFLICT("The assignment's current status does not allow this action."),
  CANCELLATION_REQUEST_STATE_CONFLICT("The cancellation request is no longer pending."),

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
  STUDENT_ASSIGNMENT_OVERLAP("The student already has an assignment that overlaps this stay."),

  // Arrival, move, departure and cancellation (contracts/http-api.md, "Staff error codes").
  CHECK_IN_PENDING_CANCELLATION("The student's cancellation request must be decided first."),
  CHECK_IN_TIME_CONFLICT("Check-in is already recorded at another time. Correct it instead."),
  ARRIVAL_OUTSIDE_RESERVATION("The arrival is outside the reservation of this assignment."),
  ROOM_UNAVAILABLE_FOR_ARRIVAL("The room is not Available."),
  OVERSTAY_CONFLICT("A resident past their expected end still holds the bed."),
  TRANSFER_TARGET_INVALID("The resident is already in this room."),
  REVISED_END_INVALID(
      "The end of the stay must not be before the move or after the current expected end."),
  CHECKOUT_REASON_REQUIRED("A departure before the expected end date needs a reason."),
  EFFECTIVE_TIME_IN_FUTURE("The effective time is in the future."),
  EFFECTIVE_TIME_OUT_OF_ORDER("The effective time is before the event it follows."),

  // Correction and reversal of a recorded event.
  RESIDENCY_EVENT_NOT_CORRECTABLE("This event cannot be changed, or it was already reversed."),
  CORRECTION_UNCHANGED("The event already has this effective time."),
  REVERSAL_BLOCKED_BY_LATER_EVENT(
      "A later event depends on this one. Reverse the later one first."),

  // Clearance after a departure.
  CLEARANCE_REVIEW_ITEM_RESOLVED("This review item is already resolved.");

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
