package vn.edu.hust.dmhust.modules.identity.application.account.port;

import java.time.Instant;

/**
 * Sends credentials by email (S2-F12 slice S4; mail choice delegated in
 * 09-approval-record-s2-f12.md L-1). Called only after the issuing transaction has committed. An
 * implementation never logs the password or the address.
 */
public interface CredentialMail {

  /**
   * Emails a temporary password to {@code email}.
   *
   * @param expiresAt when the temporary password stops working (AC-S2-F12-001-04)
   * @throws CredentialMailException when the message could not be handed to the mail server
   */
  void sendTemporaryPassword(String email, String temporaryPassword, Instant expiresAt);

  /** A delivery failure; its message never contains the password or the address. */
  class CredentialMailException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CredentialMailException(String message, Throwable cause) {
      super(message, cause);
    }
  }
}
