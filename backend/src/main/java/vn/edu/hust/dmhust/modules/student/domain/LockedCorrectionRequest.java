package vn.edu.hust.dmhust.modules.student.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Minimal locked correction request state needed by write commands. */
public record LockedCorrectionRequest(
    UUID id, UUID accountId, CorrectionRequestStatus status, Map<String, String> changes) {
  public LockedCorrectionRequest {
    changes = Collections.unmodifiableMap(new LinkedHashMap<>(changes));
  }
}
