package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;

/** One entry of the residency history; the value maps are set on corrections and reversals. */
public record ResidencyEventResponse(
    UUID id,
    UUID assignmentId,
    UUID stayId,
    Long stayRevision,
    String type,
    Instant effectiveAt,
    Instant recordedAt,
    UUID actorAccountId,
    String reason,
    UUID targetEventId,
    UUID linkedEventId,
    Map<String, String> oldValues,
    Map<String, String> newValues) {

  public ResidencyEventResponse {
    oldValues = oldValues == null ? null : Map.copyOf(oldValues);
    newValues = newValues == null ? null : Map.copyOf(newValues);
  }

  public static ResidencyEventResponse from(ResidencyEvent event) {
    return new ResidencyEventResponse(
        event.id(),
        event.assignmentId(),
        event.stayId(),
        event.stayRevision(),
        event.type().name(),
        event.effectiveAt(),
        event.recordedAt(),
        event.actorAccountId(),
        event.reason(),
        event.targetEventId(),
        event.linkedEventId(),
        event.oldValues(),
        event.newValues());
  }
}
