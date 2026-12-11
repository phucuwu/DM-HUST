package vn.edu.hust.dmhust.modules.identity.application.recovery;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.account.CredentialDelivery;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.TemporaryPasswordGenerator;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.EndReason;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.Purpose;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.RecoveryAccount;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountActionLinkWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.RecoveryAccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitDecision;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitSubject;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimiter;

/**
 * Account recovery without a session (S2-F12 slice S5; research R-10, R-11): Forgot password by an
 * emailed single-use link, and the replacement of a temporary password after inbox confirmation.
 *
 * <p>Every call first counts its source address in a short transaction of its own, so the advisory
 * lock never comes before {@code user_account} (08 AR-5); a denial is 429. The account work then
 * runs in one transaction: {@code user_account FOR UPDATE}, the account's limit, then its links. A
 * request for an unknown, Inactive, ineligible or limited account changes nothing and answers like
 * any other (P-02). Completions lock the account before the link and recheck everything, so they
 * serialize with deactivation (AC-S2-F12-003-04).
 */
@Service
public class ManageRecoveryHandler {

  public static final String REPLACEMENT_REQUESTED_EVENT =
      "TEMPORARY_PASSWORD_REPLACEMENT_REQUESTED";
  public static final String REPLACED_EVENT = "TEMPORARY_PASSWORD_REPLACED";
  public static final String RESET_LINK_ISSUED_EVENT = "PASSWORD_RESET_LINK_ISSUED";
  public static final String RESET_COMPLETED_EVENT = "PASSWORD_RESET_COMPLETED";
  static final String RESET_PATH = "/reset-password";
  static final String CONFIRM_PATH = "/temporary-password/confirm";

  private static final int SECRET_BYTES = 32;
  private static final int MAX_TOKEN = 100;

  private final AccountReadRepository readAccounts;
  private final RecoveryAccountWriteRepository accounts;
  private final AccountActionLinkWriteRepository links;
  private final SessionWriteRepository sessions;
  private final RateLimiter limiter;
  private final PasswordPolicy policy;
  private final PasswordHashing hasher;
  private final TemporaryPasswordGenerator generator;
  private final IdentityAuditEvents audit;
  private final CredentialDelivery delivery;
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final String frontendBaseUrl;
  private final SecureRandom random = new SecureRandom();

  // TRACE: US-S2-F12-004 US-S2-F12-005
  public ManageRecoveryHandler(
      AccountReadRepository readAccounts,
      RecoveryAccountWriteRepository accounts,
      AccountActionLinkWriteRepository links,
      SessionWriteRepository sessions,
      RateLimiter limiter,
      PasswordPolicy policy,
      PasswordHashing hasher,
      TemporaryPasswordGenerator generator,
      IdentityAuditEvents audit,
      CredentialDelivery delivery,
      PlatformTransactionManager transactions,
      Clock clock,
      @Value("${DMS_FRONTEND_BASE_URL:}") String frontendBaseUrl) {
    this.readAccounts = readAccounts;
    this.accounts = accounts;
    this.links = links;
    this.sessions = sessions;
    this.limiter = limiter;
    this.policy = policy;
    this.hasher = hasher;
    this.generator = generator;
    this.audit = audit;
    this.delivery = delivery;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
    String base = frontendBaseUrl == null ? "" : frontendBaseUrl.strip();
    this.frontendBaseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
  }

  /**
   * A replacement request for a temporary password (AC-S2-F12-004-01, 004-03, 004-04, 004-06). An
   * eligible account within its limit gets a confirmation link; nothing else changes.
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code RATE_LIMITED} (429) when the
   *     source address is over its limit
   */
  // TRACE: US-S2-F12-004 AC-S2-F12-004-01 AC-S2-F12-004-03 AC-S2-F12-004-04 AC-S2-F12-004-06
  public void requestReplacement(String email, InetAddress source) {
    limitAddress(source);
    Optional<UUID> account = accountByEmail(email);
    if (account.isEmpty()) {
      return;
    }
    UUID id = account.get();
    delivery.inTransactionWithoutResult(
        transaction,
        status -> {
          RecoveryAccount state = accounts.lockForRecovery(id).orElse(null);
          if (state == null || !state.active() || !state.mustChangePassword()) {
            return;
          }
          if (!limiter
              .acquire(RecoveryPolicies.REPLACEMENT, RateLimitSubject.account(id))
              .allowed()) {
            return;
          }
          Instant now = now();
          IssuedLink link = issue(id, Purpose.REPLACEMENT_CONFIRMATION, now);
          audit.record(
              AuditEntry.withoutAccount(
                  ActorType.SYSTEM,
                  REPLACEMENT_REQUESTED_EVENT,
                  "USER_ACCOUNT",
                  id.toString(),
                  null,
                  Map.of("linkExpiresAt", link.expiresAt().toString())));
          delivery.confirmationLink(
              id, state.loginEmail(), url(CONFIRM_PATH, link.secret()), link.expiresAt());
        });
  }

  /**
   * Confirms a replacement from the emailed link (AC-S2-F12-004-02, 004-05): a new temporary
   * password, valid one hour, emailed after commit; the previous one stops at once.
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code LINK_UNUSABLE} (409) for an
   *     unknown, used, expired or ended link, an Inactive account or an ended flow; nothing changes
   */
  // TRACE: US-S2-F12-004 AC-S2-F12-004-02 AC-S2-F12-004-05 AC-S2-F12-004-06 AC-S2-F12-003-04
  public void confirmReplacement(String token, InetAddress source) {
    limitAddress(source);
    AccountActionLink found = linkOf(token, Purpose.REPLACEMENT_CONFIRMATION);
    String temporary = generator.generate();
    String hash = hasher.hash(temporary);
    delivery.inTransactionWithoutResult(
        transaction,
        status -> {
          Locked locked = lockUsable(found);
          RecoveryAccount state = locked.state();
          Instant now = locked.now();
          if (!state.mustChangePassword()) {
            throw IdentityErrorCode.LINK_UNUSABLE.toException();
          }
          UUID id = found.accountId();
          links.consume(found.id(), now);
          Instant expiresAt = now.plus(ManageAccountHandler.TEMPORARY_PASSWORD_LIFETIME);
          accounts.applyPassword(id, hash, true, now, expiresAt);
          links.endOpen(id, Purpose.REPLACEMENT_CONFIRMATION, EndReason.SUPERSEDED, now);
          int revoked =
              sessions.revokeSessions(id, ManageAccountHandler.PASSWORD_RESET_REASON, now);
          audit.record(
              AuditEntry.byUser(
                  id,
                  REPLACED_EVENT,
                  "USER_ACCOUNT",
                  id.toString(),
                  null,
                  Map.of("expiresAt", expiresAt.toString(), "sessionsRevoked", revoked)));
          delivery.temporaryPassword(id, state.loginEmail(), temporary, expiresAt);
        });
  }

  /**
   * A Forgot password request (AC-S2-F12-005-01, 005-02). An Active account within its limit gets a
   * reset link, valid one hour; any earlier reset link ends at once.
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code RATE_LIMITED} (429) when the
   *     source address is over its limit
   */
  // TRACE: US-S2-F12-005 AC-S2-F12-005-01 AC-S2-F12-005-02
  public void requestPasswordReset(String email, InetAddress source) {
    limitAddress(source);
    Optional<UUID> account = accountByEmail(email);
    if (account.isEmpty()) {
      return;
    }
    UUID id = account.get();
    delivery.inTransactionWithoutResult(
        transaction,
        status -> {
          RecoveryAccount state = accounts.lockForRecovery(id).orElse(null);
          if (state == null || !state.active()) {
            return;
          }
          if (!limiter
              .acquire(RecoveryPolicies.PASSWORD_RESET, RateLimitSubject.account(id))
              .allowed()) {
            return;
          }
          Instant now = now();
          IssuedLink link = issue(id, Purpose.PASSWORD_RESET, now);
          audit.record(
              AuditEntry.withoutAccount(
                  ActorType.SYSTEM,
                  RESET_LINK_ISSUED_EVENT,
                  "USER_ACCOUNT",
                  id.toString(),
                  null,
                  Map.of("linkExpiresAt", link.expiresAt().toString())));
          delivery.passwordResetLink(
              id, state.loginEmail(), url(RESET_PATH, link.secret()), link.expiresAt());
        });
  }

  /**
   * Completes a Forgot password (AC-S2-F12-005-03 to 005-05): in one transaction the password is
   * replaced, the link consumed, any pending temporary password and its forced change ended, the
   * replacement flow ended, and every session revoked. The owner is not signed in.
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code VALIDATION_FAILED} for a
   *     password that fails the policy, {@code LINK_UNUSABLE} (409) for an unusable link; nothing
   *     changes in either case
   */
  // TRACE: US-S2-F12-005 AC-S2-F12-005-03 AC-S2-F12-005-04 AC-S2-F12-005-05 AC-S2-F12-003-04
  // TRACE: BR-AUTH-187
  public void completePasswordReset(String token, String newPassword, InetAddress source) {
    limitAddress(source);
    validateNewPassword(newPassword);
    AccountActionLink found = linkOf(token, Purpose.PASSWORD_RESET);
    String hash = hasher.hash(newPassword);
    transaction.executeWithoutResult(status -> {
      Instant now = lockUsable(found).now();
      UUID id = found.accountId();
      accounts.applyPassword(id, hash, false, now, null);
      links.consume(found.id(), now);
      links.endOpen(id, Purpose.REPLACEMENT_CONFIRMATION, EndReason.FLOW_ENDED, now);
      int revoked = sessions.revokeSessions(id, ManageAccountHandler.PASSWORD_RESET_REASON, now);
      audit.record(
          AuditEntry.byUser(
              id,
              RESET_COMPLETED_EVENT,
              "USER_ACCOUNT",
              id.toString(),
              null,
              Map.of("sessionsRevoked", revoked, "forcedChange", false)));
    });
  }

  /** Counts the source address in its own transaction; over the limit is 429 (AC 004-06). */
  private void limitAddress(InetAddress source) {
    RateLimitDecision decision =
        transaction.execute(
            status -> limiter.acquire(RecoveryPolicies.ADDRESS, RateLimitSubject.address(source)));
    if (decision instanceof RateLimitDecision.Denied denied) {
      Duration wait = Duration.between(now(), denied.retryAt());
      throw IdentityErrorCode.rateLimited(wait.isNegative() ? Duration.ZERO : wait);
    }
  }

  private Optional<UUID> accountByEmail(String email) {
    if (email == null || email.isBlank() || email.length() > LoginEmail.MAX_LENGTH) {
      return Optional.empty();
    }
    return readAccounts.findByLoginEmail(LoginEmail.trimmed(email)).map(UserAccount::id);
  }

  /** The link of a token, without a lock; an unknown token or another purpose is refused. */
  private AccountActionLink linkOf(String token, Purpose purpose) {
    if (token == null || token.isBlank() || token.length() > MAX_TOKEN) {
      throw IdentityErrorCode.LINK_UNUSABLE.toException();
    }
    return links
        .findByDigest(digest(token.strip()))
        .filter(link -> link.purpose() == purpose)
        .orElseThrow(IdentityErrorCode.LINK_UNUSABLE::toException);
  }

  /** The locked account state and the instant read once both locks are held. */
  private record Locked(RecoveryAccount state, Instant now) {}

  /**
   * Locks {@code user_account}, then the link, and rechecks both (research R-10). The clock is read
   * only once both locks are held, so a lock wait never lets an expired link complete.
   *
   * @return the locked account state and that instant, for the checks and every write
   */
  private Locked lockUsable(AccountActionLink found) {
    RecoveryAccount state =
        accounts
            .lockForRecovery(found.accountId())
            .orElseThrow(IdentityErrorCode.LINK_UNUSABLE::toException);
    AccountActionLink locked =
        links.lock(found.id()).orElseThrow(IdentityErrorCode.LINK_UNUSABLE::toException);
    Instant now = now();
    if (!state.active() || !locked.usableAt(now)) {
      throw IdentityErrorCode.LINK_UNUSABLE.toException();
    }
    return new Locked(state, now);
  }

  /** Ends the older open link of the purpose and stores a new one (P-03). */
  private IssuedLink issue(UUID account, Purpose purpose, Instant now) {
    byte[] bytes = new byte[SECRET_BYTES];
    random.nextBytes(bytes);
    String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    Instant expiresAt = now.plus(AccountActionLink.LIFETIME);
    links.endOpen(account, purpose, EndReason.SUPERSEDED, now);
    links.issue(
        new AccountActionLink(UUID.randomUUID(), account, purpose, now, expiresAt, null, null),
        digest(secret));
    return new IssuedLink(secret, expiresAt);
  }

  private void validateNewPassword(String newPassword) {
    List<ValidationError> details = new ArrayList<>();
    if (newPassword == null || newPassword.isEmpty()) {
      details.add(new ValidationError("newPassword", "REQUIRED", "Is required."));
    } else {
      for (PasswordPolicy.Violation violation : policy.violations(newPassword)) {
        details.add(
            new ValidationError(
                "newPassword", violation.name(), "Does not meet the password policy."));
      }
    }
    if (!details.isEmpty()) {
      throw IdentityErrorCode.validation(details);
    }
  }

  private String url(String path, String secret) {
    return frontendBaseUrl + path + "?token=" + secret;
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  /** The SHA-256 of a link secret, in lower-case hex: the only form ever stored. */
  static String digest(String secret) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }

  private record IssuedLink(String secret, Instant expiresAt) {}
}
