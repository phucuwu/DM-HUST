package vn.edu.hust.dmhust.modules.housing.application.building.command;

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
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingViews.BuildingView;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.HousingWrite;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ManageBuildingsHandlerTest {

  private UUID actorId;
  private BuildingWriteRepository buildings;
  private HousingWrite write;
  private ManageBuildingsHandler handler;

  @BeforeEach
  void setUp() {
    actorId = UUID.randomUUID();
    HousingActor actor = mock(HousingActor.class);
    when(actor.require(Operation.BUILDING_MANAGE)).thenReturn(actorId);
    buildings = mock(BuildingWriteRepository.class);
    write = mock(HousingWrite.class);
    when(write.run(any())).thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());
    AuditRecorder audit = mock(AuditRecorder.class);
    Clock clock = Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC);
    handler = new ManageBuildingsHandler(actor, buildings, write, audit, clock);
  }

  @Test
  void createChecksCodeTakenViaBuildingWriteRepository() {
    when(buildings.codeTaken(eq("B1"), any())).thenReturn(true);

    assertThatThrownBy(() -> handler.create("B1", "Address 1", 5))
        .isInstanceOf(DomainException.class)
        .hasMessage(HousingError.BUILDING_CODE_TAKEN.message());
    verify(write, never()).create(any(Building.class), any(), any());
  }

  @Test
  void editChecksHighestUsedFloorAndCodeTakenViaBuildingWriteRepository() {
    UUID id = UUID.randomUUID();
    Building stored = Building.of(id, "B1", "Old Address", 5, RecordStatus.ACTIVE);
    when(buildings.findForUpdate(id)).thenReturn(Optional.of(new Versioned<>(stored, 1L)));
    when(buildings.highestUsedFloor(id)).thenReturn(4L);
    when(buildings.codeTaken("B2", id)).thenReturn(false);
    when(write.update(any(Building.class), eq(actorId), any())).thenReturn(2L);

    Outcome<BuildingView> outcome = handler.edit(id, 1L, "B2", null, 4);

    assertThat(outcome.changed()).isTrue();
    assertThat(outcome.value().code()).isEqualTo("B2");
    assertThat(outcome.value().floorCount()).isEqualTo(4);
    verify(buildings).highestUsedFloor(id);
    verify(buildings).codeTaken("B2", id);
  }

  @Test
  void deactivateChecksHasNonInactiveRoomViaBuildingWriteRepository() {
    UUID id = UUID.randomUUID();
    Building stored = Building.of(id, "B1", "Address", 5, RecordStatus.ACTIVE);
    when(buildings.findForUpdate(id)).thenReturn(Optional.of(new Versioned<>(stored, 1L)));
    when(buildings.hasNonInactiveRoom(id)).thenReturn(false);
    when(write.update(any(Building.class), eq(actorId), any())).thenReturn(2L);

    Outcome<BuildingView> outcome = handler.deactivate(id);

    assertThat(outcome.changed()).isTrue();
    assertThat(outcome.value().status()).isEqualTo(RecordStatus.INACTIVE);
    verify(buildings).hasNonInactiveRoom(id);
  }

  @Test
  void deleteChecksHasAnyRoomViaBuildingWriteRepository() {
    UUID id = UUID.randomUUID();
    Building stored = Building.of(id, "B1", "Address", 5, RecordStatus.INACTIVE);
    when(buildings.findForUpdate(id)).thenReturn(Optional.of(new Versioned<>(stored, 1L)));
    when(buildings.hasAnyRoom(id)).thenReturn(false);

    handler.delete(id);

    verify(buildings).hasAnyRoom(id);
    verify(write).softDeleteBuilding(eq(id), eq(actorId), any());
  }
}
