package vn.edu.hust.dmhust.modules.identity.api;

import java.util.UUID;

/**
 * Account status changes for the account-administration feature (S1-F03), which checks the caller's
 * permission first and then calls this, instead of writing {@code user_account} itself
 * (US-S1-F02-008).
 */
public interface AccountLifecycle {

  /**
   * Deactivates {@code target} and revokes every session of it, in one transaction.
   *
   * @throws RuntimeException with code {@code LAST_ADMINISTRATOR} (409) when the target is the last
   *     Active System Administrator; nothing changes and the rejection is audited
   */
  void deactivate(UUID actor, UUID target);
}
