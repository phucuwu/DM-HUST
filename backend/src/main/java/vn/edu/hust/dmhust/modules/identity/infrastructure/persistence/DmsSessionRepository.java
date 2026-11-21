package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Session rows: inserted here; changed only through {@link IdentityStatements}. */
public interface DmsSessionRepository extends JpaRepository<DmsSessionEntity, UUID> {}
