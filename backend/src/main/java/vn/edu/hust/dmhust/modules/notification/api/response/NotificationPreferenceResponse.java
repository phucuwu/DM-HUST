package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The student's business-email preference; true unless they opted out.
 *
 * @param businessEmails whether DMS emails notices and reminders
 */
@Schema(name = "NotificationPreferenceResponse")
public record NotificationPreferenceResponse(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean businessEmails) {}
