package vn.edu.hust.dmhust.modules.finance.application.authorization;

import java.util.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.identity.contract.*;

/** Fresh Finance role/status guard for commands inside the caller's write transaction. */
@Service
public class FinanceActorGuard {
  private static final Set<Operation> MUTATIONS =
      EnumSet.of(
          Operation.FINANCE_METER_MANAGE,
          Operation.FINANCE_READING_MANAGE,
          Operation.FINANCE_READING_ACCEPT,
          Operation.FINANCE_TARIFF_MANAGE,
          Operation.FINANCE_BILLING_PREPARE,
          Operation.FINANCE_BILLING_ISSUE,
          Operation.FINANCE_CHARGE_ADJUST,
          Operation.FINANCE_EVIDENCE_MANAGE,
          Operation.FINANCE_PAYMENT_REVIEW,
          Operation.FINANCE_PAYMENT_CORRECT,
          Operation.FINANCE_PAYMENT_INSTRUCTIONS);

  private static final Set<Operation> READS =
      EnumSet.of(
          Operation.FINANCE_METER_READ,
          Operation.FINANCE_READING_READ,
          Operation.FINANCE_TARIFF_READ,
          Operation.FINANCE_BILLING_READ,
          Operation.FINANCE_INVOICE_READ,
          Operation.FINANCE_PAYMENT_REVIEW,
          Operation.FINANCE_PAYMENT_INSTRUCTIONS,
          Operation.FINANCE_EVIDENCE_READ,
          Operation.FINANCE_AUDIT_READ);

  private final Permissions permissions;
  private final IdentityQueries identity;
  private final AccountStatusQuery accounts;
  private final RoleHolders roles;

  public FinanceActorGuard(
      Permissions permissions,
      IdentityQueries identity,
      AccountStatusQuery accounts,
      RoleHolders roles) {
    this.permissions = permissions;
    this.identity = identity;
    this.accounts = accounts;
    this.roles = roles;
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public UUID requireRead(Operation operation) {
    if (!READS.contains(Objects.requireNonNull(operation)))
      throw new IllegalArgumentException("Not a Finance read operation");
    permissions.require(operation);
    var current =
        identity
            .current()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Sign in required"));
    var actor = current.accountId();
    var status =
        accounts
            .find(actor)
            .orElseThrow(() -> new AccessDeniedException("Finance actor no longer exists"));
    if (!status.active()
        || status.classification() != Classification.STAFF
        || !roles.holds(actor, RoleCode.FINANCE_STAFF))
      throw new AccessDeniedException("Finance role or active account required");
    return actor;
  }

  /** Snapshot admission before bounded upload IO; it never authorizes a write by itself. */
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public UUID requirePreflight(Operation operation) {
    if (!MUTATIONS.contains(Objects.requireNonNull(operation)))
      throw new IllegalArgumentException("Not a Finance mutation operation");
    permissions.require(operation);
    var current =
        identity
            .current()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Sign in required"));
    var actor = current.accountId();
    var status =
        accounts
            .find(actor)
            .orElseThrow(() -> new AccessDeniedException("Finance actor no longer exists"));
    if (!status.active()
        || status.classification() != Classification.STAFF
        || !roles.holds(actor, RoleCode.FINANCE_STAFF))
      throw new AccessDeniedException("Finance role or active account required");
    return actor;
  }

  // TRACE: US-S2-F15-001 AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public UUID requireMutation(Operation operation) {
    if (!MUTATIONS.contains(Objects.requireNonNull(operation)))
      throw new IllegalArgumentException("Not a Finance mutation operation");
    return requireLocked(operation);
  }

  private UUID requireLocked(Operation operation) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Finance mutation needs a caller write transaction");
    permissions.require(operation);
    var current =
        identity
            .current()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Sign in required"));
    var actor = current.accountId();
    var locked =
        accounts
            .lockForShare(actor)
            .orElseThrow(() -> new AccessDeniedException("Finance actor no longer exists"));
    if (!locked.active()
        || locked.classification() != Classification.STAFF
        || !roles.holds(actor, RoleCode.FINANCE_STAFF))
      throw new AccessDeniedException("Finance role or active account required");
    return actor;
  }

  /** Admission for the already-offered read-scoped metadata command, never a fee mutation grant. */
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public UUID requireReferencePreflight() {
    return requireRead(Operation.FINANCE_INVOICE_READ);
  }

  /** Same fresh account/role lock protocol, scoped only to technical reference capture. */
  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  public UUID requireReferenceCapture() {
    return requireLocked(Operation.FINANCE_INVOICE_READ);
  }
}
