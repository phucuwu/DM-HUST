package vn.edu.hust.dmhust.modules.identity.application.session;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.RefreshTokens;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.RefreshOwnerRow;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.SignInAccount;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Session commands: password sign-in, logout, refresh-token rotation, and activity-extending
 * per-request authentication.
 */
@Service
public class ManageSessionHandler implements LinkedIdentitySignIn {

  public static final String LOCKED_EVENT = "LOGIN_LOCKED";
  public static final String LOGOUT_REASON = "LOGOUT";
  public static final String REUSE = "REFRESH_REUSE";

  /**
   * Test seam (AC-S1-F02-011-09): called after the account was read and before the password is
   * checked. No production bean implements it.
   */
  public interface AfterAccountRead {
    void accountRead(UUID accountId);
  }

  private final AccountReadRepository readAccounts;
  private final AccountWriteRepository writeAccounts;
  private final SessionReadRepository readSessions;
  private final SessionWriteRepository writeSessions;
  private final PasswordHashing hasher;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final ObjectProvider<AfterAccountRead> afterAccountRead;

  // TRACE: US-S1-F02-011 AC-S1-F02-011-01 AC-S1-F02-011-02 AC-S1-F02-011-04 BR-AUTH-03 BR-AUTH-27
  // TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-04 AC-S1-F02-003-05 AC-S1-F02-003-09
  // TRACE: BR-AUTH-12 BR-AUTH-23
  public ManageSessionHandler(
      AccountReadRepository readAccounts,
      AccountWriteRepository writeAccounts,
      SessionReadRepository readSessions,
      SessionWriteRepository writeSessions,
      PasswordHashing hasher,
      IdentityAuditEvents audit,
      PlatformTransactionManager transactions,
      Clock clock,
      ObjectProvider<AfterAccountRead> afterAccountRead) {
    this.readAccounts = readAccounts;
    this.writeAccounts = writeAccounts;
    this.readSessions = readSessions;
    this.writeSessions = writeSessions;
    this.hasher = hasher;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
    this.afterAccountRead = afterAccountRead;
  }

  /**
   * Password sign-in (US-S1-F02-011; DEC BQ-25, BQ-27d; research B3, B4).
   *
   * @throws DomainException {@code VALIDATION_FAILED} for a missing or oversized field, {@code
   *     AUTH_INVALID_CREDENTIALS} for an unknown email, a wrong password or a locked account, and
   *     {@code ACCOUNT_NOT_ELIGIBLE} for a correct password on an Inactive or role-less account
   */
  // TRACE: US-S1-F02-011 AC-S1-F02-011-08
  public SignedInResult signIn(String rawEmail, String password) {
    String email = LoginEmail.trimmed(rawEmail);
    validateSignIn(email, password);

    Optional<UserAccount> found = readAccounts.findByLoginEmail(email);
    if (found.isEmpty()) {
      hasher.matchesDummy(password);
      throw invalidCredentials();
    }
    UserAccount account = found.get();
    UUID accountId = account.id();
    afterAccountRead.ifAvailable(hook -> hook.accountRead(accountId));

    // Stored with microsecond precision; truncating keeps comparisons with stored values exact.
    Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
    if (isLocked(account.lockedUntil(), now)) {
      hasher.matchesDummy(password);
      throw invalidCredentials();
    }
    if (!hasher.matches(password, account.passwordHash())) {
      transaction.executeWithoutResult(status -> recordFailure(accountId, now));
      throw invalidCredentials();
    }
    String verifiedHash = account.passwordHash();
    return transaction.execute(status -> open(accountId, verifiedHash));
  }

  /**
   * Google sign-in for a verified, linked identity (S2-F12 AC-S2-F12-006-04): the same eligibility
   * as password sign-in. A locked account or an expired temporary password is refused like a wrong
   * password; an Inactive or role-less account is {@code ACCOUNT_NOT_ELIGIBLE}. The forced password
   * change and the profile gate then apply to the session as after a password sign-in.
   */
  // TRACE: US-S2-F12-006 AC-S2-F12-006-04 BR-AUTH-27 BR-AUTH-56
  @Override
  public SignedInResult signInLinked(UUID accountId) {
    return transaction.execute(status -> {
      SignInAccount current =
          writeAccounts
              .lockForSignIn(accountId)
              .orElseThrow(ManageSessionHandler::invalidCredentials);
      // Read once the row is locked, as password sign-in does: a lock wait must not let a
      // temporary password that expired meanwhile open a session (AC-S2-F12-006-04, 001-04).
      Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
      if (isLocked(current.lockedUntil(), now) || current.temporaryPasswordExpired(now)) {
        throw invalidCredentials();
      }
      return issue(accountId, current, now);
    });
  }

  /** Ends the current session only (BR-AUTH-12, 13, 23). */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-04 AC-S1-F02-003-09 BR-AUTH-12 BR-AUTH-23
  public void logout(UUID sessionId) {
    // Zero rows means a concurrent revocation already ended it: the outcome is the same.
    transaction.executeWithoutResult(
        status -> writeSessions.revokeSession(sessionId, LOGOUT_REASON, clock.instant()));
  }

  /**
   * Refresh-token rotation (research SD-03; DEC Q-03).
   *
   * @throws DomainException {@code AUTH_REQUIRED} for a missing, unknown, reused or no longer
   *     usable refresh token
   */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-05
  public RefreshedResult refresh(String refreshToken) {
    if (refreshToken == null || refreshToken.isBlank()) {
      throw authRequired();
    }
    String hash = RefreshTokens.hash(refreshToken);
    RefreshOwnerRow owner =
        readSessions.refreshOwner(hash).orElseThrow(ManageSessionHandler::authRequired);
    Instant now = clock.instant();
    if (readSessions.peekSession(owner.sessionId(), owner.accountId(), now).isEmpty()) {
      throw authRequired();
    }
    String next = RefreshTokens.generate();
    Optional<UUID> rotated = writeSessions.rotateRefreshToken(hash, RefreshTokens.hash(next), now);
    if (rotated.isEmpty()) {
      transaction.executeWithoutResult(status -> revokeForReuse(owner, now));
      throw authRequired();
    }
    return new RefreshedResult(owner.accountId(), owner.sessionId(), next);
  }

  /**
   * Ordinary per-request session check (research SD-04; BR-AUTH-14, 16, 17): touches and checks the
   * session in one statement, then reads roles from the database.
   */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-11
  public Optional<CurrentAccount> authenticate(UUID accountId, UUID sessionId) {
    return transaction.execute(status ->
        writeSessions
            .touchSession(sessionId, accountId, clock.instant())
            .map(s ->
                new CurrentAccount(
                    accountId,
                    sessionId,
                    Classification.valueOf(s.classification()),
                    rolesOf(accountId),
                    s.mustChangePassword())));
  }

  // TRACE: US-S1-F02-011 AC-S1-F02-011-03 AC-S1-F02-011-09
  // TRACE: US-S2-F12-001 AC-S2-F12-001-04 BR-AUTH-193
  private SignedInResult open(UUID accountId, String verifiedHash) {
    SignInAccount current =
        writeAccounts
            .lockForSignIn(accountId)
            .orElseThrow(ManageSessionHandler::invalidCredentials);
    // Read once the row is locked: hashing and the lock wait must not backdate the lockout and
    // temporary-password expiry checks or the new session (AC-S2-F12-001-04).
    Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
    // A password change or reset that committed after the password was checked wins: the
    // checked password is no longer the account's (research B11; AC-S1-F02-012-01).
    if (isLocked(current.lockedUntil(), now) || !verifiedHash.equals(current.passwordHash())) {
      throw invalidCredentials();
    }
    // A temporary password stops at issuance + 1 hour: refused like a wrong password, but the
    // password was right, so no failure is counted and the account is unchanged (S2-F12).
    // TRACE: US-S2-F12-001 AC-S2-F12-001-04 BR-AUTH-193
    if (current.temporaryPasswordExpired(now)) {
      throw invalidCredentials();
    }
    return issue(accountId, current, now);
  }

  /** Opens the session once the credential is verified: Active with a role, as BR-AUTH-27. */
  private SignedInResult issue(UUID accountId, SignInAccount current, Instant now) {
    if (!current.active() || current.roleCount() == 0) {
      throw IdentityErrorCode.ACCOUNT_NOT_ELIGIBLE.toException();
    }
    writeAccounts.recordSuccessfulSignIn(accountId);
    UUID sessionId = UUID.randomUUID();
    String refreshToken = RefreshTokens.generate();
    writeSessions.openSession(sessionId, accountId, RefreshTokens.hash(refreshToken), now);
    return new SignedInResult(accountId, sessionId, refreshToken);
  }

  private void recordFailure(UUID accountId, Instant now) {
    LockoutPolicy.State state = writeAccounts.recordFailedSignIn(accountId, now);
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

  private void revokeForReuse(RefreshOwnerRow owner, Instant now) {
    if (readSessions.peekSession(owner.sessionId(), owner.accountId(), now).isEmpty()) {
      return;
    }
    if (writeSessions.revokeSession(owner.sessionId(), REUSE, now) == 1) {
      audit.record(
          AuditEntry.withoutAccount(
              ActorType.SYSTEM,
              "SESSIONS_REVOKED",
              "USER_ACCOUNT",
              owner.accountId().toString(),
              null,
              Map.of("reason", REUSE, "sessionId", owner.sessionId().toString())));
    }
  }

  private Set<RoleCode> rolesOf(UUID accountId) {
    Set<RoleCode> codes = EnumSet.noneOf(RoleCode.class);
    for (AccountRole role : readAccounts.findRolesByAccountId(accountId)) {
      codes.add(RoleCode.valueOf(role.roleCode().name()));
    }
    return codes;
  }

  private static boolean isLocked(Instant lockedUntil, Instant now) {
    return lockedUntil != null && lockedUntil.isAfter(now);
  }

  private static void validateSignIn(String email, String password) {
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
      throw IdentityErrorCode.validation(details);
    }
  }

  private static DomainException invalidCredentials() {
    return IdentityErrorCode.AUTH_INVALID_CREDENTIALS.toException();
  }

  private static DomainException authRequired() {
    return IdentityErrorCode.AUTH_REQUIRED.toException();
  }
}
