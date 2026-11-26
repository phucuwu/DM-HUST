package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.jpa;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.DmsSessionEntity;

/** Session rows: inserted here; changed only through the session repository adapters. */
public interface DmsSessionJpaRepository extends JpaRepository<DmsSessionEntity, UUID> {}
