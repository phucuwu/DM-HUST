package vn.edu.hust.dmhust.modules.notification.application.port.read;

import java.time.Instant;
import java.util.UUID;

/** One notice as its recipient sees it; {@code readAt} is null while Unread. */
public record NoticeRow(
    UUID id, String kind, String recordType, String recordRef, Instant createdAt, Instant readAt) {}
