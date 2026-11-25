package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.IdentityStatements;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.RefreshTokenEntity;

/**
 * Refresh-token rows: inserted here; rotated and revoked only through {@link IdentityStatements}.
 */
public interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenEntity, UUID> {}
