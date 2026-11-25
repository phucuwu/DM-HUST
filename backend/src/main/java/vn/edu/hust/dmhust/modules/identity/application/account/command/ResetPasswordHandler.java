package vn.edu.hust.dmhust.modules.identity.application.account.command;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.TemporaryPasswordGenerator;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountSecurityRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * A System Administrator resets another account's password (DEC BQ-27c): a generated temporary
 * password, shown once and never stored in clear or audited; the target must change it at the next
 * sign-in; every target session is revoked in the same transaction. An administrator cannot reset
 * their own password this way, and no operation reads an existing password.
 */
// TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
@Service
public class ResetPasswordHandler {

  public static final String EVENT = "PASSWORD_RESET";
  public static final String REASON = "PASSWORD_RESET";

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountSecurityRepository statements;
  private final SessionWriteRepository sessions;
  private final PasswordHashing hasher;
  private final TemporaryPasswordGenerator generator;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
  public ResetPasswordHandler(
      IdentityQueries identity,
      Permissions permissions,
      AccountSecurityRepository statements,
      SessionWriteRepository sessions,
      PasswordHashing hasher,
      TemporaryPasswordGenerator generator,
      IdentityAuditEvents audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.statements = statements;
    this.sessions = sessions;
    this.hasher = hasher;
    this.generator = generator;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * @return the temporary password, to be shown once
   */
  public String reset(UUID targetId) {
    permissions.require(Operation.PASSWORD_RESET);
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    if (admin.accountId().equals(targetId)) {
      throw IdentityErrorCode.FORBIDDEN.toException();
    }
    String temporary = generator.generate();
    String hash = hasher.hash(temporary);
    transaction.executeWithoutResult(status -> {
      if (statements.lockPasswordHash(targetId).isEmpty()) {
        throw DomainException.notFound();
      }
      Instant now = clock.instant();
      statements.setPassword(targetId, hash, true, admin.accountId(), now);
      int revoked = sessions.revokeSessions(targetId, REASON, now);
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("forcedChange", true);
      values.put("sessionsRevoked", revoked);
      audit.record(
          AuditEntry.byUser(
              admin.accountId(), EVENT, "USER_ACCOUNT", targetId.toString(), null, values));
    });
    return temporary;
  }
}
