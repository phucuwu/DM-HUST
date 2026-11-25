package vn.edu.hust.dmhust.modules.identity.application.auth.command;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.RefreshTokens;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Refresh-token rotation (research SD-03; DEC Q-03):
 *
 * <ol>
 *   <li>the token's session must be live, not idle and of an Active account; otherwise 401, and
 *       nothing is issued;
 *   <li>one conditional statement rotates the token; it succeeds only for an unrotated, unrevoked
 *       token, so of two parallel refreshes with one token at most one succeeds;
 *   <li>a still-live session whose token cannot be rotated means that token was already used: the
 *       whole session is revoked ({@code REFRESH_REUSE}). If the session died concurrently
 *       (deactivated, revoked, or idle) between the initial check and rotation, it is not
 *       misclassified as reuse.
 * </ol>
 *
 * A refresh is never activity: the session's {@code last_activity_at} is not touched (BQ-02).
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-05
@Service
public class RefreshCredentialHandler {

  public static final String REUSE = "REFRESH_REUSE";

  /** The rotated credential: a new access token is issued for this session. */
  public record Refreshed(UUID accountId, UUID sessionId, String refreshToken) {}

  private final SessionReadRepository readSessions;
  private final SessionWriteRepository statements;
  private final IdentityAuditEvents audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public RefreshCredentialHandler(
      SessionReadRepository readSessions,
      SessionWriteRepository statements,
      IdentityAuditEvents audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.readSessions = readSessions;
    this.statements = statements;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * @throws DomainException {@code AUTH_REQUIRED} for a missing, unknown, reused or no longer
   *     usable refresh token
   */
  public Refreshed refresh(String refreshToken) {
    if (refreshToken == null || refreshToken.isBlank()) {
      throw authRequired();
    }
    String hash = RefreshTokens.hash(refreshToken);
    SessionReadRepository.RefreshOwner owner =
        readSessions.refreshOwner(hash).orElseThrow(RefreshCredentialHandler::authRequired);
    Instant now = clock.instant();
    if (readSessions.peekSession(owner.sessionId(), owner.accountId(), now).isEmpty()) {
      throw authRequired();
    }
    String next = RefreshTokens.generate();
    Optional<UUID> rotated = statements.rotateRefreshToken(hash, RefreshTokens.hash(next), now);
    if (rotated.isEmpty()) {
      transaction.executeWithoutResult(status -> revokeForReuse(owner, now));
      throw authRequired();
    }
    return new Refreshed(owner.accountId(), owner.sessionId(), next);
  }

  private void revokeForReuse(SessionReadRepository.RefreshOwner owner, Instant now) {
    if (readSessions.peekSession(owner.sessionId(), owner.accountId(), now).isEmpty()) {
      return;
    }
    if (statements.revokeSession(owner.sessionId(), REUSE, now) == 1) {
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

  private static DomainException authRequired() {
    return IdentityErrorCode.AUTH_REQUIRED.toException();
  }
}
