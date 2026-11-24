package vn.edu.hust.dmhust.modules.student.api;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.dmhust.modules.student.application.history.query.ReadOwnHistoryHandler;

public record HistoryEntryResponse(
    Instant occurredAt, String event, String actorRole, List<Change> changes, String reason) {
  public record Change(String field, String oldValue, String newValue) {}

  public static HistoryEntryResponse from(ReadOwnHistoryHandler.HistoryEntry result) {
    return new HistoryEntryResponse(
        result.occurredAt(),
        result.event(),
        result.actorRole(),
        result.changes().stream()
            .map(c -> new Change(c.field(), c.oldValue(), c.newValue()))
            .toList(),
        result.reason());
  }
}
