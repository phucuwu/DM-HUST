package vn.edu.hust.dmhust.modules.student.domain;

import java.time.Instant;
import java.util.UUID;

// TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-09
public record ProfileRow(
    UUID accountId,
    ProfileInput fields,
    ProfileStatus status,
    Instant submittedAt,
    Instant reviewedAt,
    UUID reviewedBy,
    String rejectionReason,
    long version) {}
