package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageMeterAssignmentHandlerTest {
  @Test
  @Tag("AC-S2-F15-002-01")
  void corruptRetainedAssignmentEvidenceCannotWriteAssignmentOrCompleteRequest() {
    var handler = handler();
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var meters = mock(MeterWriteRepository.class);
    var reads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository.class);
    var evidenceReads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository.class);
    when(requests.claim(any())).thenReturn(Optional.empty());
    when(meters.lock(Set.of(assignment.meterId()))).thenReturn(Set.of(assignment.meterId()));
    when(reads.findSnapshot(assignment.meterId()))
        .thenReturn(
            Optional.of(
                new vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository
                    .Snapshot(
                    Meter.create(
                        assignment.meterId(), Meter.Utility.ELECTRICITY, "kWh", "synthetic", null),
                    1)));
    when(evidenceReads.find(evidence))
        .thenReturn(
            Optional.of(
                new vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow(
                    evidence,
                    vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence.Kind.REPLACEMENT,
                    "0".repeat(64),
                    2,
                    "text/plain",
                    actor,
                    at,
                    false)));
    when(evidenceReads.content(evidence)).thenReturn(Optional.of(new byte[] {65, 66}));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.assignVerified(
                actor, request, assignment, evidence, "1", meters, reads, evidenceReads))
        .withMessage("Corrupt retained assignment evidence");
    verifyNoInteractions(writes);
    verify(requests, never()).complete(any(), any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-006-05")
  void verifiedReplayDoesNotRequireCurrentMeterOrEvidenceAfterOriginalCommit() {
    var handler = handler();
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var meters = mock(MeterWriteRepository.class);
    var reads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository.class);
    var evidenceReads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository.class);
    var original =
        new ManageMeterAssignmentHandler.Outcome(UUID.randomUUID(), assignment, evidence);
    when(requests.claim(any()))
        .thenReturn(Optional.of(JsonMapper.builder().build().writeValueAsString(original)));
    assertThat(
            handler.assignVerified(
                actor, request, assignment, evidence, "1", meters, reads, evidenceReads))
        .isEqualTo(original);
    verifyNoInteractions(meters, reads, evidenceReads, writes);
    verify(requests, never()).complete(any(), any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void verifiedAssignmentRejectsStaleMeterBeforeWriting() {
    var handler = handler();
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var meters = mock(MeterWriteRepository.class);
    var reads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository.class);
    var evidenceReads =
        mock(vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository.class);
    when(requests.claim(any())).thenReturn(Optional.empty());
    when(meters.lock(Set.of(assignment.meterId()))).thenReturn(Set.of(assignment.meterId()));
    when(reads.findSnapshot(assignment.meterId()))
        .thenReturn(
            Optional.of(
                new vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository
                    .Snapshot(
                    Meter.create(
                        assignment.meterId(), Meter.Utility.ELECTRICITY, "kWh", "synthetic", null),
                    2)));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.assignVerified(
                actor, request, assignment, evidence, "1", meters, reads, evidenceReads));
    verifyNoInteractions(writes, evidenceReads);
    verify(requests, never()).complete(any(), any());
  }

  private final UUID actor = UUID.randomUUID(), request = UUID.randomUUID();
  private final UUID evidence = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final MeterAssignmentWriteRepository writes = mock(MeterAssignmentWriteRepository.class);
  private final Assignment assignment =
      new Assignment(
          UUID.randomUUID(),
          UUID.randomUUID(),
          Meter.Utility.ELECTRICITY,
          Instant.parse("2026-12-01T00:00:00Z"),
          null);

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  private ManageMeterAssignmentHandler handler() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return new ManageMeterAssignmentHandler(
        manager,
        Clock.fixed(at, ZoneOffset.UTC),
        requests,
        writes,
        JsonMapper.builder().build(),
        entry -> {});
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-006-05")
  void replayReturnsTheOriginalAssignmentAndInsertsOnlyOnce() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var response = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(response.get()));
    doAnswer(
            i -> {
              response.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    var handler = handler();
    var first = handler.assign(actor, request, assignment, evidence);
    var replay = handler.assign(actor, request, assignment, evidence);
    assertThat(replay).isEqualTo(first);
    verify(writes, times(1))
        .insert(eq(first.assignmentId()), eq(assignment), eq(evidence), eq(actor), any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void changedPayloadOnReplayIsRejectedAndNeedsAWriteTransaction() {
    var handler = handler();
    assertThatIllegalStateException()
        .isThrownBy(() -> handler.assign(actor, request, assignment, evidence));
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var other =
        new Assignment(
            assignment.meterId(),
            assignment.roomId(),
            assignment.utility(),
            assignment.from().plusSeconds(60),
            null);
    var first = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(first.get()));
    doAnswer(
            i -> {
              first.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    handler.assign(actor, request, assignment, evidence);
    assertThatIllegalStateException()
        .isThrownBy(() -> handler.assign(actor, request, other, evidence));
  }
}
