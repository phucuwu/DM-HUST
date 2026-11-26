package vn.edu.hust.dmhust.modules.student.api.response;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.HistoryEntryResult;

public record HistoryEntryResponse(
    Instant occurredAt,
    String event,
    String actorRole,
    List<HistoryChangeResponse> changes,
    String reason) {

  public HistoryEntryResponse {
    changes = changes == null ? List.of() : List.copyOf(changes);
  }

  public static HistoryEntryResponse from(HistoryEntryResult result) {
    return new HistoryEntryResponse(
        result.occurredAt(),
        result.event(),
        result.actorRole(),
        result.changes().stream()
            .map(c -> new HistoryChangeResponse(c.field(), c.oldValue(), c.newValue()))
            .toList(),
        result.reason());
  }
}
