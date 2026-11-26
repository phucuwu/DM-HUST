package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import org.springframework.dao.DataIntegrityViolationException;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileAlreadyExistsException;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Translates PostgreSQL unique-constraint violations in student persistence adapters into
 * framework-free domain conflicts or typed write-contract exceptions.
 */
public final class StudentConstraintTranslator {

  /** The partial unique index reserving a Student ID for PENDING and APPROVED profiles. */
  public static final String STUDENT_ID_INDEX = "ux_student_student_id_reserved";

  /** The primary key: one profile per account. */
  public static final String PRIMARY_KEY = "pk_student";

  /** The partial unique index: at most one OPEN correction request per student. */
  public static final String OPEN_INDEX = "ux_profile_correction_request_open";

  private StudentConstraintTranslator() {}

  public static RuntimeException translateProfileWrite(DataIntegrityViolationException violation) {
    if (names(violation, STUDENT_ID_INDEX)) {
      return DomainException.conflict(
          "STUDENT_ID_TAKEN", "This Student ID is already used by another profile.");
    }
    if (names(violation, PRIMARY_KEY)) {
      return new ProfileAlreadyExistsException(violation);
    }
    return violation;
  }

  public static RuntimeException translateCorrectionWrite(
      DataIntegrityViolationException violation) {
    if (names(violation, OPEN_INDEX)) {
      return DomainException.conflict(
          "CORRECTION_REQUEST_ALREADY_OPEN", "A correction request is already open.");
    }
    return violation;
  }

  private static boolean names(Throwable failure, String constraint) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      String message = t.getMessage();
      if (message != null && message.contains("\"" + constraint + "\"")) {
        return true;
      }
    }
    return false;
  }
}
