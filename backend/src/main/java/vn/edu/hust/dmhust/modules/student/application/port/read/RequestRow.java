package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;

public record RequestRow(
    UUID id,
    UUID accountId,
    CorrectionRequestStatus status,
    Map<String, String> changes,
    String reason,
    Instant submittedAt,
    Instant decidedAt,
    String decisionReason,
    String studentId,
    String fullName,
    long version) {
  public RequestRow {
    changes = Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }
}
