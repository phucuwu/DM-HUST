package vn.edu.hust.dmhust.modules.identity.application.auth.command;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountSecurityRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.ValidationError;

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
public class ChangePasswordHandler {

  public static final String EVENT = "PASSWORD_CHANGED";
  public static final String REASON = "PASSWORD_CHANGED";

  private final IdentityQueries identity;
  private final AccountSecurityRepository statements;
  private final SessionWriteRepository sessions;
  private final PasswordPolicy policy;
  private final PasswordHashing hasher;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-012 AC-S1-F02-012-01 AC-S1-F02-012-02 AC-S1-F02-012-03
  public ChangePasswordHandler(
      IdentityQueries identity,
      AccountSecurityRepository statements,
      SessionWriteRepository sessions,
      PasswordPolicy policy,
      PasswordHashing hasher,
      IdentityAuditEvents audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.statements = statements;
    this.sessions = sessions;
    this.policy = policy;
    this.hasher = hasher;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  public void change(String currentPassword, String newPassword) {
    CurrentAccount account =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    validate(currentPassword, newPassword);
    String newHash = hasher.hash(newPassword);
    transaction.executeWithoutResult(status -> {
      String stored =
          statements
              .lockPasswordHash(account.accountId())
              .orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
      if (!hasher.matches(currentPassword, stored)) {
        throw IdentityErrorCode.validation(
            List.of(
                new ValidationError(
                    "currentPassword", "INCORRECT", "The current password is incorrect.")));
      }
      Instant now = clock.instant();
      statements.setPassword(account.accountId(), newHash, false, account.accountId(), now);
      int revoked =
          sessions.revokeSessionsExcept(account.accountId(), account.sessionId(), REASON, now);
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
}
