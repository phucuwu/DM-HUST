package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.domain.EvidenceRef;

/** One review decision; {@code decidedBy} is null for the automatic rejection. */
public record ApplicationReviewRow(
    UUID id,
    long revision,
    String result,
    String reason,
    int disabilityPoint,
    int hardshipPoint,
    List<EvidenceRef> evidenceRefs,
    UUID decidedBy,
    Instant decidedAt,
    Instant appealOpenUntil,
    UUID viaAppealId) {

  public ApplicationReviewRow {
    evidenceRefs = List.copyOf(evidenceRefs);
  }

  public int score() {
    return disabilityPoint + hardshipPoint;
  }
}
