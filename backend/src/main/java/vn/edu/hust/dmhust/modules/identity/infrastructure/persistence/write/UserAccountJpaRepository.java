package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.UserAccountEntity;

/** Accounts. Lookups by email are trimmed and case-insensitive, as the unique index is. */
// TRACE: US-S1-F02-010 AC-S1-F02-010-02
public interface UserAccountJpaRepository extends JpaRepository<UserAccountEntity, UUID> {

  @Query("select a from UserAccountEntity a where lower(a.loginEmail) = lower(trim(:email))")
  Optional<UserAccountEntity> findByLoginEmail(@Param("email") String email);
}
