package vn.edu.hust.dmhust.modules.housing.application.roomtype;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeRow;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.identity.application.authorization.RolePermissions;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

class ReadRoomTypeHandlerTest {

  private final RoomTypeReadRepository repository = mock(RoomTypeReadRepository.class);
  private final BusinessCalendar calendar =
      new BusinessCalendar(Clock.fixed(Instant.parse("2026-11-24T18:00:00Z"), ZoneOffset.UTC));

  private ReadRoomTypeHandler handler(RoleCode role) {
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
    return new ReadRoomTypeHandler(repository, grants, calendar);
  }

  @Test
  void missingGrantsDenyBeforeAnyQuery() {
    for (var role : List.of(RoleCode.STUDENT, RoleCode.SYSTEM_ADMINISTRATOR)) {
      var h = handler(role);
      var id = UUID.randomUUID();
      var page = PageRequest.of(0, 20, Sort.by("id"));
      assertThatThrownBy(() -> h.roomType(id)).isInstanceOf(AccessDeniedException.class);
      assertThatThrownBy(() -> h.roomTypes(null, page)).isInstanceOf(AccessDeniedException.class);
    }
    verifyNoInteractions(repository);
  }

  @Test
  void roomTypeUsesHanoiBusinessDate() {
    var id = UUID.randomUUID();
    var row =
        new RoomTypeRow(
            id,
            "Standard",
            "Desc",
            RecordStatus.ACTIVE,
            1,
            4,
            500000L,
            LocalDate.of(2026, 11, 25),
            2L);
    when(repository.roomType(id, LocalDate.of(2026, 11, 25))).thenReturn(Optional.of(row));
    assertThat(handler(RoleCode.HOUSING_MANAGER).roomType(id).monthlyRent()).isEqualTo(500000L);
  }
}
