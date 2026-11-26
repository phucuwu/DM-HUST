package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;

public record CorrectionRequestRow(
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
  public CorrectionRequestRow {
    changes = Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }

  public Map<String, String> changes() {
    return Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }
}
