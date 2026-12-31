package vn.edu.hust.dmhust.modules.identity.application.account;

import java.util.ArrayList;
import java.util.List;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** The field checks and refusal of a password change by the account owner. */
final class PasswordChangeChecks {

  private PasswordChangeChecks() {}

  static void validate(PasswordPolicy policy, String currentPassword, String newPassword) {
    List<ValidationError> details = new ArrayList<>();
    if (currentPassword == null || currentPassword.isEmpty()) {
      details.add(new ValidationError("currentPassword", "REQUIRED", "Is required."));
    } else if (PasswordPolicy.length(currentPassword) > PasswordPolicy.MAX_LENGTH) {
      // No stored password is longer (contract maxLength 64): refused before Argon2id hashing.
      details.add(new ValidationError("currentPassword", "TOO_LONG", "Is too long."));
    }
    if (newPassword == null || newPassword.isEmpty()) {
      details.add(new ValidationError("newPassword", "REQUIRED", "Is required."));
    } else {
      for (PasswordPolicy.Violation violation : policy.violations(newPassword)) {
        details.add(
            new ValidationError(
                "newPassword", violation.name(), "Does not meet the password policy."));
      }
    }
    if (!details.isEmpty()) {
      throw IdentityErrorCode.validation(details);
    }
  }

  static DomainException incorrectCurrentPassword() {
    return IdentityErrorCode.validation(
        List.of(
            new ValidationError(
                "currentPassword", "INCORRECT", "The current password is incorrect.")));
  }
}
