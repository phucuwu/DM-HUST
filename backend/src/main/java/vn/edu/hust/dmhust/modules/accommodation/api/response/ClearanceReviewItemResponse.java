package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceReviewItemResult;

/** {@code ClearanceReviewItem} of http-api.md (T-18, T-19); no finance identifier or amount. */
public record ClearanceReviewItemResponse(
    UUID id,
    UUID clearanceId,
    UUID stayId,
    Instant raisedAt,
    List<String> blockingCategories,
    Instant resolvedAt,
    UUID resolvedBy,
    String note,
    RoomLabelResponse room,
    StudentLabelResponse student) {

  public ClearanceReviewItemResponse {
    blockingCategories = List.copyOf(blockingCategories);
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-07 AC-S2-F14-006-08
  public static ClearanceReviewItemResponse from(ClearanceReviewItemResult result) {
    var item = result.row().item();
    return new ClearanceReviewItemResponse(
        item.id(),
        item.clearanceId(),
        result.row().stayId(),
        item.raisedAt(),
        item.blocks().stream().map(Enum::name).toList(),
        item.resolvedAt(),
        item.resolvedBy(),
        item.note(),
        RoomLabelResponse.from(result.room()),
        StudentLabelResponse.from(result.student()));
  }
}
