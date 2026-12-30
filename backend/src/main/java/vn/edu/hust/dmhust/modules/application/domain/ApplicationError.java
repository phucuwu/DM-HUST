package vn.edu.hust.dmhust.modules.application.domain;

import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Conflicts the applications module answers with 409 (contracts/http-api.md, error codes). Other
 * codes are added with the slice that first returns them.
 */
public enum ApplicationError {
  INTAKE_NOT_OPEN("The intake is not open for applications."),
  STUDENT_NOT_ELIGIBLE("The student cannot apply for accommodation."),
  STAY_OUTSIDE_INTAKE("The requested dates are outside the intake's stay dates."),
  APPLICATION_ACTIVE_EXISTS("The student already has an active application in this intake."),
  ASSIGNMENT_STAY_OVERLAP("The requested dates overlap the student's room assignment."),
  EVIDENCE_REQUIRED("A claimed priority category has no supporting file on the profile."),
  APPEAL_PENDING("An appeal for this intake is still pending."),
  APPLICATION_REVISION_CHANGED("The application changed; reload it and try again."),
  APPLICATION_STATE_CONFLICT("The application's status does not allow this action."),
  APPLICATION_ALLOCATED("The application has been allocated, so it can no longer change."),
  APPLICATION_NOT_APPROVED("Only an approved application can be allocated."),
  APPLICATION_ALREADY_ALLOCATED("The application has already been allocated."),
  ALLOCATION_CLOSED("The allocation of this intake has closed."),
  ACCOUNT_INACTIVE("The student's account is not active."),
  APPEAL_WINDOW_CLOSED("The appeal period for this rejection has ended."),
  APPEAL_EXISTS("This rejection has already been appealed."),
  APPEAL_DECIDED("The appeal has already been decided."),
  STUDENT_NOT_STUDYING("The student's enrollment status is not STUDYING."),
  REVIEW_CLOSED("The review deadline of this intake has passed."),
  INTAKE_INCOMPLETE("The intake is missing information required to publish it."),
  INTAKE_PUBLISHED("A published intake cannot be changed."),
  INTAKE_NOT_PUBLISHED("Only a published intake can be cancelled."),
  INTAKE_ALREADY_OPEN("The intake has opened, so it can no longer be cancelled."),
  INTAKE_WINDOW_OVERLAP("The intake opens before the allocation of a published intake has closed."),
  INTAKE_VERSION_CHANGED("The intake changed; reload it and try again.");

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

  public DomainException exception(String detail) {
    return DomainException.conflict(name(), message + " " + detail);
  }

  /** 404 for a record that is missing or not the caller's (contracts/http-api.md). */
  public static DomainException notFound() {
    return DomainException.notFound("NOT_FOUND", "The requested resource was not found.");
  }
}
