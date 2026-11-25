package vn.edu.hust.dmhust.modules.identity.application.account.command;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountLifecycleRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountNotFoundException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Deactivation with the last-administrator guard (US-S1-F02-008; ERD1 §11; FND-31). At READ
 * COMMITTED, the transaction locks the SYSTEM_ADMINISTRATOR {@code role} row {@code FOR UPDATE}, so
 * every deactivation that could remove an administrator runs one at a time; it then locks the
 * target and, when the target is an Active administrator, counts the other Active ones afresh. Two
 * administrators deactivating each other at once therefore cannot both succeed. The account and its
 * sessions change in the same transaction; a rejection is audited after the rollback.
 *
 * <p>{@code [ENG]} Both outcomes are audited as {@code ACCOUNT_DEACTIVATED} (SUCCESS or REJECTED
 * with the reason {@code LAST_ADMINISTRATOR}); data-model.md names no event for deactivation, which
 * S1-F03 owns.
 */
// TRACE: US-S1-F02-008 AC-S1-F02-008-01 AC-S1-F02-008-02 BR-AUTH-63 BR-AUTH-64 BR-AUTH-67
@Service
public class AdministratorGuardHandler implements AccountLifecycle {

  public static final String EVENT = "ACCOUNT_DEACTIVATED";
  public static final String REASON = "DEACTIVATED";

  private final AccountLifecycleRepository accounts;
  private final SessionWriteRepository statements;
  private final IdentityAuditEvents audit;
  private final AuditedOperations audited;
  private final Clock clock;

  // TRACE: US-S1-F02-008 AC-S1-F02-008-01 AC-S1-F02-008-02 BR-AUTH-63 BR-AUTH-64 BR-AUTH-67
  public AdministratorGuardHandler(
      AccountLifecycleRepository accounts,
      SessionWriteRepository statements,
      IdentityAuditEvents audit,
      AuditedOperations audited,
      Clock clock) {
    this.accounts = accounts;
    this.statements = statements;
    this.audit = audit;
    this.audited = audited;
    this.clock = clock;
  }

  @Override
  public boolean deactivate(UUID actor, UUID target) {
    return audited.run(
        () -> deactivateOnce(actor, target),
        failure ->
            failure instanceof DomainException e
                    && IdentityErrorCode.LAST_ADMINISTRATOR.name().equals(e.code())
                ? Optional.of(
                    new AuditedOperations.Rejection(
                        AuditEntry.byUser(
                            actor, EVENT, "USER_ACCOUNT", target.toString(), null, null),
                        IdentityErrorCode.LAST_ADMINISTRATOR.name()))
                : Optional.empty());
  }

  private boolean deactivateOnce(UUID actor, UUID target) {
    accounts.lockAdministratorRole();
    boolean active;
    try {
      active = accounts.lockActive(target);
    } catch (AccountNotFoundException e) {
      throw DomainException.notFound();
    }
    if (!active) {
      return false; // already Inactive: nothing to do
    }
    if (accounts.isAdministrator(target) && accounts.otherActiveAdministrators(target) == 0) {
      throw IdentityErrorCode.LAST_ADMINISTRATOR.toException();
    }
    Instant now = clock.instant();
    accounts.deactivate(actor, target, now);
    int revoked = statements.revokeSessions(target, REASON, now);
    audit.record(
        AuditEntry.byUser(
            actor,
            EVENT,
            "USER_ACCOUNT",
            target.toString(),
            Map.of("active", true),
            Map.of("active", false, "sessionsRevoked", revoked)));
    return true;
  }

  /**
   * Reactivation (PR-AUTH-05; BR-AUTH-36 to 40; S1-F02 T099). Locks the account {@code FOR UPDATE};
   * an Active account is left alone. No session is created and roles are untouched, so the account
   * signs in again with its own credentials.
   */
  // TRACE: US-S1-F03-004 AC-S1-F03-004-03 BR-AUTH-36 BR-AUTH-37 BR-AUTH-38 BR-AUTH-39 BR-AUTH-40
  @Override
  public boolean reactivate(UUID actor, UUID target) {
    return audited.run(() -> reactivateOnce(actor, target), failure -> Optional.empty());
  }

  private boolean reactivateOnce(UUID actor, UUID target) {
    boolean active;
    try {
      active = accounts.lockActive(target);
    } catch (AccountNotFoundException e) {
      throw DomainException.notFound();
    }
    if (active) {
      return false; // already Active: nothing to do
    }
    Instant now = clock.instant();
    accounts.reactivate(actor, target, now);
    audit.record(
        AuditEntry.byUser(
            actor,
            IdentityAuditEvents.ACCOUNT_REACTIVATED,
            "USER_ACCOUNT",
            target.toString(),
            Map.of("active", false),
            Map.of("active", true)));
    return true;
  }
}
