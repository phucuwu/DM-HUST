package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import org.springframework.dao.DataIntegrityViolationException;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileAlreadyExistsException;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Translates PostgreSQL unique-constraint violations in student persistence adapters into
 * framework-free domain conflicts or typed write-contract exceptions.
 */
final class StudentConstraintTranslator {

  private StudentConstraintTranslator() {}

  static RuntimeException translateProfileWrite(DataIntegrityViolationException violation) {
    if (names(violation, StudentStatements.STUDENT_ID_INDEX)) {
      return DomainException.conflict(
          "STUDENT_ID_TAKEN", "This Student ID is already used by another profile.");
    }
    if (names(violation, StudentStatements.PRIMARY_KEY)) {
      return new ProfileAlreadyExistsException(violation);
    }
    return violation;
  }

  static RuntimeException translateCorrectionWrite(DataIntegrityViolationException violation) {
    if (names(violation, CorrectionRequestStatements.OPEN_INDEX)) {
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
