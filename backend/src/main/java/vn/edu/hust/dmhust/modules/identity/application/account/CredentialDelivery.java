package vn.edu.hust.dmhust.modules.identity.application.account;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Credential emails sent once the current transaction commits (S2-F12 slices S4 and S5). A failure
 * never undoes the committed change; it is audited as {@link #CREDENTIAL_MAIL_FAILED_EVENT} without
 * the secret or the address (AC-S2-F12-003-02, 012-02). Implemented by {@link
 * AfterCommitCredentialDelivery}.
 */
public interface CredentialDelivery {

  String CREDENTIAL_MAIL_FAILED_EVENT = "CREDENTIAL_MAIL_FAILED";

  /**
   * Runs {@code work} in {@code transaction}. The emails it asks for are sent once that transaction
   * has committed and released its connection, so a delivery and its failure audit never wait for a
   * second connection while the first is still held. Inside a caller's transaction they wait for
   * that one to commit instead. A rollback sends nothing.
   */
  <T> T inTransaction(TransactionTemplate transaction, TransactionCallback<T> work);

  /** {@link #inTransaction} without a result. */
  default void inTransactionWithoutResult(
      TransactionTemplate transaction, Consumer<TransactionStatus> work) {
    inTransaction(
        transaction,
        status -> {
          work.accept(status);
          return null;
        });
  }

  /** After commit, emails a temporary password. */
  void temporaryPassword(UUID account, String email, String password, Instant expiresAt);

  /** After commit, emails a password-reset link. */
  void passwordResetLink(UUID account, String email, String link, Instant expiresAt);

  /** After commit, emails a replacement confirmation link. */
  void confirmationLink(UUID account, String email, String link, Instant expiresAt);
}
