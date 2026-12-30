package vn.edu.hust.dmhust.modules.housing.application.roomtype;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.HousingObligations;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeFiguresRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.ChangeKind;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.HousingChange;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

class ManageRoomTypeHandlerTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 11, 25);

  private UUID actorId;
  private HousingActor actor;
  private RoomTypeWriteRepository types;
  private RoomTypeReadRepository queries;
  private HousingObligations obligations;
  private ManageRoomTypeHandler handler;

  @BeforeEach
  void setUp() {
    actorId = UUID.randomUUID();
    actor = mock(HousingActor.class);
    types = mock(RoomTypeWriteRepository.class);
    queries = mock(RoomTypeReadRepository.class);
    AuditRecorder audit = mock(AuditRecorder.class);
    AuditedOperations audited = mock(AuditedOperations.class);
    when(audited.run(any(), any())).thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());
    BusinessCalendar calendar = mock(BusinessCalendar.class);
    when(calendar.today()).thenReturn(TODAY);
    when(calendar.zone()).thenReturn(ZoneId.of("Asia/Ho_Chi_Minh"));
    obligations = mock(HousingObligations.class);
    PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
    when(txManager.getTransaction(any(TransactionDefinition.class)))
        .thenAnswer(inv -> new SimpleTransactionStatus());
    Clock clock = Clock.fixed(Instant.parse("2026-11-25T00:00:00Z"), ZoneOffset.UTC);
    handler =
        new ManageRoomTypeHandler(
            actor, types, queries, audit, audited, obligations, calendar, txManager, clock);
  }

  @Test
  void createChecksNameTakenViaRoomTypeWriteRepository() {
    when(actor.require(Operation.ROOM_TYPE_CREATE)).thenReturn(actorId);
    when(types.nameTaken(eq("Standard"), any())).thenReturn(true);

    assertThatThrownBy(() -> handler.create("Standard", "Desc", 4, 1_000_000L))
        .isInstanceOf(DomainException.class)
        .hasMessage(HousingError.ROOM_TYPE_NAME_TAKEN.message());
    verify(types, never()).create(any(RoomType.class), any(), any());
  }

  @Test
  void reviseCapacityChecksIsReferencedViaRoomTypeWriteRepository() {
    UUID id = UUID.randomUUID();
    when(actor.require(Operation.ROOM_TYPE_REVISE_CAPACITY)).thenReturn(actorId);
    RoomType stored = RoomType.of(id, "Standard", "Desc", RecordStatus.ACTIVE);
    when(types.findForUpdate(id)).thenReturn(Optional.of(new Versioned<>(stored, 1L)));
    when(types.latestCapacityVersion(id))
        .thenReturn(Optional.of(new CapacityVersion(UUID.randomUUID(), id, 1, 4)));
    when(types.isReferenced(id, TODAY)).thenReturn(true);

    assertThatThrownBy(() -> handler.reviseCapacity(id, 6))
        .isInstanceOf(DomainException.class)
        .hasMessage(HousingError.ROOM_TYPE_IN_USE.message());
    verify(types).isReferenced(id, TODAY);
    verify(types, never()).persist(any(CapacityVersion.class), any(), any());
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  void aCapacityRevisionAsksFinanceFromTodaysBusinessMidnightBeforeItWrites() {
    UUID id = UUID.randomUUID();
    when(actor.require(Operation.ROOM_TYPE_REVISE_CAPACITY)).thenReturn(actorId);
    RoomType stored = RoomType.of(id, "Standard", "Desc", RecordStatus.ACTIVE);
    when(types.findForUpdate(id)).thenReturn(Optional.of(new Versioned<>(stored, 1L)));
    when(types.latestCapacityVersion(id))
        .thenReturn(Optional.of(new CapacityVersion(UUID.randomUUID(), id, 1, 4)));
    HousingChange expected =
        new HousingChange(
            Set.of(),
            Set.of(id),
            Instant.parse("2026-11-24T17:00:00Z"),
            Optional.empty(),
            ChangeKind.CAPACITY);
    doThrow(DomainException.conflict("GENERATED_OBLIGATIONS_EXIST", "refused"))
        .when(obligations)
        .requireNoneGenerated(expected);

    assertThatThrownBy(() -> handler.reviseCapacity(id, 6))
        .isInstanceOf(DomainException.class)
        .hasMessage("refused");
    verify(obligations).requireNoneGenerated(expected);
    verify(types, never()).persist(any(CapacityVersion.class), any(), any());
  }

  @Test
  void deactivateChecksPendingIncomingViaRoomTypeWriteRepository() {
    UUID id = UUID.randomUUID();
    when(actor.require(Operation.ROOM_TYPE_CHANGE_ACTIVATION)).thenReturn(actorId);
    RoomType stored = RoomType.of(id, "Standard", "Desc", RecordStatus.ACTIVE);
    when(types.findForUpdate(id)).thenReturn(Optional.of(new Versioned<>(stored, 1L)));
    when(types.hasPendingIncoming(id, TODAY)).thenReturn(false);
    when(types.update(any(RoomType.class), eq(actorId), any())).thenReturn(2L);
    when(queries.typeFigures(id, TODAY))
        .thenReturn(Optional.of(new RoomTypeFiguresRow(1, 4, 1_000_000L, TODAY)));

    Outcome<RoomTypeResult> outcome = handler.deactivate(id);

    assertThat(outcome.changed()).isTrue();
    assertThat(outcome.value().status()).isEqualTo(RecordStatus.INACTIVE);
    verify(types).hasPendingIncoming(id, TODAY);
  }
}
