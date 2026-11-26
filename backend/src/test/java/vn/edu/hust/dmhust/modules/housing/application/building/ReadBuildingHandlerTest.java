package vn.edu.hust.dmhust.modules.housing.application.building;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.housing.application.port.read.BuildingReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.identity.application.authorization.RolePermissions;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ReadBuildingHandlerTest {

  private final BuildingReadRepository repository = mock(BuildingReadRepository.class);

  private ReadBuildingHandler handler(RoleCode role) {
    IdentityQueries identity =
        () ->
            Optional.of(
                new CurrentAccount(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    role == RoleCode.STUDENT ? Classification.STUDENT : Classification.STAFF,
                    Set.of(role),
                    false));
    Permissions grants = new RolePermissions(identity);
    return new ReadBuildingHandler(repository, grants);
  }

  @Test
  void missingGrantsDenyBeforeAnyQuery() {
    for (var role : List.of(RoleCode.STUDENT, RoleCode.SYSTEM_ADMINISTRATOR)) {
      var h = handler(role);
      var id = UUID.randomUUID();
      var page = PageRequest.of(0, 20, Sort.by("id"));
      assertThatThrownBy(() -> h.building(id)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.buildings(null, page)).isInstanceOf(AccessDeniedException.class);
    }
    verifyNoInteractions(repository);
  }

  @Test
  void unsortedPageUsesAscendingIdOrder() {
    var window = new ReadWindow(0, 20, false);
    when(repository.buildings(null, window)).thenReturn(new ReadSlice<>(List.of(), 0));
    assertThat(handler(RoleCode.HOUSING_MANAGER).buildings(null, PageRequest.of(0, 20))).isEmpty();
    verify(repository).buildings(null, window);
  }

  @Test
  void missingDetailIsRejected() {
    var h = handler(RoleCode.HOUSING_MANAGER);
    var id = UUID.randomUUID();
    when(repository.building(id)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> h.building(id)).isInstanceOf(DomainException.class);
  }
}
