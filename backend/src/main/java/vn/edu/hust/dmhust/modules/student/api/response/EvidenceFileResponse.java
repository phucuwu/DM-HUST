package vn.edu.hust.dmhust.modules.student.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.application.evidence.EvidenceResult;

/** One supporting-file version (S2-F12 N-12; AC-S2-F12-010-01). The bytes are read separately. */
@Schema(name = "EvidenceFile")
public record EvidenceFileResponse(
    UUID fileId,
    String slot,
    int version,
    @Schema(allowableValues = {"application/pdf", "image/jpeg", "image/png"}) String contentType,
    long sizeBytes,
    String sha256,
    Instant uploadedAt,
    @Schema(nullable = true) Instant supersededAt,
    @Schema(nullable = true) Instant removedAt) {

  public static EvidenceFileResponse from(EvidenceResult r) {
    return new EvidenceFileResponse(
        r.fileId(),
        r.slot(),
        r.version(),
        r.contentType(),
        r.sizeBytes(),
        r.sha256(),
        r.uploadedAt(),
        r.supersededAt(),
        r.removedAt());
  }
}
