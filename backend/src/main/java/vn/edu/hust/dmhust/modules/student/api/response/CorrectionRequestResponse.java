package vn.edu.hust.dmhust.modules.student.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.CorrectionRequestResult;

/**
 * {@code CorrectionRequest} of contracts/student-api.yaml. The Student ID and full name are present
 * in the administrator queue only; the student's own list leaves them out.
 */
@JsonInclude(JsonInclude.Include.NON_ABSENT)
public record CorrectionRequestResponse(
    UUID requestId,
    String status,
    Map<String, String> changes,
    String reason,
    Instant submittedAt,
    @JsonInclude(JsonInclude.Include.ALWAYS) Instant decidedAt,
    @JsonInclude(JsonInclude.Include.ALWAYS) String decisionReason,
    @JsonInclude(JsonInclude.Include.NON_NULL) String studentId,
    @JsonInclude(JsonInclude.Include.NON_NULL) String fullName) {

  public CorrectionRequestResponse {
    changes =
        changes == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }

  public Map<String, String> changes() {
    return Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }

  public static CorrectionRequestResponse from(CorrectionRequestResult result) {
    return new CorrectionRequestResponse(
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
