package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** The bootstrap marker row. */
public interface SystemBootstrapRepository extends JpaRepository<SystemBootstrapEntity, String> {}
