package vn.edu.hust.dmhust.modules.housing.application;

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
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

/**
 * T020: {@link HousingActor} delegates authorization to {@link Permissions} and resolves the
 * account id through {@link IdentityQueries}.
 */
class HousingActorTest {

  private static HousingActor actorFor(CurrentAccount account) {
    Permissions permissions =
        new Permissions() {
          @Override
          public boolean allows(Operation operation) {
            return account != null && account.hasRole(RoleCode.HOUSING_MANAGER);
          }

          @Override
          public void require(Operation operation) {
            if (!allows(operation)) {
              throw new AccessDeniedException("Housing Manager role required");
            }
          }
        };
    IdentityQueries identity = () -> Optional.ofNullable(account);
    return new HousingActor(permissions, identity);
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
    HousingActor actor = actorFor(account(id, RoleCode.HOUSING_MANAGER));
    assertThat(actor.require(Operation.ROOM_CREATE)).isEqualTo(id);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aHousingManagerWhoIsAlsoAdministratorPasses() {
    UUID id = UUID.randomUUID();
    HousingActor actor =
        actorFor(account(id, RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.HOUSING_MANAGER));
    assertThat(actor.require(Operation.BUILDING_MANAGE)).isEqualTo(id);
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
      HousingActor actor = actorFor(account(UUID.randomUUID(), role));
      assertThatThrownBy(() -> actor.require(Operation.ROOM_CREATE))
          .as(role.name())
          .isInstanceOf(AccessDeniedException.class);
    }
    HousingActor noRoles = actorFor(account(UUID.randomUUID()));
    assertThatThrownBy(() -> noRoles.require(Operation.ROOM_CREATE))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void anAnonymousOrMissingCallerIsRefused() {
    HousingActor actor = actorFor(null);
    assertThatThrownBy(() -> actor.require(Operation.ROOM_CREATE))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aRoleWithoutAnAccountIdIsRefused() {
    HousingActor actor = actorFor(account(null, RoleCode.HOUSING_MANAGER));
    assertThatThrownBy(() -> actor.require(Operation.ROOM_CREATE))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.kind()).isEqualTo(ErrorKind.FORBIDDEN));
  }
}
