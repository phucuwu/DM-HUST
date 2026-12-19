package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.application.port.read.NoticeRow;

/** One notice in the inbox: a kind code and a link target, never free text. */
@Schema(name = "Notice")
public record NoticeResponse(
    UUID id, String kind, String recordType, String recordRef, Instant createdAt, boolean read) {

  public static NoticeResponse from(NoticeRow row) {
    return new NoticeResponse(
        row.id(),
        row.kind(),
        row.recordType(),
        row.recordRef(),
        row.createdAt(),
        row.readAt() != null);
  }
}
