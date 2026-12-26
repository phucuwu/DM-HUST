package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * One residency fact, appended and never changed (data-model §3).
 *
 * @param stayId the stay, with its revision after this event; both null before arrival
 * @param targetEventId the event a correction or reversal is about
 * @param linkedEventId the other half of a transfer or continuation
 * @param oldValues what a correction or reversal replaced, and {@code newValues} what it set; null
 *     for every other type
 */
public record ResidencyEvent(
    UUID id,
    UUID assignmentId,
    UUID stayId,
    Long stayRevision,
    Type type,
    Instant effectiveAt,
    Instant recordedAt,
    UUID actorAccountId,
    String reason,
    UUID targetEventId,
    UUID linkedEventId,
    Map<String, String> oldValues,
    Map<String, String> newValues) {

  /** Every event type of the changeset {@code accommodation-012}. */
  public enum Type {
    ALLOCATED,
    CHECKED_IN,
    TRANSFERRED_OUT,
    TRANSFERRED_IN,
    CONTINUED_OUT,
    CONTINUED_IN,
    CHECKED_OUT,
    CANCELLED,
    CORRECTED,
    REVERSED
  }

  public ResidencyEvent {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(assignmentId, "assignmentId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(effectiveAt, "effectiveAt");
    Objects.requireNonNull(recordedAt, "recordedAt");
    Objects.requireNonNull(actorAccountId, "actorAccountId");
    if ((stayId == null) != (stayRevision == null)) {
      throw new IllegalArgumentException("stayId and stayRevision are set together");
    }
    oldValues = oldValues == null ? null : Map.copyOf(oldValues);
    newValues = newValues == null ? null : Map.copyOf(newValues);
  }

  /** An allocation takes effect when it is recorded. */
  public static ResidencyEvent allocated(UUID id, UUID assignmentId, Instant at, UUID actor) {
    return beforeArrival(id, assignmentId, Type.ALLOCATED, at, at, actor, null);
  }

  /** The end of a reservation before arrival; the assignment has no stay. */
  public static ResidencyEvent cancelled(
      UUID id, UUID assignmentId, Instant at, Instant recordedAt, UUID actor, String reason) {
    return beforeArrival(id, assignmentId, Type.CANCELLED, at, recordedAt, actor, reason);
  }

  /** An arrival, move or departure of {@code stay}, which is already at this event's revision. */
  public static ResidencyEvent ofStay(
      UUID id,
      UUID assignmentId,
      ResidencyStay stay,
      Type type,
      Instant at,
      Instant recordedAt,
      UUID actor,
      String reason,
      UUID linkedEventId) {
    return new ResidencyEvent(
        id,
        assignmentId,
        stay.id(),
        stay.revision(),
        type,
        at,
        recordedAt,
        actor,
        reason,
        null,
        linkedEventId,
        null,
        null);
  }

  /**
   * The correction or reversal of {@code target}. {@code stay} is null when the target has none;
   * otherwise it is already at this event's revision.
   */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01 AC-S2-F14-007-04
  public static ResidencyEvent about(
      UUID id,
      ResidencyEvent target,
      ResidencyStay stay,
      Type type,
      Instant at,
      Instant recordedAt,
      UUID actor,
      String reason,
      Map<String, String> oldValues,
      Map<String, String> newValues) {
    return new ResidencyEvent(
        id,
        target.assignmentId(),
        stay == null ? null : stay.id(),
        stay == null ? null : stay.revision(),
        type,
        at,
        recordedAt,
        actor,
        reason,
        target.id(),
        null,
        oldValues,
        newValues);
  }

  private static ResidencyEvent beforeArrival(
      UUID id,
      UUID assignmentId,
      Type type,
      Instant at,
      Instant recordedAt,
      UUID actor,
      String reason) {
    return new ResidencyEvent(
        id, assignmentId, null, null, type, at, recordedAt, actor, reason, null, null, null, null);
  }
}
