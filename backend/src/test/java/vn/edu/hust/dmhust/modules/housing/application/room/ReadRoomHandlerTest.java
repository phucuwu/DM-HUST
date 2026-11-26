package vn.edu.hust.dmhust.modules.housing.application.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomRow;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.identity.application.authorization.RolePermissions;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

class ReadRoomHandlerTest {

  private final RoomReadRepository repository = mock(RoomReadRepository.class);
  private final BusinessCalendar calendar =
      new BusinessCalendar(Clock.fixed(Instant.parse("2026-11-24T18:00:00Z"), ZoneOffset.UTC));

  private ReadRoomHandler handler(RoleCode role) {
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
    return new ReadRoomHandler(repository, grants, calendar);
  }

  @Test
  void missingGrantsDenyBeforeAnyQuery() {
    for (var role : List.of(RoleCode.STUDENT, RoleCode.SYSTEM_ADMINISTRATOR)) {
      var h = handler(role);
      var id = UUID.randomUUID();
      var page = PageRequest.of(0, 20, Sort.by("id"));
      assertThatThrownBy(() -> h.room(id)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.rooms(null, null, null, page))
          .isInstanceOf(AccessDeniedException.class);
    }
    verifyNoInteractions(repository);
  }

  @Test
  void maintenanceNeverSeesRentAndBusinessDateUsesHanoi() {
    var id = UUID.randomUUID();
    var room =
        new RoomRow(
            id,
            UUID.randomUUID(),
            "A",
            "1",
            "101",
            RoomStatus.AVAILABLE,
            UUID.randomUUID(),
            "Type",
            1,
            4,
            500000L,
            7);
    when(repository.room(id, LocalDate.of(2026, 11, 25))).thenReturn(Optional.of(room));
    assertThat(handler(RoleCode.MAINTENANCE_STAFF).room(id).monthlyRent()).isNull();
    assertThat(handler(RoleCode.HOUSING_MANAGER).room(id).monthlyRent()).isEqualTo(500000L);
    when(repository.rooms(eq(null), eq(null), eq(null), eq(LocalDate.of(2026, 11, 25)), any()))
        .thenReturn(new ReadSlice<>(List.of(room), 1));
    assertThat(
            handler(RoleCode.MAINTENANCE_STAFF)
                .rooms(null, null, null, PageRequest.of(0, 20, Sort.by("id")))
                .getContent()
                .getFirst()
                .monthlyRent())
        .isNull();
  }

  @Test
  void malformedFloorIsRejected() {
    var h = handler(RoleCode.HOUSING_MANAGER);
    for (var floor : List.of("0", "01", "bad", "-1")) {
      assertThatThrownBy(() -> h.rooms(null, floor, null, PageRequest.of(0, 20, Sort.by("id"))))
          .isInstanceOf(DomainException.class);
    }
  }
}
