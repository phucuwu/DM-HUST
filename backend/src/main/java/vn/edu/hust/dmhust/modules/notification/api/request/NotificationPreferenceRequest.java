package vn.edu.hust.dmhust.modules.notification.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * The student's choice of business emails (contracts/http-api.md §1). A missing value is 400 {@code
 * VALIDATION_FAILED}.
 *
 * @param businessEmails whether DMS emails notices and reminders
 */
@Schema(name = "NotificationPreferenceRequest")
public record NotificationPreferenceRequest(
    @NotNull
        @JsonDeserialize(using = StrictBooleanDeserializer.class)
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        Boolean businessEmails) {}
