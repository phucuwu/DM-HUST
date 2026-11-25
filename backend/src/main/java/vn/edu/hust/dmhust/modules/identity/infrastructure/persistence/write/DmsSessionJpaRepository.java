package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.IdentityStatements;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.DmsSessionEntity;

/** Session rows: inserted here; changed only through {@link IdentityStatements}. */
public interface DmsSessionJpaRepository extends JpaRepository<DmsSessionEntity, UUID> {}
