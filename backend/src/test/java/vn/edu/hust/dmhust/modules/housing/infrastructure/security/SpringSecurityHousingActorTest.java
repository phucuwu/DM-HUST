package vn.edu.hust.dmhust.modules.housing.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;

/**
 * T020: only the HOUSING_MANAGER role passes, whatever else the caller holds; a System
 * Administrator gets no implicit housing right (research R2; DEP-1: roles and account id come from
 * {@link IdentityQueries}).
 */
class SpringSecurityHousingActorTest {

  private static SpringSecurityHousingActor actorFor(CurrentAccount account) {
    return new SpringSecurityHousingActor(() -> Optional.ofNullable(account));
  }

  private static CurrentAccount account(UUID id, RoleCode... roles) {
    Set<RoleCode> roleSet = Arrays.stream(roles).collect(Collectors.toSet());
    Classification classification =
        roleSet.contains(RoleCode.STUDENT) ? Classification.STUDENT : Classification.STAFF;
    return new CurrentAccount(id, UUID.randomUUID(), classification, roleSet, false);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aHousingManagerPassesAndIsIdentifiedByTheAccountId() {
    UUID id = UUID.randomUUID();
    SpringSecurityHousingActor actor = actorFor(account(id, RoleCode.HOUSING_MANAGER));
    assertThat(actor.requireHousingManager()).isEqualTo(id);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aHousingManagerWhoIsAlsoAdministratorPasses() {
    UUID id = UUID.randomUUID();
    SpringSecurityHousingActor actor =
        actorFor(account(id, RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.HOUSING_MANAGER));
    assertThat(actor.requireHousingManager()).isEqualTo(id);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void everyOtherRoleIsRefused() {
    for (RoleCode role :
        List.of(
            RoleCode.SYSTEM_ADMINISTRATOR,
            RoleCode.ACCOMMODATION_STAFF,
            RoleCode.FINANCE_STAFF,
            RoleCode.MAINTENANCE_STAFF,
            RoleCode.STUDENT)) {
      SpringSecurityHousingActor actor = actorFor(account(UUID.randomUUID(), role));
      assertThatThrownBy(actor::requireHousingManager)
          .as(role.name())
          .isInstanceOf(AccessDeniedException.class);
    }
    SpringSecurityHousingActor noRoles = actorFor(account(UUID.randomUUID()));
    assertThatThrownBy(noRoles::requireHousingManager).isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void anAnonymousOrMissingCallerIsRefused() {
    SpringSecurityHousingActor actor = actorFor(null);
    assertThatThrownBy(actor::requireHousingManager).isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aRoleWithoutAnAccountIdAsNameIsRefused() {
    SpringSecurityHousingActor actor = actorFor(account(null, RoleCode.HOUSING_MANAGER));
    assertThatThrownBy(actor::requireHousingManager).isInstanceOf(AccessDeniedException.class);
  }
}
