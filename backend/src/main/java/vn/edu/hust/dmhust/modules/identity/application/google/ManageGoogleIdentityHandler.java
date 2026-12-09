package vn.edu.hust.dmhust.modules.identity.application.google;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.google.port.GoogleOidc;
import vn.edu.hust.dmhust.modules.identity.application.google.port.GoogleOidc.GoogleSubject;
import vn.edu.hust.dmhust.modules.identity.application.google.port.GoogleRejectedException;
import vn.edu.hust.dmhust.modules.identity.application.recovery.RecoveryPolicies;
import vn.edu.hust.dmhust.modules.identity.application.session.LinkedIdentitySignIn;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateGoogleIdentityException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.GoogleIdentityWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.GoogleIdentityWriteRepository.AuthorizationRequest;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitDecision;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitSubject;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimiter;

/**
 * Linking a personal Google identity and signing in with it (S2-F12 slice S10, US-S2-F12-006). Each
 * start stores one authorization request: the SHA-256 of a random state and of a random browser
 * binding, a random nonce and, for a link, the signed-in account. The callback consumes the request
 * once, checks the binding cookie, has Google's ID token verified, and only then changes anything.
 * An identity is matched by issuer and subject, never by email, and Google never creates an account
 * (constitution §III; BR-AUTH-177).
 */
@Service
public class ManageGoogleIdentityHandler {

  public static final String LINKED_EVENT = "GOOGLE_IDENTITY_LINKED";
  public static final String LINK = "LINK";
  public static final String SIGN_IN = "SIGN_IN";

  /** How long the browser has to come back from Google. */
  public static final Duration REQUEST_LIFETIME = Duration.ofMinutes(10);

  private static final Logger LOG = LoggerFactory.getLogger(ManageGoogleIdentityHandler.class);

  private final IdentityQueries identity;
  private final GoogleOidc google;
  private final GoogleIdentityWriteRepository links;
  private final LinkedIdentitySignIn sessions;
  private final IdentityAuditEvents audit;
  private final RateLimiter limiter;
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public ManageGoogleIdentityHandler(
      IdentityQueries identity,
      GoogleOidc google,
      GoogleIdentityWriteRepository links,
      LinkedIdentitySignIn sessions,
      IdentityAuditEvents audit,
      RateLimiter limiter,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.google = google;
    this.links = links;
    this.sessions = sessions;
    this.audit = audit;
    this.limiter = limiter;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * Starts linking for the signed-in account.
   *
   * @throws DomainException {@code GOOGLE_NOT_CONFIGURED} (409) without Google settings; {@code
   *     GOOGLE_ALREADY_LINKED} (409) when the account has a link (AC-S2-F12-006-02)
   */
  // TRACE: US-S2-F12-006 AC-S2-F12-006-01 AC-S2-F12-006-02
  public GoogleStart startLink() {
    CurrentAccount account =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    requireConfigured();
    if (links.hasLink(account.accountId())) {
      throw IdentityErrorCode.GOOGLE_ALREADY_LINKED.toException();
    }
    return start(LINK, account.accountId());
  }

  /**
   * Starts Google sign-in for anyone; counted per source address like account recovery.
   *
   * @throws DomainException {@code GOOGLE_NOT_CONFIGURED} (409); {@code RATE_LIMITED} (429)
   */
  // TRACE: US-S2-F12-006 AC-S2-F12-006-04
  public GoogleStart startSignIn(InetAddress source) {
    requireConfigured();
    RateLimitDecision decision =
        transaction.execute(
            status -> limiter.acquire(RecoveryPolicies.ADDRESS, RateLimitSubject.address(source)));
    if (decision instanceof RateLimitDecision.Denied denied) {
      Duration wait = Duration.between(now(), denied.retryAt());
      throw IdentityErrorCode.rateLimited(wait.isNegative() ? Duration.ZERO : wait);
    }
    return start(SIGN_IN, null);
  }

  /**
   * Completes the request Google sent the browser back with. Never throws for a Google or request
   * problem: it answers {@link GoogleOutcome.Result#FAILED} with a fixed reason, and the account
   * and its sessions are then unchanged (AC-S2-F12-006-03).
   */
  // TRACE: US-S2-F12-006 AC-S2-F12-006-01 AC-S2-F12-006-02 AC-S2-F12-006-03 AC-S2-F12-006-04
  // TRACE: BR-AUTH-76 BR-AUTH-154 BR-AUTH-155 BR-AUTH-177 BR-AUTH-178 BR-AUTH-180
  public GoogleOutcome complete(String state, String code, String error, String binding) {
    if (state == null || state.isBlank() || state.length() > 200) {
      return GoogleOutcome.failed("REQUEST_INVALID");
    }
    Instant now = now();
    Optional<AuthorizationRequest> consumed =
        transaction.execute(status -> links.consume(digest(state), now));
    if (consumed.isEmpty()) {
      return GoogleOutcome.failed("REQUEST_INVALID");
    }
    AuthorizationRequest request = consumed.get();
    if (binding == null
        || !MessageDigest.isEqual(
            digest(binding).getBytes(StandardCharsets.US_ASCII),
            request.bindingDigest().getBytes(StandardCharsets.US_ASCII))) {
      return GoogleOutcome.failed("REQUEST_INVALID");
    }
    if (error != null || code == null || code.isBlank()) {
      return GoogleOutcome.failed("CANCELLED");
    }
    GoogleSubject subject;
    try {
      subject = google.verify(code, request.nonce());
    } catch (GoogleRejectedException e) {
      LOG.warn("Google result rejected: {}", e.getMessage());
      return GoogleOutcome.failed("GOOGLE_FAILED");
    }
    return LINK.equals(request.purpose()) ? link(request.accountId(), subject) : signIn(subject);
  }

  private GoogleOutcome link(UUID accountId, GoogleSubject subject) {
    try {
      return transaction.execute(status -> {
        if (!links.lockAccount(accountId)) {
          return GoogleOutcome.failed("REQUEST_INVALID");
        }
        if (links.hasLink(accountId)) {
          return GoogleOutcome.failed("ALREADY_LINKED");
        }
        if (links.accountOf(subject.issuer(), subject.subject()).isPresent()) {
          return GoogleOutcome.failed("IDENTITY_IN_USE");
        }
        Instant at = now();
        links.link(accountId, subject.issuer(), subject.subject(), at);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("issuer", subject.issuer());
        values.put("linkedAt", at.toString());
        audit.record(
            AuditEntry.byUser(
                accountId, LINKED_EVENT, "USER_ACCOUNT", accountId.toString(), null, values));
        return GoogleOutcome.linked();
      });
    } catch (DuplicateGoogleIdentityException e) {
      // A concurrent link of the same identity or account committed first.
      return GoogleOutcome.failed("IDENTITY_IN_USE");
    }
  }

  private GoogleOutcome signIn(GoogleSubject subject) {
    Optional<UUID> account = links.accountOf(subject.issuer(), subject.subject());
    if (account.isEmpty()) {
      return GoogleOutcome.failed("NOT_LINKED");
    }
    try {
      return GoogleOutcome.signedIn(sessions.signInLinked(account.get()));
    } catch (DomainException refused) {
      return GoogleOutcome.failed("NOT_ELIGIBLE");
    }
  }

  private GoogleStart start(String purpose, UUID accountId) {
    String state = secret();
    String binding = secret();
    String nonce = secret();
    Instant now = now();
    transaction.executeWithoutResult(status ->
        links.issueRequest(
            UUID.randomUUID(),
            digest(state),
            digest(binding),
            nonce,
            purpose,
            accountId,
            now,
            now.plus(REQUEST_LIFETIME)));
    return new GoogleStart(google.authorizationUrl(state, nonce), binding);
  }

  private void requireConfigured() {
    if (!google.configured()) {
      throw IdentityErrorCode.GOOGLE_NOT_CONFIGURED.toException();
    }
  }

  private String secret() {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  static String digest(String secret) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
