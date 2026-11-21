package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A refresh token ({@code refresh_token}); only the SHA-256 of the opaque value is stored (SD-03).
 * No {@code @Version}: rotation and revocation are conditional statements in {@link
 * IdentityStatements}.
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-05
@Entity
@Table(name = "refresh_token")
public class RefreshTokenEntity {

  @Id private UUID id;

  @Column(name = "session_id", nullable = false, updatable = false)
  private UUID sessionId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "token_hash", nullable = false, length = 64, updatable = false)
  private String tokenHash;

  @Column(name = "issued_at", nullable = false, updatable = false)
  private Instant issuedAt;

  @Column(name = "rotated_at", updatable = false)
  private Instant rotatedAt;

  @Column(name = "revoked_at", updatable = false)
  private Instant revokedAt;

  // TRACE: US-S1-F02-003 AC-S1-F02-003-05
  protected RefreshTokenEntity() {}

  public RefreshTokenEntity(UUID id, UUID sessionId, String tokenHash, Instant issuedAt) {
    this.id = id;
    this.sessionId = sessionId;
    this.tokenHash = tokenHash;
    this.issuedAt = issuedAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getSessionId() {
    return sessionId;
  }

  public String getTokenHash() {
    return tokenHash;
  }

  public Instant getIssuedAt() {
    return issuedAt;
  }

  public Instant getRotatedAt() {
    return rotatedAt;
  }

  public Instant getRevokedAt() {
    return revokedAt;
  }
}
