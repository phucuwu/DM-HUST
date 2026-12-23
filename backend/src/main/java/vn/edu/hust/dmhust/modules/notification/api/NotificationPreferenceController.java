package vn.edu.hust.dmhust.modules.notification.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.notification.api.request.NotificationPreferenceRequest;
import vn.edu.hust.dmhust.modules.notification.api.response.NotificationPreferenceResponse;
import vn.edu.hust.dmhust.modules.notification.application.preference.ManagePreferenceHandler;
import vn.edu.hust.dmhust.modules.notification.application.preference.ReadPreferenceHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * The signed-in student's own business-email preference (S2-F17 contract http-api §1). There is no
 * path parameter: the account is always the caller's.
 */
@RestController
@Tag(name = "notification-preference-controller")
public class NotificationPreferenceController {

  private final ReadPreferenceHandler read;
  private final ManagePreferenceHandler manage;

  public NotificationPreferenceController(
      ReadPreferenceHandler read, ManagePreferenceHandler manage) {
    this.read = read;
    this.manage = manage;
  }

  /** Own preference; {@code true} when the student never chose. */
  @Operation(
      operationId = "getOwnNotificationPreference",
      summary = "Read own business-email preference")
  @GetMapping("/api/me/notification-preference")
  // TRACE: US-S2-F17-003 AC-S2-F17-003-03
  public ApiResponse<NotificationPreferenceResponse> get() {
    return ApiResponse.ok(new NotificationPreferenceResponse(read.businessEmails()));
  }

  /** Changes own preference; idempotent. It applies to later notices only. */
  @Operation(
      operationId = "changeOwnNotificationPreference",
      summary = "Change own business-email preference")
  @PutMapping("/api/me/notification-preference")
  // TRACE: US-S2-F17-003 AC-S2-F17-003-02 AC-S2-F17-003-03
  public ApiResponse<NotificationPreferenceResponse> change(
      @Valid @RequestBody NotificationPreferenceRequest request) {
    return ApiResponse.ok(
        new NotificationPreferenceResponse(manage.change(request.businessEmails())));
  }
}
