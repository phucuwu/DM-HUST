package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Refresh-token rows: inserted here; rotated and revoked only through {@link IdentityStatements}.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {}
