package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.time.Instant;
import java.util.UUID;

/** One supporting-file version without its bytes (AC-S2-F12-010-01). */
public record EvidenceRow(
    UUID fileId,
    String slot,
    int version,
    String contentType,
    long sizeBytes,
    String sha256,
    Instant uploadedAt,
    Instant supersededAt,
    Instant removedAt) {}
