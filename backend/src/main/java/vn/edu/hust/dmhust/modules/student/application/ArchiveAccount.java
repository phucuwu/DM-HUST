package vn.edu.hust.dmhust.modules.student.application;

import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.api.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.api.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.api.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.api.Operation;
import vn.edu.hust.dmhust.modules.identity.api.Permissions;

/**
 * Archive (deactivate) and reactivate an account (US-S1-F03-004; DEC Q-09, BQ-08). Archive is
 * PR-AUTH-04 deactivation: nothing is deleted, and the email and Student ID stay reserved. The
 * permission is checked first; identity's {@link AccountLifecycle} then changes the account and its
 * sessions, guards the last administrator and audits the change.
 */
// TRACE: US-S1-F03-004 AC-S1-F03-004-01 AC-S1-F03-004-02 AC-S1-F03-004-03 AC-S1-F03-004-04
// TRACE: BR-AUTH-25 BR-AUTH-36
@Service
public class ArchiveAccount {

  /** The outcome ({@code AccountStateChange} of the contract). */
  public record AccountStateChange(UUID accountId, String accountStatus, boolean changed) {}

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountLifecycle lifecycle;

  public ArchiveAccount(
      IdentityQueries identity, Permissions permissions, AccountLifecycle lifecycle) {
    this.identity = identity;
    this.permissions = permissions;
    this.lifecycle = lifecycle;
  }

  // TRACE: US-S1-F03-004 AC-S1-F03-004-07 BR-AUTH-28 BR-AUTH-70 BR-AUTH-142 BR-AUTH-144
  // TRACE: US-S1-F03-004 AC-S1-F03-004-01 AC-S1-F03-004-02 AC-S1-F03-004-04 BR-AUTH-25
  // TRACE: US-S1-F02-010 AC-S1-F02-010-07
  public AccountStateChange deactivate(UUID accountId, String reason) {
    CurrentAccount admin = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.ACCOUNT_DEACTIVATE);
    boolean changed = lifecycle.deactivate(admin.accountId(), accountId, Reasons.required(reason));
    return new AccountStateChange(accountId, "INACTIVE", changed);
  }

  // TRACE: US-S1-F03-004 AC-S1-F03-004-03 AC-S1-F03-004-04 BR-AUTH-36
  public AccountStateChange reactivate(UUID accountId) {
    CurrentAccount admin = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.ACCOUNT_REACTIVATE);
    boolean changed = lifecycle.reactivate(admin.accountId(), accountId);
    return new AccountStateChange(accountId, "ACTIVE", changed);
  }
}
