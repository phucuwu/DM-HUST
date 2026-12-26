package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One residency fact, appended and never changed (data-model §3). S3 writes {@code ALLOCATED} only;
 * a pre-arrival event has no stay.
 */
public record ResidencyEvent(
    UUID id,
    UUID assignmentId,
    Type type,
    Instant effectiveAt,
    Instant recordedAt,
    UUID actorAccountId) {

  /** The event types S3 writes; the changeset lists every type of the later slices. */
  public enum Type {
    ALLOCATED
  }

  public ResidencyEvent {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(assignmentId, "assignmentId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(effectiveAt, "effectiveAt");
    Objects.requireNonNull(recordedAt, "recordedAt");
    Objects.requireNonNull(actorAccountId, "actorAccountId");
  }

  /** An allocation takes effect when it is recorded. */
  public static ResidencyEvent allocated(UUID id, UUID assignmentId, Instant at, UUID actor) {
    return new ResidencyEvent(id, assignmentId, Type.ALLOCATED, at, at, actor);
  }
}
