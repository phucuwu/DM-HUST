package vn.edu.hust.dmhust.modules.student.application.correction.result;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.RequestRow;

/**
 * {@code CorrectionRequest} of contracts/student-api.yaml. The Student ID and full name are present
 * in the administrator queue only; the student's own list leaves them out.
 */
public record CorrectionRequestResult(
    UUID requestId,
    String status,
    Map<String, String> changes,
    String reason,
    Instant submittedAt,
    Instant decidedAt,
    String decisionReason,
    String studentId,
    String fullName) {

  public static CorrectionRequestResult own(RequestRow row) {
    return new CorrectionRequestResult(
        row.id(),
        row.status().name(),
        row.changes(),
        row.reason(),
        row.submittedAt(),
        row.decidedAt(),
        row.decisionReason(),
        null,
        null);
  }

  public static CorrectionRequestResult forAdministrator(RequestRow row) {
    return new CorrectionRequestResult(
        row.id(),
        row.status().name(),
        row.changes(),
        row.reason(),
        row.submittedAt(),
        row.decidedAt(),
        row.decisionReason(),
        row.studentId(),
        row.fullName());
  }
}
