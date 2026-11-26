package vn.edu.hust.dmhust.modules.student.application.studentprofile;

import java.time.Instant;
import java.util.List;

/** {@code HistoryEntry} of the contract. */
public record HistoryEntryResult(
    Instant occurredAt,
    String event,
    String actorRole,
    List<HistoryChangeResult> changes,
    String reason) {

  public HistoryEntryResult {
    changes = changes == null ? List.of() : List.copyOf(changes);
  }
}
