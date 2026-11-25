package vn.edu.hust.dmhust.modules.housing.application;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.housing.application.directory.query.ReadHousingDirectoryHandler;
import vn.edu.hust.dmhust.modules.housing.application.port.read.*;
import vn.edu.hust.dmhust.modules.housing.application.port.read.DirectoryViews.*;
import vn.edu.hust.dmhust.modules.housing.domain.*;
import vn.edu.hust.dmhust.modules.identity.application.authorization.RolePermissions;
import vn.edu.hust.dmhust.modules.identity.contract.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

class ReadHousingDirectoryHandlerTest {
  private final HousingDirectoryRepository repository = mock(HousingDirectoryRepository.class);
  private final BusinessCalendar calendar =
      new BusinessCalendar(Clock.fixed(Instant.parse("2026-11-24T18:00:00Z"), ZoneOffset.UTC));

  private ReadHousingDirectoryHandler handler(RoleCode role) {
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
    return new ReadHousingDirectoryHandler(repository, grants, calendar);
  }

  @Test
  void missingGrantsDenyBeforeAnyQuery() {
    for (var role : List.of(RoleCode.STUDENT, RoleCode.SYSTEM_ADMINISTRATOR)) {
      var h = handler(role);
      var id = UUID.randomUUID();
      var page = PageRequest.of(0, 20, Sort.by("id"));
      assertThatThrownBy(() -> h.building(id)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.roomType(id)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.room(id)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.buildings(null, page)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.roomTypes(null, page)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.rooms(null, null, null, page))
          .isInstanceOf(AccessDeniedException.class);
    }
    verifyNoInteractions(repository);
  }

  @Test
  void maintenanceNeverSeesRentAndBusinessDateUsesHanoi() {
    var id = UUID.randomUUID();
    var room =
        new RoomView(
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
        .thenReturn(new HousingDirectoryRepository.Slice<>(List.of(room), 1));
    assertThat(
            handler(RoleCode.MAINTENANCE_STAFF)
                .rooms(null, null, null, PageRequest.of(0, 20, Sort.by("id")))
                .getContent()
                .getFirst()
                .monthlyRent())
        .isNull();
  }

  @Test
  void unsortedPageUsesAscendingIdOrder() {
    var window = new HousingDirectoryRepository.Window(0, 20, false);
    when(repository.buildings(null, window))
        .thenReturn(new HousingDirectoryRepository.Slice<>(List.of(), 0));
    assertThat(handler(RoleCode.HOUSING_MANAGER).buildings(null, PageRequest.of(0, 20))).isEmpty();
    verify(repository).buildings(null, window);
  }

  @Test
  void missingDetailAndMalformedFloorAreRejected() {
    var h = handler(RoleCode.HOUSING_MANAGER);
    var id = UUID.randomUUID();
    when(repository.building(id)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> h.building(id))
        .isInstanceOf(vn.edu.hust.dmhust.platform.error.DomainException.class);
    for (var floor : List.of("0", "01", "bad", "-1"))
      assertThatThrownBy(() -> h.rooms(null, floor, null, PageRequest.of(0, 20, Sort.by("id"))))
          .isInstanceOf(vn.edu.hust.dmhust.platform.error.DomainException.class);
  }
}
