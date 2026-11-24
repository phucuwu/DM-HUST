package vn.edu.hust.dmhust.modules.student.domain.repository.read;

import java.time.Instant;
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
    long version) {}
