package vn.edu.hust.dmhust.modules.identity.api;

import java.util.UUID;

/**
 * Account status changes for the account-administration feature (S1-F03), which checks the caller's
 * permission first and then calls this, instead of writing {@code user_account} itself
 * (US-S1-F02-008; S1-F02 T099). Neither change touches the account's roles, profile or history.
 */
public interface AccountLifecycle {

  /**
   * Deactivates {@code target} and revokes every session of it, in one transaction. {@code reason},
   * required and non-blank, is recorded in the audit row with the actor and the time
   * (AC-S1-F02-010-07); the caller validates it for its users first.
   *
   * @return {@code false} when the account was already Inactive: nothing changed, nothing audited
   * @throws RuntimeException with code {@code LAST_ADMINISTRATOR} (409) when the target is the last
   *     Active System Administrator; nothing changes and the rejection is audited
   * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown account
   */
  boolean deactivate(UUID actor, UUID target, String reason);

  /**
   * Reactivates {@code target} (PR-AUTH-05; BR-AUTH-36 to 40): Inactive to Active, with its roles,
   * profile and history unchanged and no session created; audited as {@code ACCOUNT_REACTIVATED}.
   *
   * @return {@code false} when the account was already Active: nothing changed, nothing audited
   * @throws org.springframework.web.server.ResponseStatusException 404 for an unknown account
   */
  boolean reactivate(UUID actor, UUID target);
}
