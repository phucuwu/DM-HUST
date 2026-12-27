package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.AllocationCandidatesResult;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;

/** {@code AllocationCandidate}: a queued application evaluated for one room. */
public record AllocationCandidateResponse(
    UUID applicationId,
    long applicationRevision,
    String reference,
    int position,
    int score,
    Instant applicationTime,
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    Instant allocationClosesAt,
    StudentLabelResponse student,
    String result,
    String skipReason) {

  static AllocationCandidateResponse from(AllocationCandidatesResult.Candidate candidate) {
    var ranked = candidate.ranked();
    return new AllocationCandidateResponse(
        ranked.applicationId(),
        ranked.revision(),
        ranked.reference(),
        ranked.position(),
        ranked.score(),
        ranked.applicationTime(),
        ranked.stayStart(),
        ranked.stayEnd(),
        ranked.preferences(),
        ranked.allocationClosesAt(),
        StudentLabelResponse.from(candidate.student()),
        candidate.skipReason().isEmpty() ? "QUALIFIES" : "SKIPPED",
        candidate.skipReason().map(SkipReason::name).orElse(null));
  }
}
