package vn.edu.hust.dmhust.modules.identity.application.auth.command;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.RefreshTokens;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.application.error.ValidationError;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountSecurityRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * Password sign-in (US-S1-F02-011; DEC BQ-25, BQ-27d; research B3, B4):
 *
 * <ul>
 *   <li>an unknown email and a locked account are verified against the dummy hash, then refused
 *       with the same generic error as a wrong password, so neither the existence of the account
 *       nor its lock is revealed; a locked account's counter and lock are left untouched;
 *   <li>a wrong password runs the single research-B4 statement; {@code LOGIN_LOCKED} is audited
 *       only by the statement that set the lock, which is the one that brought the count to five;
 *   <li>a correct password opens the session in one transaction, after re-reading the account
 *       {@code FOR SHARE}: it must be Active, hold a role and not have been locked meanwhile.
 * </ul>
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-01 AC-S1-F02-011-02 AC-S1-F02-011-04 BR-AUTH-03 BR-AUTH-27
@Service
public class SignInHandler {

  public static final String LOCKED_EVENT = "LOGIN_LOCKED";

  /** The opened session; the caller issues the access token and sets both cookies. */
  public record SignedIn(UUID accountId, UUID sessionId, String refreshToken) {}

  /**
   * Test seam (AC-S1-F02-011-09): called after the account was read and before the password is
   * checked. No production bean implements it.
   */
  public interface AfterAccountRead {
    void accountRead(UUID accountId);
  }

  private final AccountWriteRepository accounts;
  private final PasswordHashing hasher;
  private final AccountSecurityRepository statements;
  private final SessionWriteRepository sessions;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final ObjectProvider<AfterAccountRead> afterAccountRead;

  public SignInHandler(
      AccountWriteRepository accounts,
      PasswordHashing hasher,
      AccountSecurityRepository statements,
      SessionWriteRepository sessions,
      IdentityAuditEvents audit,
      PlatformTransactionManager transactions,
      Clock clock,
      ObjectProvider<AfterAccountRead> afterAccountRead) {
    this.accounts = accounts;
    this.hasher = hasher;
    this.statements = statements;
    this.sessions = sessions;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
    this.afterAccountRead = afterAccountRead;
  }

  /**
   * @throws IdentityException {@code VALIDATION_FAILED} for a missing or oversized field, {@code
   *     AUTH_INVALID_CREDENTIALS} for an unknown email, a wrong password or a locked account, and
   *     {@code ACCOUNT_NOT_ELIGIBLE} for a correct password on an Inactive or role-less account
   */
  // TRACE: US-S1-F02-011 AC-S1-F02-011-08
  public SignedIn signIn(String rawEmail, String password) {
    String email = LoginEmail.trimmed(rawEmail);
    validate(email, password);

    Optional<UserAccountEntity> found = accounts.findByLoginEmail(email);
    if (found.isEmpty()) {
      hasher.matchesDummy(password);
      throw invalidCredentials();
    }
    UserAccountEntity account = found.get();
    UUID accountId = account.getId();
    afterAccountRead.ifAvailable(hook -> hook.accountRead(accountId));

    // Stored with microsecond precision; truncating keeps comparisons with stored values exact.
    Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
    if (isLocked(account.getLockedUntil(), now)) {
      hasher.matchesDummy(password);
      throw invalidCredentials();
    }
    if (!hasher.matches(password, account.getPasswordHash())) {
      transaction.executeWithoutResult(status -> recordFailure(accountId, now));
      throw invalidCredentials();
    }
    String verifiedHash = account.getPasswordHash();
    return transaction.execute(status -> open(accountId, verifiedHash, now));
  }

  // TRACE: US-S1-F02-011 AC-S1-F02-011-03 AC-S1-F02-011-09
  private SignedIn open(UUID accountId, String verifiedHash, Instant now) {
    AccountSecurityRepository.SignInAccount current =
        statements.lockForSignIn(accountId).orElseThrow(SignInHandler::invalidCredentials);
    // A password change or reset that committed after the password was checked wins: the
    // checked password is no longer the account's (research B11; AC-S1-F02-012-01).
    if (isLocked(current.lockedUntil(), now) || !verifiedHash.equals(current.passwordHash())) {
      throw invalidCredentials();
    }
    if (!current.active() || current.roleCount() == 0) {
      throw new IdentityException(IdentityErrorCode.ACCOUNT_NOT_ELIGIBLE);
    }
    statements.recordSuccessfulSignIn(accountId);
    UUID sessionId = UUID.randomUUID();
    String refreshToken = RefreshTokens.generate();
    sessions.openSession(sessionId, accountId, RefreshTokens.hash(refreshToken), now);
    return new SignedIn(accountId, sessionId, refreshToken);
  }

  private void recordFailure(UUID accountId, Instant now) {
    LockoutPolicy.State state = statements.recordFailedSignIn(accountId, now);
    // Counts rise by one per serialized statement and restart at 1 after an expired lock, so
    // exactly one statement returns MAX_FAILURES: the one that set the lock.
    if (state.failedCount() == LockoutPolicy.MAX_FAILURES && state.lockedUntil() != null) {
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("failedLoginCount", state.failedCount());
      values.put("lockedUntil", state.lockedUntil().toString());
      audit.record(
          AuditEntry.withoutAccount(
              ActorType.SYSTEM, LOCKED_EVENT, "USER_ACCOUNT", accountId.toString(), null, values));
    }
  }

  private static boolean isLocked(Instant lockedUntil, Instant now) {
    return lockedUntil != null && lockedUntil.isAfter(now);
  }

  private static void validate(String email, String password) {
    List<ValidationError> details = new ArrayList<>();
    if (email == null || email.isEmpty()) {
      details.add(new ValidationError("email", "REQUIRED", "Is required."));
    } else if (email.length() > LoginEmail.MAX_LENGTH) {
      details.add(new ValidationError("email", "TOO_LONG", "Is too long."));
    }
    if (password == null || password.isEmpty()) {
      details.add(new ValidationError("password", "REQUIRED", "Is required."));
    } else if (PasswordPolicy.length(password) > PasswordPolicy.MAX_LENGTH) {
      // No stored password is longer (contract maxLength 64): refused before hashing, the same
      // way whatever the account, so it reveals nothing.
      details.add(new ValidationError("password", "TOO_LONG", "Is too long."));
    }
    if (!details.isEmpty()) {
      throw IdentityException.validation(details);
    }
  }

  private static IdentityException invalidCredentials() {
    return new IdentityException(IdentityErrorCode.AUTH_INVALID_CREDENTIALS);
  }
}
