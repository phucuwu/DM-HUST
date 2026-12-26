package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.AllocationCandidatesResult;

/** {@code AllocationCandidatePage}: the common page plus the room and the first who qualifies. */
public record AllocationCandidatePageResponse(
    RoomLabelResponse room,
    Instant evaluatedAt,
    UUID firstQualifyingApplicationId,
    List<AllocationCandidateResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {

  public AllocationCandidatePageResponse {
    items = List.copyOf(items);
  }

  public static AllocationCandidatePageResponse from(AllocationCandidatesResult result) {
    return new AllocationCandidatePageResponse(
        RoomLabelResponse.from(result.room()),
        result.evaluatedAt(),
        result.firstQualifying(),
        result.items().stream().map(AllocationCandidateResponse::from).toList(),
        result.page(),
        result.size(),
        result.total(),
        Math.toIntExact(Math.ceilDiv(result.total(), (long) result.size())));
  }
}
