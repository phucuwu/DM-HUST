package vn.edu.hust.dmhust.modules.application.domain;

import java.util.Objects;

/**
 * An application's status and whether allocation (2.05) has claimed it, with the allowed moves
 * (data-model.md "States"; PO-F13-05). Opening an application for review changes nothing; only an
 * edit of an Approved application moves it to UNDER_REVIEW.
 *
 * @param status the status
 * @param allocated whether the claim has marked it allocated (assumption A-3); only APPROVED can be
 */
public record ApplicationState(ApplicationStatus status, boolean allocated) {

  public ApplicationState {
    Objects.requireNonNull(status, "status");
    if (allocated && status != ApplicationStatus.APPROVED) {
      throw new IllegalArgumentException("Only an APPROVED application can be allocated");
    }
  }

  /** An unallocated application in {@code status}. */
  public static ApplicationState of(ApplicationStatus status) {
    return new ApplicationState(status, false);
  }

  /** Whether the application stands in the ranked queue: Approved and not allocated. */
  // TRACE: US-S2-F13-004 AC-S2-F13-004-02 AC-S2-F13-004-04
  public boolean inQueue() {
    return status == ApplicationStatus.APPROVED && !allocated;
  }

  /** A staff decision; SUBMITTED and UNDER_REVIEW are reviewable. */
  public ApplicationState review(ReviewResult result) {
    if (status != ApplicationStatus.SUBMITTED && status != ApplicationStatus.UNDER_REVIEW) {
      throw ApplicationError.APPLICATION_STATE_CONFLICT.exception();
    }
    return of(
        result == ReviewResult.APPROVED ? ApplicationStatus.APPROVED : ApplicationStatus.REJECTED);
  }

  /** A student edit; an Approved application goes back to review and leaves the queue. */
  // TRACE: US-S2-F13-004 AC-S2-F13-004-02
  public ApplicationState edit() {
    requireActive();
    return status == ApplicationStatus.APPROVED ? of(ApplicationStatus.UNDER_REVIEW) : this;
  }

  /** A student withdrawal before allocation. */
  // TRACE: US-S2-F13-004 AC-S2-F13-004-04
  public ApplicationState withdraw() {
    requireActive();
    return of(ApplicationStatus.WITHDRAWN);
  }

  /** An upheld appeal approves a rejected application. */
  public ApplicationState upholdAppeal() {
    if (status != ApplicationStatus.REJECTED) {
      throw ApplicationError.APPLICATION_STATE_CONFLICT.exception();
    }
    return of(ApplicationStatus.APPROVED);
  }

  /** The claim of 2.05 (contract r2 §3): only an Approved, unallocated application. */
  // TRACE: US-S2-F13-007 AC-S2-F13-007-01 AC-S2-F13-007-02
  public ApplicationState claim() {
    if (status != ApplicationStatus.APPROVED) {
      throw ApplicationError.APPLICATION_NOT_APPROVED.exception();
    }
    if (allocated) {
      throw ApplicationError.APPLICATION_ALREADY_ALLOCATED.exception();
    }
    return new ApplicationState(status, true);
  }

  private void requireActive() {
    if (allocated) {
      throw ApplicationError.APPLICATION_ALLOCATED.exception();
    }
    if (status == ApplicationStatus.REJECTED || status == ApplicationStatus.WITHDRAWN) {
      throw ApplicationError.APPLICATION_STATE_CONFLICT.exception();
    }
  }
}
