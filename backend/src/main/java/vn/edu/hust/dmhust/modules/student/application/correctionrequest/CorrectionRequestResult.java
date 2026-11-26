package vn.edu.hust.dmhust.modules.student.application.correctionrequest;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestRow;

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

  public CorrectionRequestResult {
    changes =
        changes == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }

  public Map<String, String> changes() {
    return Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }

  public static CorrectionRequestResult own(CorrectionRequestRow row) {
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

  public static CorrectionRequestResult forAdministrator(CorrectionRequestRow row) {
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
