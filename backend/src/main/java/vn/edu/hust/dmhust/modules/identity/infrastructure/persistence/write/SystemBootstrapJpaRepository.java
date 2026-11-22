package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.hust.dmhust.modules.identity.domain.entity.SystemBootstrapEntity;

/** The bootstrap marker row. */
public interface SystemBootstrapJpaRepository
    extends JpaRepository<SystemBootstrapEntity, String> {}
