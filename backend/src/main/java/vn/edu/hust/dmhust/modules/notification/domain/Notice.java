package vn.edu.hust.dmhust.modules.notification.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A recipient-specific notice of one recorded outcome. It holds a kind code and a link target,
 * never free text, an amount or a reason (AC-S2-F17-001-05; research R-05).
 */
// TRACE: US-S2-F17-001 AC-S2-F17-001-05
public record Notice(
    UUID id,
    UUID recipientAccountId,
    NoticeSource source,
    String sourceEventId,
    NoticeKind kind,
    String recordType,
    String recordRef,
    Optional<String> correctsEventId,
    OwningTeam owningTeam,
    Instant outcomeRecordedAt,
    Instant createdAt,
    Optional<Instant> readAt) {

  public Notice {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(recipientAccountId, "recipientAccountId");
    Objects.requireNonNull(source, "source");
    Objects.requireNonNull(sourceEventId, "sourceEventId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(recordType, "recordType");
    Objects.requireNonNull(recordRef, "recordRef");
    Objects.requireNonNull(correctsEventId, "correctsEventId");
    Objects.requireNonNull(owningTeam, "owningTeam");
    Objects.requireNonNull(outcomeRecordedAt, "outcomeRecordedAt");
    Objects.requireNonNull(createdAt, "createdAt");
    Objects.requireNonNull(readAt, "readAt");
  }
}
