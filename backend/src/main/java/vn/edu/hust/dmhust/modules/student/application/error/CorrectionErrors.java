package vn.edu.hust.dmhust.modules.student.application.error;

import vn.edu.hust.dmhust.platform.error.DomainException;

/** The 403 and 409 answers of correction requests (contracts/student-api.yaml). */
public final class CorrectionErrors {

  private CorrectionErrors() {}

  public static DomainException profileNotApproved() {
    return DomainException.forbidden(
        "PROFILE_NOT_APPROVED", "The student profile is not approved yet.");
  }

  public static DomainException alreadyOpen() {
    return DomainException.conflict(
        "CORRECTION_REQUEST_ALREADY_OPEN", "A correction request is already open.");
  }

  public static DomainException stateConflict() {
    return DomainException.conflict(
        "CORRECTION_REQUEST_STATE_CONFLICT", "The correction request was already decided.");
  }
}
