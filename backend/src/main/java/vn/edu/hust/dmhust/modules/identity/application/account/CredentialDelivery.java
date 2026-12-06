package vn.edu.hust.dmhust.modules.identity.application.account;

import java.time.Instant;
import java.util.UUID;

/**
 * Credential emails sent once the current transaction commits (S2-F12 slices S4 and S5). A failure
 * never undoes the committed change; it is audited as {@link #CREDENTIAL_MAIL_FAILED_EVENT} without
 * the secret or the address (AC-S2-F12-003-02, 012-02). Implemented by {@link
 * AfterCommitCredentialDelivery}.
 */
public interface CredentialDelivery {

  String CREDENTIAL_MAIL_FAILED_EVENT = "CREDENTIAL_MAIL_FAILED";

  /** After commit, emails a temporary password. */
  void temporaryPassword(UUID account, String email, String password, Instant expiresAt);

  /** After commit, emails a password-reset link. */
  void passwordResetLink(UUID account, String email, String link, Instant expiresAt);

  /** After commit, emails a replacement confirmation link. */
  void confirmationLink(UUID account, String email, String link, Instant expiresAt);
}
