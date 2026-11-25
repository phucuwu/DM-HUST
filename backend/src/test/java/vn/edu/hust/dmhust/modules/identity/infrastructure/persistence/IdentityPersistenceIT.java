package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.DmsSessionEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.RefreshTokenEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.AccountRoleJpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.DmsSessionJpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.RefreshTokenJpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.UserAccountJpaRepository;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * The JPA mappings of T021 and T022 against the real schema. Hibernate validates every mapping at
 * startup ({@code ddl-auto: validate}), {@code system_bootstrap} included; these tests also
 * round-trip the entities that the shared database can hold more than once.
 */
class IdentityPersistenceIT extends PostgresIT {

  private static final Instant NOW = Instant.parse("2026-11-21T08:00:00Z");

  @Autowired UserAccountJpaRepository accounts;
  @Autowired AccountRoleJpaRepository roles;
  @Autowired DmsSessionJpaRepository sessions;
  @Autowired RefreshTokenJpaRepository refreshTokens;

  @Test
  void accountsAreFoundByEmailTrimmedAndCaseInsensitively() {
    UUID id = UUID.randomUUID();
    String email = "Mixed." + id + "@Example.Test";
    accounts.save(UserAccountEntity.newStudent(id, "  " + email + " ", "{argon2}x", NOW));

    UserAccountEntity found =
        accounts.findByLoginEmail(" " + email.toUpperCase() + "  ").orElseThrow();
    assertThat(found.getId()).isEqualTo(id);
    assertThat(found.getLoginEmail()).isEqualTo(email);
    assertThat(found.getClassification()).isEqualTo(Classification.STUDENT);
    assertThat(found.isActive()).isTrue();
    assertThat(found.getFailedLoginCount()).isZero();
    assertThat(found.getVersion()).isZero();
  }

  @Test
  void rolesSessionsAndRefreshTokensRoundTrip() {
    UUID admin = UUID.randomUUID();
    accounts.save(
        UserAccountEntity.newStaff(
            admin, admin + "@example.test", "Admin", "{argon2}x", true, NOW, null));
    roles.save(new AccountRoleEntity(admin, RoleCode.SYSTEM_ADMINISTRATOR, NOW, null));
    UUID session = UUID.randomUUID();
    sessions.save(new DmsSessionEntity(session, admin, NOW));
    refreshTokens.save(new RefreshTokenEntity(UUID.randomUUID(), session, "e".repeat(64), NOW));

    assertThat(roles.findByAccountId(admin))
        .singleElement()
        .satisfies(r -> {
          assertThat(r.getRoleCode()).isEqualTo(RoleCode.SYSTEM_ADMINISTRATOR);
          assertThat(r.getClassification()).isEqualTo(Classification.STAFF);
        });
    assertThat(sessions.findById(session).orElseThrow().getRevokedAt()).isNull();
    assertThat(accounts.findById(admin).orElseThrow().isMustChangePassword()).isTrue();
  }
}
