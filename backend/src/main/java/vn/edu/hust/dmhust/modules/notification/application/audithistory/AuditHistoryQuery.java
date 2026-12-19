package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.time.Instant;
import java.util.UUID;

/**
 * An audit-history search. {@code domain} is {@code FINANCE} or {@code ACCOMMODATION}; the other
 * filters are optional ({@code null}). {@code cursor} is the {@code nextCursor} of the previous
 * page, {@code null} for the first page; {@code size} is {@code null} for the default.
 */
public record AuditHistoryQuery(
    String domain,
    String recordType,
    String recordRef,
    String eventType,
    UUID actorId,
    Instant from,
    Instant to,
    String cursor,
    Integer size) {}
