package vn.edu.hust.dmhust.modules.housing.application.room.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingViews.RoomView;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.port.read.HousingReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomReservationProbe;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.HousingWrite;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Regression test: missing active associations in {@link ManageRoomsHandler} degrade gracefully.
 */
class ManageRoomsHandlerTest {

  @Test
  void updateHandlesMissingActiveAssociationWithoutThrowingIllegalStateException() {
    UUID actorId = UUID.randomUUID();
    UUID roomId = UUID.randomUUID();
    UUID buildingId = UUID.randomUUID();
    LocalDate today = LocalDate.of(2026, 11, 25);

    HousingActor actor = mock(HousingActor.class);
    when(actor.require(Operation.ROOM_UPDATE_METADATA)).thenReturn(actorId);

    BuildingWriteRepository buildings = mock(BuildingWriteRepository.class);
    RoomTypeWriteRepository types = mock(RoomTypeWriteRepository.class);
    RoomWriteRepository rooms = mock(RoomWriteRepository.class);
    Room room = Room.of(roomId, buildingId, "1", "101", RoomStatus.AVAILABLE);
    when(rooms.findForUpdate(roomId)).thenReturn(Optional.of(new Versioned<>(room, 0L)));

    HousingReadRepository queries = mock(HousingReadRepository.class);
    when(queries.roomTypeAt(roomId, today)).thenReturn(Optional.empty());
    when(queries.buildingCode(buildingId)).thenReturn(Optional.empty());

    RoomReservationProbe reservations = mock(RoomReservationProbe.class);
    HousingWrite write = mock(HousingWrite.class);
    when(write.run(any())).thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());

    AuditRecorder audit = mock(AuditRecorder.class);
    BusinessCalendar calendar = mock(BusinessCalendar.class);
    when(calendar.today()).thenReturn(today);
    Clock clock = Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC);

    ManageRoomsHandler handler =
        new ManageRoomsHandler(
            actor, buildings, types, rooms, queries, reservations, write, audit, calendar, clock);

    Outcome<RoomView> outcome = handler.update(roomId, 0L, null);

    assertThat(outcome.changed()).isFalse();
    RoomView view = outcome.value();
    assertThat(view.id()).isEqualTo(roomId);
    assertThat(view.buildingCode()).isNull();
    assertThat(view.roomTypeId()).isNull();
    assertThat(view.roomTypeName()).isNull();
    assertThat(view.capacityVersion()).isNull();
    assertThat(view.bedCapacity()).isNull();
    assertThat(view.monthlyRent()).isNull();
  }

  @Test
  void createChecksNumberTakenViaRoomWriteRepository() {
    UUID actorId = UUID.randomUUID();
    UUID buildingId = UUID.randomUUID();
    UUID roomTypeId = UUID.randomUUID();

    HousingActor actor = mock(HousingActor.class);
    when(actor.require(Operation.ROOM_CREATE)).thenReturn(actorId);

    BuildingWriteRepository buildings = mock(BuildingWriteRepository.class);
    when(buildings.findForShare(buildingId))
        .thenReturn(Optional.of(Building.of(buildingId, "B1", "Address", 5, RecordStatus.ACTIVE)));
    RoomTypeWriteRepository types = mock(RoomTypeWriteRepository.class);
    when(types.findForShare(roomTypeId))
        .thenReturn(Optional.of(RoomType.of(roomTypeId, "Standard", "Desc", RecordStatus.ACTIVE)));

    RoomWriteRepository rooms = mock(RoomWriteRepository.class);
    when(rooms.numberTaken(eq(buildingId), eq("101"), any())).thenReturn(true);

    HousingReadRepository queries = mock(HousingReadRepository.class);
    RoomReservationProbe reservations = mock(RoomReservationProbe.class);
    HousingWrite write = mock(HousingWrite.class);
    when(write.run(any())).thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());

    AuditRecorder audit = mock(AuditRecorder.class);
    BusinessCalendar calendar = mock(BusinessCalendar.class);
    Clock clock = Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC);

    ManageRoomsHandler handler =
        new ManageRoomsHandler(
            actor, buildings, types, rooms, queries, reservations, write, audit, calendar, clock);

    assertThatThrownBy(() -> handler.create(buildingId, "1", "101", roomTypeId))
        .isInstanceOf(DomainException.class)
        .hasMessage(HousingError.ROOM_NUMBER_TAKEN.message());
    verify(rooms).numberTaken(eq(buildingId), eq("101"), any());
    verify(write, never()).create(any(Room.class), any(), any());
  }
}
