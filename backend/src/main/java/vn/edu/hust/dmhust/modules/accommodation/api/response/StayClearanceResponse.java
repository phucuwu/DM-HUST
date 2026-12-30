package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceResult;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceEvaluation;

/**
 * {@code Clearance} of http-api.md (T-17). Of the finance result it shows the blocking categories
 * and the reference time only ([DEC3] BA-9); both are null before the first evaluation.
 */
public record StayClearanceResponse(
    UUID id,
    UUID stayId,
    String status,
    Instant openedAt,
    List<String> blockingCategories,
    Instant referenceTime,
    Instant finalizedAt,
    RoomLabelResponse room,
    StudentLabelResponse student) {

  public StayClearanceResponse {
    blockingCategories = blockingCategories == null ? null : List.copyOf(blockingCategories);
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-05
  public static StayClearanceResponse from(ClearanceResult result) {
    var clearance = result.row().clearance();
    ClearanceEvaluation evaluation = clearance.evaluation();
    return new StayClearanceResponse(
        clearance.id(),
        clearance.stayId(),
        clearance.status().name(),
        clearance.openedAt(),
        evaluation == null ? null : evaluation.blocks().stream().map(Enum::name).toList(),
        evaluation == null ? null : evaluation.referenceAt(),
        clearance.finalizedAt(),
        RoomLabelResponse.from(result.room()),
        StudentLabelResponse.from(result.student()));
  }
}
