package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One retained calculation of an intake's ranking: its policy and its inputs, in the order they
 * gave (BR-S2-APP-01, 006-05). It is history; the live queue is derived from current rows.
 */
public record QueueCalculation(
    UUID id,
    Instant calculatedAt,
    QueueTrigger trigger,
    UUID intakeId,
    String policy,
    List<QueueEntry> entries) {

  public QueueCalculation {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(calculatedAt, "calculatedAt");
    Objects.requireNonNull(trigger, "trigger");
    Objects.requireNonNull(intakeId, "intakeId");
    Objects.requireNonNull(policy, "policy");
    entries = List.copyOf(entries);
  }

  /** Ranks {@code candidates} with the one queue order. */
  // TRACE: US-S2-F13-006 AC-S2-F13-006-02 AC-S2-F13-006-05
  public static QueueCalculation of(
      Instant now,
      QueueTrigger trigger,
      UUID intakeId,
      String policy,
      Collection<QueueEntry> candidates) {
    return new QueueCalculation(
        UUID.randomUUID(), now, trigger, intakeId, policy, QueueOrder.rank(candidates));
  }
}
