package vn.edu.hust.dmhust.modules.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.api.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.api.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.IdentityStatements;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityException;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.web.ApiError;

/**
 * A user changes their own password (DEC BQ-27b; research B11), in one transaction: lock the
 * account {@code FOR UPDATE}, verify the current password, store the new hash, clear the
 * forced-change flag, and revoke every other session with its refresh tokens. The current session
 * keeps working. A sign-in that checked the old password meanwhile is refused, because it re-reads
 * the hash under a share lock.
 *
 * <p>{@code [ENG]} A wrong current password is 400 {@code VALIDATION_FAILED} on {@code
 * currentPassword}: the caller is signed in, so 401 would wrongly say the session ended.
 */
// TRACE: US-S1-F02-012 AC-S1-F02-012-01 AC-S1-F02-012-02 AC-S1-F02-012-03
@Service
public class ChangePassword {

  static final String EVENT = "PASSWORD_CHANGED";
  static final String REASON = "PASSWORD_CHANGED";

  private final IdentityQueries identity;
  private final IdentityStatements statements;
  private final PasswordPolicy policy;
  private final PasswordHasher hasher;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-012 AC-S1-F02-012-01 AC-S1-F02-012-02 AC-S1-F02-012-03
  public ChangePassword(
      IdentityQueries identity,
      IdentityStatements statements,
      PasswordPolicy policy,
      PasswordHasher hasher,
      IdentityAuditEvents audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.statements = statements;
    this.policy = policy;
    this.hasher = hasher;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  public void change(String currentPassword, String newPassword) {
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() -> new IdentityException(IdentityErrorCode.AUTH_REQUIRED));
    validate(currentPassword, newPassword);
    String newHash = hasher.hash(newPassword);
    transaction.executeWithoutResult(status -> {
      String stored =
          statements
              .lockPasswordHash(account.accountId())
              .orElseThrow(() -> new IdentityException(IdentityErrorCode.AUTH_REQUIRED));
      if (!hasher.matches(currentPassword, stored)) {
        throw IdentityException.validation(
            List.of(
                new ApiError.FieldError(
                    "currentPassword", "INCORRECT", "The current password is incorrect.")));
      }
      Instant now = clock.instant();
      statements.setPassword(account.accountId(), newHash, false, account.accountId(), now);
      int revoked =
          statements.revokeSessionsExcept(account.accountId(), account.sessionId(), REASON, now);
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("otherSessionsRevoked", revoked);
      values.put("forcedChange", false);
      audit.record(
          AuditEntry.byUser(
              account.accountId(),
              EVENT,
              "USER_ACCOUNT",
              account.accountId().toString(),
              null,
              values));
    });
  }

  private void validate(String currentPassword, String newPassword) {
    List<ApiError.FieldError> details = new ArrayList<>();
    if (currentPassword == null || currentPassword.isEmpty()) {
      details.add(new ApiError.FieldError("currentPassword", "REQUIRED", "Is required."));
    }
    if (newPassword == null || newPassword.isEmpty()) {
      details.add(new ApiError.FieldError("newPassword", "REQUIRED", "Is required."));
    } else {
      for (PasswordPolicy.Violation violation : policy.violations(newPassword)) {
        details.add(
            new ApiError.FieldError(
                "newPassword", violation.name(), "Does not meet the password policy."));
      }
    }
    if (!details.isEmpty()) {
      throw IdentityException.validation(details);
    }
  }
}
