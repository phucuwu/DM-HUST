package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.util.UUID;

/** One appeal, for staff. */
public record AppealRow(
    UUID id,
    UUID applicationId,
    String reference,
    String studentName,
    UUID rejectionReviewId,
    String reason,
    Instant filedAt,
    String status,
    String decisionNote,
    UUID decidedBy,
    Instant decidedAt) {}
