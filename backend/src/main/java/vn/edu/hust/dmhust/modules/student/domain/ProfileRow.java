package vn.edu.hust.dmhust.modules.student.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * A student profile as stored. {@code reviewedByRole} is the role in which the reviewer decided:
 * Housing Manager before S2-F12 slice S8, Accommodation Staff since (AC-S2-F12-009-01).
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-09
// TRACE: US-S2-F12-009 AC-S2-F12-009-01
public record ProfileRow(
    UUID accountId,
    ProfileInput fields,
    ProfileStatus status,
    Instant submittedAt,
    Instant reviewedAt,
    UUID reviewedBy,
    String reviewedByRole,
    String rejectionReason,
    long version) {}
