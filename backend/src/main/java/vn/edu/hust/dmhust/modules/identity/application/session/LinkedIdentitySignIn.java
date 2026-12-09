package vn.edu.hust.dmhust.modules.identity.application.session;

import java.util.UUID;

/**
 * Opens a session for an account whose linked Google identity was just verified (S2-F12
 * AC-S2-F12-006-04), under the eligibility rules of password sign-in.
 */
public interface LinkedIdentitySignIn {

  /**
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code AUTH_INVALID_CREDENTIALS} for
   *     a locked account or an expired temporary password, {@code ACCOUNT_NOT_ELIGIBLE} for an
   *     Inactive or role-less account
   */
  SignedInResult signInLinked(UUID accountId);
}
