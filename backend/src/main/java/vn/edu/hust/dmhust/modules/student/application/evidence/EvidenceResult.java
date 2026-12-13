package vn.edu.hust.dmhust.modules.student.application.evidence;

import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.application.port.read.EvidenceRow;

/** One supporting-file version as the owner sees it (AC-S2-F12-010-01). */
public record EvidenceResult(
    UUID fileId,
    String slot,
    int version,
    String contentType,
    long sizeBytes,
    String sha256,
    Instant uploadedAt,
    Instant supersededAt,
    Instant removedAt) {

  public static EvidenceResult of(EvidenceRow row) {
    return new EvidenceResult(
        row.fileId(),
        row.slot(),
        row.version(),
        row.contentType(),
        row.sizeBytes(),
        row.sha256(),
        row.uploadedAt(),
        row.supersededAt(),
        row.removedAt());
  }
}
