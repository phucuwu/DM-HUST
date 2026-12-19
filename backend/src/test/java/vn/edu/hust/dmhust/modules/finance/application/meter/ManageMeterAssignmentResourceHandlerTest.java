package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ManageMeterAssignmentResourceHandlerTest {
  @Test
  @Tag("AC-S2-F15-002-01")
  void missingRoomIsNotFoundBeforeAnyAssignmentAndRollsBack() {
    var actors = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterAssignmentHandler.class);
    var meters =
        mock(vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterWriteRepository.class);
    var reads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository.class);
    var evidence =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository.class);
    var rooms = mock(vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.class);
    var actor = UUID.randomUUID();
    var meter = UUID.randomUUID();
    var room = UUID.randomUUID();
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(actors.requireMutation(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(reads.find(meter))
        .thenReturn(
            java.util.Optional.of(
                vn.edu.hust.dmhust.modules.finance.domain.Meter.create(
                    meter,
                    vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
                    "m3",
                    "test",
                    null)));
    var handler =
        new ManageMeterAssignmentResourceHandler(
            manager, actors, command, meters, reads, evidence, rooms);
    assertThatThrownBy(() ->
            handler.assignDraftStream(
                () -> new ByteArrayInputStream(new byte[] {123, 125}),
                body ->
                    new ManageMeterAssignmentResourceHandler.Draft(
                        UUID.randomUUID(),
                        meter,
                        room,
                        java.time.Instant.parse("2027-01-01T00:00:00Z"),
                        null,
                        UUID.randomUUID(),
                        "0")))
        .isInstanceOfSatisfying(
            vn.edu.hust.dmhust.platform.error.DomainException.class,
            e -> assertThat(e.code()).isEqualTo("NOT_FOUND"));
    verifyNoInteractions(command);
    verify(manager).rollback(any());
    verify(manager, never()).commit(any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void repositoryTranslatedOverlapIsAConflictAfterTransactionRollback() {
    var actors = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterAssignmentHandler.class);
    UUID actor = UUID.randomUUID();
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(actors.requireMutation(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(command.assign(any(), any(), any(), any()))
        .thenThrow(
            new org.springframework.dao.InvalidDataAccessApiUsageException(
                "Translated", new IllegalArgumentException("Overlapping room/meter assignment")));
    var handler = new ManageMeterAssignmentResourceHandler(manager, actors, command);
    var assignment =
        new vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment(
            UUID.randomUUID(),
            UUID.randomUUID(),
            vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
            java.time.Instant.parse("2027-01-01T00:00:00Z"),
            null);
    assertThatThrownBy(() ->
            handler.assignStream(
                () -> new ByteArrayInputStream(new byte[] {123, 125}),
                body ->
                    new ManageMeterAssignmentResourceHandler.Input(
                        UUID.randomUUID(), assignment, UUID.randomUUID())))
        .isInstanceOf(vn.edu.hust.dmhust.platform.error.DomainException.class);
    verify(manager).rollback(any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void verifiedEntrypointPassesRevisionAndRealSourcePortsInsideAuthorizedTransaction() {
    var actors = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterAssignmentHandler.class);
    var meters =
        mock(vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterWriteRepository.class);
    var reads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository.class);
    var evidence =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository.class);
    var actor = UUID.randomUUID();
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(actors.requireMutation(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    var assignment =
        new vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment(
            UUID.randomUUID(),
            UUID.randomUUID(),
            vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
            java.time.Instant.parse("2027-01-01T00:00:00Z"),
            null);
    var input =
        new ManageMeterAssignmentResourceHandler.Input(
            UUID.randomUUID(), assignment, UUID.randomUUID(), "0");
    var handler =
        new ManageMeterAssignmentResourceHandler(manager, actors, command, meters, reads, evidence);
    handler.assignStream(() -> new ByteArrayInputStream(new byte[] {123, 125}), body -> input);
    verify(command)
        .assignVerified(
            actor,
            input.requestId(),
            assignment,
            input.evidenceReference(),
            "0",
            meters,
            reads,
            evidence);
    verify(manager).commit(any());
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  void deniedAssignmentNeverReadsTheBody() {
    var actors = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterAssignmentHandler.class);
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    var handler = new ManageMeterAssignmentResourceHandler(manager, actors, command);
    assertThatThrownBy(() ->
            handler.assignStream(
                () -> {
                  throw new AssertionError("Body opened");
                },
                body -> {
                  throw new AssertionError("Parsed");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, command);
  }

  @Test
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-04")
  void revokedActorRollsBackBeforeParsingOrAssigning() {
    var actors = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterAssignmentHandler.class);
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(UUID.randomUUID());
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(actors.requireMutation(Operation.FINANCE_METER_MANAGE))
        .thenThrow(new AccessDeniedException("Revoked"));
    var handler = new ManageMeterAssignmentResourceHandler(manager, actors, command);
    assertThatThrownBy(() ->
            handler.assignStream(
                () -> new ByteArrayInputStream(new byte[] {123, 125}),
                body -> {
                  throw new AssertionError("Parsed after revocation");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(command);
  }
}
