package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/**
 * One page of the ranked queue evaluated for a room at {@code evaluatedAt}. {@code firstQualifying}
 * is taken over the whole queue; null when nobody qualifies.
 */
public record AllocationCandidatesResult(
    RoomLabel room,
    Instant evaluatedAt,
    UUID firstQualifying,
    List<Candidate> items,
    int page,
    int size,
    long total) {

  /** A candidate and why they do not qualify; empty when they do. */
  public record Candidate(
      RankedCandidate ranked, StudentLabel student, Optional<SkipReason> skipReason) {}

  public AllocationCandidatesResult {
    items = List.copyOf(items);
  }
}
