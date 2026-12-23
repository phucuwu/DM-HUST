package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** The delivery after a retry: PENDING when queued again, else its unchanged status. */
@Schema(name = "NoticeFailureRetry")
public record NoticeFailureRetryResponse(
    UUID id,
    @Schema(
            description = "PENDING when queued for one more attempt; otherwise the current status.",
            allowableValues = {"PENDING", "SENT", "FAILED", "SUPPRESSED"})
        String status) {}
