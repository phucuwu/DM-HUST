package vn.edu.hust.dmhust.modules.identity.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryRow;
import vn.edu.hust.dmhust.modules.identity.application.staff.StaffAccountResult;

/**
 * A Staff account (S2-F12 N-1 to N-3). {@code temporaryPassword} and {@code expiresAt} appear only
 * in the creation response, once.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StaffAccountResponse(
    UUID accountId,
    String fullName,
    String email,
    List<String> roles,
    String status,
    Boolean changed,
    String temporaryPassword,
    String expiresAt) {

  public StaffAccountResponse {
    roles = roles == null ? null : List.copyOf(roles);
  }

  public static StaffAccountResponse created(StaffAccountResult result) {
    return new StaffAccountResponse(
        result.accountId(),
        result.fullName(),
        result.email(),
        result.roles(),
        "ACTIVE",
        null,
        result.temporaryPassword(),
        result.expiresAt().toString());
  }

  public static StaffAccountResponse rolesChanged(StaffAccountResult result) {
    return new StaffAccountResponse(
        result.accountId(),
        null,
        null,
        result.roles(),
        result.active() ? "ACTIVE" : "INACTIVE",
        result.changed(),
        null,
        null);
  }

  public static StaffAccountResponse listed(StaffDirectoryRow row) {
    return new StaffAccountResponse(
        row.id(),
        row.fullName(),
        row.email(),
        row.roles(),
        row.active() ? "ACTIVE" : "INACTIVE",
        null,
        null,
        null);
  }
}
