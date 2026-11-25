package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;

class UserAccountMappingTest {

  @Test
  void convertingAnExistingAccountPreservesLifecycleSecurityAndVersionState() {
    Instant created = Instant.parse("2026-11-20T00:00:00Z");
    Instant updated = created.plusSeconds(60);
    UserAccount account =
        new UserAccount(
            UUID.randomUUID(),
            "staff@example.test",
            Classification.STAFF,
            "Staff member",
            "test-hash",
            true,
            updated,
            4,
            updated.plusSeconds(900),
            false,
            updated,
            created,
            UUID.randomUUID(),
            updated,
            UUID.randomUUID(),
            7L);

    assertThat(UserAccountEntity.fromDomain(account).toDomain()).isEqualTo(account);
  }
}
