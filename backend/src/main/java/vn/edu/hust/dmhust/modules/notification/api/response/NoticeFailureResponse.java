package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.application.port.read.FailureRow;

/** A failure-queue entry (http-api §4). It never carries an email address. */
@Schema(name = "NoticeFailure")
public record NoticeFailureResponse(
    @Schema(description = "The failed delivery; the id to retry.") UUID id,
    @Schema(description = "The notice's kind.") String kind,
    String recordType,
    String recordRef,
    @Schema(description = "Attempts made.") int attempts,
    @Schema(description = "Coarse failure class of the last attempt, for example CONNECT.")
        String lastErrorClass,
    @Schema(description = "When the delivery failed for good.") Instant failedAt) {

  public static NoticeFailureResponse from(FailureRow row) {
    return new NoticeFailureResponse(
        row.deliveryId(),
        row.noticeKind().name(),
        row.recordType(),
        row.recordRef(),
        row.attempts(),
        row.lastErrorClass(),
        row.failedAt());
  }
}
