package vn.edu.hust.dmhust.modules.student.application.correction;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.CorrectionRequestStatements.RequestRow;

/**
 * {@code CorrectionRequest} of contracts/student-api.yaml. The Student ID and full name are present
 * in the administrator queue only; the student's own list leaves them out.
 */
@JsonInclude(JsonInclude.Include.NON_ABSENT)
public record CorrectionRequestView(
    UUID requestId,
    String status,
    Map<String, String> changes,
    String reason,
    Instant submittedAt,
    @JsonInclude(JsonInclude.Include.ALWAYS) Instant decidedAt,
    @JsonInclude(JsonInclude.Include.ALWAYS) String decisionReason,
    @JsonInclude(JsonInclude.Include.NON_NULL) String studentId,
    @JsonInclude(JsonInclude.Include.NON_NULL) String fullName) {

  static CorrectionRequestView own(RequestRow row) {
    return new CorrectionRequestView(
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

  static CorrectionRequestView forAdministrator(RequestRow row) {
    return new CorrectionRequestView(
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
