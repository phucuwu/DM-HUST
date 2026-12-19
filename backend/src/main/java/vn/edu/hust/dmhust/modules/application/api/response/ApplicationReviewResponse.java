package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationReviewRow;

/**
 * One review decision; {@code decidedBy} is null for the automatic rejection (http-api.md, "Staff
 * DTOs (S4)").
 */
@Schema(name = "ApplicationReview")
public record ApplicationReviewResponse(
    UUID id,
    long revision,
    String result,
    String reason,
    int disabilityPoint,
    int hardshipPoint,
    int score,
    List<EvidenceRefResponse> evidenceRefs,
    UUID decidedBy,
    Instant decidedAt,
    Instant appealOpenUntil,
    UUID viaAppealId) {

  public ApplicationReviewResponse {
    evidenceRefs = List.copyOf(evidenceRefs);
  }

  static ApplicationReviewResponse from(ApplicationReviewRow r) {
    return new ApplicationReviewResponse(
        r.id(),
        r.revision(),
        r.result(),
        r.reason(),
        r.disabilityPoint(),
        r.hardshipPoint(),
        r.score(),
        r.evidenceRefs().stream()
            .map(e -> new EvidenceRefResponse(e.fileId(), e.version()))
            .toList(),
        r.decidedBy(),
        r.decidedAt(),
        r.appealOpenUntil(),
        r.viaAppealId());
  }
}
