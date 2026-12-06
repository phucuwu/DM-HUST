package vn.edu.hust.dmhust.modules.identity.contract;

import java.util.UUID;

/**
 * Account status changes for the account-administration feature (S1-F03), which checks the caller's
 * permission first and then calls this, instead of writing {@code user_account} itself
 * (US-S1-F02-008; S1-F02 T099). Neither change touches the account's roles, profile or history.
 */
public interface AccountLifecycle {

  /**
   * Deactivates {@code target} and revokes every session of it, in its own transaction managed via
   * {@code AuditedOperations} (requires no outer transaction conflict; rejection audits run in a
   * separate transaction after rollback).
   *
   * @return {@code false} when the account was already Inactive: nothing changed, nothing audited
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code CONFLICT} with code {@code
   *     LAST_ADMINISTRATOR} (409) when the target is the last Active System Administrator; nothing
   *     changes and the rejection is audited
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code NOT_FOUND} (404) for an
   *     unknown account
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code VALIDATION_FAILED} (400) when
   *     {@code reason} is missing, blank or longer than 500 characters, before anything changes
   *     (S2-F12 AC-S2-F12-003-01); the reason is recorded on the audit entry
   */
  boolean deactivate(UUID actor, UUID target, String reason);

  /**
   * Reactivates {@code target} (PR-AUTH-05; BR-AUTH-36 to 40): Inactive to Active, with its roles,
   * profile and history unchanged and no session created; audited as {@code ACCOUNT_REACTIVATED}.
   * Runs in its own transaction managed via {@code AuditedOperations}.
   *
   * @return {@code false} when the account was already Active: nothing changed, nothing audited
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code NOT_FOUND} (404) for an
   *     unknown account
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code VALIDATION_FAILED} (400) for a
   *     missing, blank or too long {@code reason}, as for deactivation
   */
  boolean reactivate(UUID actor, UUID target, String reason);
}
