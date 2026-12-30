package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceFile;

/** One applicant file a reviewer may use (http-api.md, "Evidence routes (S7)"). */
@Schema(name = "ApplicationEvidenceFile")
public record ApplicationEvidenceFileResponse(
    UUID fileId,
    String slot,
    int version,
    String contentType,
    long sizeBytes,
    String sha256,
    Instant uploadedAt) {

  public static ApplicationEvidenceFileResponse from(EvidenceFile f) {
    return new ApplicationEvidenceFileResponse(
        f.fileId(),
        f.slot(),
        f.version(),
        f.contentType(),
        f.sizeBytes(),
        f.sha256(),
        f.uploadedAt());
  }
}
