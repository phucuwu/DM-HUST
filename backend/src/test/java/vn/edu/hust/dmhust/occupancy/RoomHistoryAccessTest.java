package vn.edu.hust.dmhust.occupancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.identity.contract.*;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.occupancy.application.*;
import vn.edu.hust.dmhust.modules.occupancy.application.history.query.ReadRoomHistoryHandler;
import vn.edu.hust.dmhust.modules.occupancy.domain.repository.read.*;

class RoomHistoryAccessTest {
  @Test
  @Tag("AC-S1-F05-002-02")
  @Tag("AC-S1-F05-002-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void eachReadRequiresItsOwnOperationEvenWithoutADataSource() {
    var permissions = mock(Permissions.class);
    doThrow(new AccessDeniedException("rent denied"))
        .when(permissions)
        .require(Operation.ROOM_RENT_HISTORY_READ);
    var account =
        new CurrentAccount(
            UUID.randomUUID(),
            UUID.randomUUID(),
            Classification.STAFF,
            Set.of(RoleCode.HOUSING_MANAGER),
            false);
    var reader =
        new ReadRoomHistoryHandler(
            new DashboardAccess(permissions, () -> Optional.of(account)), Optional.empty());
    assertThatThrownBy(() -> reader.rents(null)).isInstanceOf(AccessDeniedException.class);
    assertThat(reader.capacities(null).source()).isEqualTo("UNAVAILABLE");
    verify(permissions).require(Operation.ROOM_CAPACITY_HISTORY_READ);
    doThrow(new AccessDeniedException("capacity denied"))
        .when(permissions)
        .require(Operation.ROOM_CAPACITY_HISTORY_READ);
    assertThatThrownBy(() -> reader.capacities(null)).isInstanceOf(AccessDeniedException.class);
  }
}
