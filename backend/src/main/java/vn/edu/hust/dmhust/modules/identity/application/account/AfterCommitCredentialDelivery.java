package vn.edu.hust.dmhust.modules.identity.application.account;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.account.port.CredentialMail;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * Sends credential emails once the current transaction commits (S2-F12 slices S4 and S5). A failure
 * never undoes the committed change: it is logged with the account id and error type only, and
 * audited as {@code CREDENTIAL_MAIL_FAILED} in its own transaction, without the secret or the
 * address (AC-S2-F12-003-02, 012-02).
 */
// TRACE: US-S2-F12-003 AC-S2-F12-003-02 AC-S2-F12-012-02
@Component
public final class AfterCommitCredentialDelivery implements CredentialDelivery {

  private static final Logger LOG = LoggerFactory.getLogger(AfterCommitCredentialDelivery.class);

  private final CredentialMail mail;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate separateTransaction;

  /** Deliveries committed inside {@link #inTransaction}, sent once its transaction is over. */
  private final ThreadLocal<List<Runnable>> committed = new ThreadLocal<>();

  public AfterCommitCredentialDelivery(
      CredentialMail mail, IdentityAuditEvents audit, PlatformTransactionManager transactions) {
    this.mail = mail;
    this.audit = audit;
    this.separateTransaction = new TransactionTemplate(transactions);
    this.separateTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  /** After commit, emails a temporary password. */
  @Override
  public void temporaryPassword(UUID account, String email, String password, Instant expiresAt) {
    afterCommit(
        account,
        "TEMPORARY_PASSWORD",
        () -> mail.sendTemporaryPassword(email, password, expiresAt));
  }

  /** After commit, emails a password-reset link. */
  @Override
  public void passwordResetLink(UUID account, String email, String link, Instant expiresAt) {
    afterCommit(
        account, "PASSWORD_RESET_LINK", () -> mail.sendPasswordResetLink(email, link, expiresAt));
  }

  /** After commit, emails a replacement confirmation link. */
  @Override
  public void confirmationLink(UUID account, String email, String link, Instant expiresAt) {
    afterCommit(
        account,
        "REPLACEMENT_CONFIRMATION",
        () -> mail.sendReplacementConfirmation(email, link, expiresAt));
  }

  @Override
  public <T> T inTransaction(TransactionTemplate transaction, TransactionCallback<T> work) {
    if (committed.get() != null || TransactionSynchronizationManager.isActualTransactionActive()) {
      // Nested in another scope or a caller's transaction: deliveries wait for that one.
      return transaction.execute(work);
    }
    List<Runnable> queue = new ArrayList<>();
    committed.set(queue);
    T result;
    try {
      result = transaction.execute(work);
    } finally {
      committed.remove();
    }
    // The transaction has committed and its connection is back in the pool.
    queue.forEach(Runnable::run);
    return result;
  }

  private void afterCommit(UUID account, String purpose, Runnable send) {
    List<Runnable> queue = committed.get();
    Runnable delivery = () -> deliver(account, purpose, send);
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            if (queue != null) {
              queue.add(delivery);
            } else {
              delivery.run();
            }
          }
        });
  }

  // TRACE: US-S2-F12-003 AC-S2-F12-003-02 AC-S2-F12-012-02
  void deliver(UUID account, String purpose, Runnable send) {
    try {
      send.run();
    } catch (RuntimeException failure) {
      LOG.warn(
          "Credential email {} for account {} failed ({})",
          purpose,
          account,
          failure.getClass().getSimpleName());
      separateTransaction.executeWithoutResult(status ->
          audit.record(
              AuditEntry.withoutAccount(
                  ActorType.SYSTEM,
                  CredentialDelivery.CREDENTIAL_MAIL_FAILED_EVENT,
                  "USER_ACCOUNT",
                  account.toString(),
                  null,
                  Map.of("purpose", purpose, "error", failure.getClass().getSimpleName()))));
    }
  }
}
