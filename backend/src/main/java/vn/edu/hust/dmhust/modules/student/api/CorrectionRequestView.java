package vn.edu.hust.dmhust.modules.student.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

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
  public static CorrectionRequestView from(
      vn.edu.hust.dmhust.modules.student.application.correction.result.CorrectionRequestResult
          result) {
    return new CorrectionRequestView(
        result.requestId(),
        result.status(),
        result.changes(),
        result.reason(),
        result.submittedAt(),
        result.decidedAt(),
        result.decisionReason(),
        result.studentId(),
        result.fullName());
  }
}
