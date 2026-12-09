package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Google identity links and the authorization requests that lead to them (S2-F12 slice S10). A link
 * is never updated or deleted (BR-AUTH-179).
 */
public interface GoogleIdentityWriteRepository {

  /** A consumed authorization request. {@code accountId} is set for {@code LINK} only. */
  record AuthorizationRequest(String bindingDigest, String nonce, String purpose, UUID accountId) {}

  void issueRequest(
      UUID id,
      String stateDigest,
      String bindingDigest,
      String nonce,
      String purpose,
      UUID accountId,
      Instant at,
      Instant expiresAt);

  /**
   * Marks the request with this state digest consumed, if it is unexpired and unconsumed, and
   * returns it; a second call for the same state finds nothing.
   */
  Optional<AuthorizationRequest> consume(String stateDigest, Instant now);

  /** Locks the account {@code FOR UPDATE}; false for an unknown account. */
  boolean lockAccount(UUID accountId);

  /** Whether the account already has a linked identity. */
  boolean hasLink(UUID accountId);

  /** The account a Google identity is linked to, Active or not. */
  Optional<UUID> accountOf(String issuer, String subject);

  /**
   * Links the identity to the account.
   *
   * @throws DuplicateGoogleIdentityException when the account or the identity is linked already
   */
  void link(UUID accountId, String issuer, String subject, Instant at);
}
