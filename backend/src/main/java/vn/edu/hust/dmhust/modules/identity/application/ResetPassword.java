package vn.edu.hust.dmhust.modules.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.hust.dmhust.modules.identity.api.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.api.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.api.Operation;
import vn.edu.hust.dmhust.modules.identity.domain.OperationPermissions;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.IdentityStatements;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityException;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * A System Administrator resets another account's password (DEC BQ-27c): a generated temporary
 * password, shown once and never stored in clear or audited; the target must change it at the next
 * sign-in; every target session is revoked in the same transaction. An administrator cannot reset
 * their own password this way, and no operation reads an existing password.
 */
// TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
@Service
public class ResetPassword {

  static final String EVENT = "PASSWORD_RESET";
  static final String REASON = "PASSWORD_RESET";

  private final IdentityQueries identity;
  private final IdentityStatements statements;
  private final PasswordHasher hasher;
  private final TemporaryPasswordGenerator generator;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
  public ResetPassword(
      IdentityQueries identity,
      IdentityStatements statements,
      PasswordHasher hasher,
      TemporaryPasswordGenerator generator,
      IdentityAuditEvents audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.statements = statements;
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
    CurrentAccount admin =
        identity
            .current()
            .orElseThrow(() -> new IdentityException(IdentityErrorCode.AUTH_REQUIRED));
    if (!OperationPermissions.allows(admin.roles(), Operation.PASSWORD_RESET)
        || admin.accountId().equals(targetId)) {
      throw new IdentityException(IdentityErrorCode.FORBIDDEN);
    }
    String temporary = generator.generate();
    String hash = hasher.hash(temporary);
    transaction.executeWithoutResult(status -> {
      if (statements.lockPasswordHash(targetId).isEmpty()) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
      }
      Instant now = clock.instant();
      statements.setPassword(targetId, hash, true, admin.accountId(), now);
      int revoked = statements.revokeSessions(targetId, REASON, now);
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
