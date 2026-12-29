package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageMeterAssignmentHandlerTest {
  private final UUID actor = UUID.randomUUID(), request = UUID.randomUUID();
  private final UUID evidence = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-10T00:00:00Z");
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final MeterAssignmentWriteRepository writes = mock(MeterAssignmentWriteRepository.class);
  private final MeterWriteRepository meterWrites = mock(MeterWriteRepository.class);
  private final MeterReadRepository meterReads = mock(MeterReadRepository.class);
  private final MeterAssignmentReadRepository assignmentReads =
      mock(MeterAssignmentReadRepository.class);
  private final EvidenceReadRepository evidenceReads = mock(EvidenceReadRepository.class);
  private final ReadingWriteRepository readingWrites = mock(ReadingWriteRepository.class);
  private final SourceChangeGuardWriteRepository sourceGuard =
      mock(SourceChangeGuardWriteRepository.class);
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
        meterWrites,
        meterReads,
        assignmentReads,
        evidenceReads,
        readingWrites,
        sourceGuard,
        JsonMapper.builder().build());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void missingProtectedBasisCapabilityRejectsAssignmentBeforeClaimOrMutation() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    var unsafe =
        new ManageMeterAssignmentHandler(
            manager,
            Clock.fixed(at, ZoneOffset.UTC),
            requests,
            writes,
            JsonMapper.builder().build());
    assertThatIllegalStateException()
        .isThrownBy(() -> unsafe.assign(actor, request, assignment, evidence))
        .withMessageContaining("protected-basis");
    verifyNoInteractions(requests, writes);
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

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  @Tag("AC-S2-F15-006-05")
  void replaceClosesOldAssignmentOpensNewRecordsBoundaryReadingsAndReplaysAtomically() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var assignmentId = UUID.randomUUID();
    var oldMeterId = assignment.meterId();
    var newMeterId = UUID.randomUUID();
    var boundary = Instant.parse("2026-12-05T00:00:00Z");
    var oldMeter =
        Meter.create(
            oldMeterId, Meter.Utility.ELECTRICITY, "kWh", "EL-OLD-01", new BigDecimal("10000"));
    var newMeter =
        Meter.create(
            newMeterId, Meter.Utility.ELECTRICITY, "kWh", "EL-NEW-02", new BigDecimal("10000"));
    var currentRev =
        new MeterAssignmentReadRepository.Revision(
            UUID.randomUUID(),
            1L,
            assignment,
            UUID.randomUUID(),
            assignment.from(),
            actor,
            null,
            null);
    when(assignmentReads.find(assignmentId))
        .thenReturn(
            Optional.of(new MeterAssignmentReadRepository.Current(assignmentId, currentRev)));
    when(meterWrites.lock(Set.of(oldMeterId, newMeterId)))
        .thenReturn(Set.of(oldMeterId, newMeterId));
    when(meterReads.find(oldMeterId)).thenReturn(Optional.of(oldMeter));
    when(meterReads.find(newMeterId)).thenReturn(Optional.of(newMeter));
    var proofBytes =
        """
        {"version":"v1","oldMeterId":"%s","newMeterId":"%s",
         "effectiveBoundary":"2026-12-05T00:00:00Z",
         "observations":[
           {"meterId":"%s","observedAt":"2026-12-05T00:00:00Z","registerValue":"450.25","unit":"kWh"},
           {"meterId":"%s","observedAt":"2026-12-05T00:00:00Z","registerValue":"10.00","unit":"kWh"}],
         "reason":"Faulty display replaced"}
        """
            .formatted(oldMeterId, newMeterId, oldMeterId, newMeterId)
            .getBytes(StandardCharsets.UTF_8);
    var retained =
        FinanceEvidence.create(
            evidence,
            FinanceEvidence.Kind.REPLACEMENT,
            "application/json",
            proofBytes,
            actor,
            boundary);
    when(evidenceReads.find(evidence))
        .thenReturn(
            Optional.of(
                new EvidenceRow(
                    evidence,
                    FinanceEvidence.Kind.REPLACEMENT,
                    retained.sha256(),
                    retained.sizeBytes(),
                    retained.mediaType(),
                    actor,
                    boundary,
                    false)));
    when(evidenceReads.content(evidence)).thenReturn(Optional.of(proofBytes));
    when(assignmentReads.remainingForReplacement(
            assignment.roomId(), Set.of(oldMeterId, newMeterId), assignmentId))
        .thenReturn(List.of());
    var r1 = UUID.randomUUID();
    var r2 = UUID.randomUUID();
    when(readingWrites.insertAll(any())).thenReturn(List.of(r1, r2));

    var cached = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(cached.get()));
    doAnswer(
            i -> {
              cached.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());

    var handler = handler();
    var first =
        handler.replace(
            actor,
            request,
            assignmentId,
            1L,
            newMeterId,
            boundary,
            new BigDecimal("450.25"),
            new BigDecimal("10.00"),
            evidence,
            "Faulty display replaced");
    var second =
        handler.replace(
            actor,
            request,
            assignmentId,
            1L,
            newMeterId,
            boundary,
            new BigDecimal("450.25"),
            new BigDecimal("10.00"),
            evidence,
            "Faulty display replaced");

    assertThat(second).isEqualTo(first);
    assertThat(first.closedAssignment().to()).isEqualTo(boundary);
    assertThat(first.openedAssignment().from()).isEqualTo(boundary);
    assertThat(first.openedAssignment().meterId()).isEqualTo(newMeterId);
    assertThat(first.oldFinalReadingId()).isEqualTo(r1);
    assertThat(first.newOpeningReadingId()).isEqualTo(r2);
    verify(writes, times(1))
        .close(
            eq(assignmentId),
            eq(1L),
            eq(assignment),
            eq(boundary),
            eq(evidence),
            eq("Faulty display replaced"),
            eq(actor),
            eq(at));
    verify(writes, times(1))
        .insert(
            eq(first.openedAssignmentId()),
            eq(first.openedAssignment()),
            eq(evidence),
            eq(actor),
            eq(at));
    verify(readingWrites, times(1)).insertAll(any());

    cached.set(null);
    when(evidenceReads.content(evidence)).thenReturn(Optional.of(proofBytes));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.replace(
                actor,
                UUID.randomUUID(),
                assignmentId,
                1L,
                newMeterId,
                boundary,
                new BigDecimal("451.25"),
                new BigDecimal("10.00"),
                evidence,
                "Faulty display replaced"));
    verify(writes, times(1)).close(any(), anyLong(), any(), any(), any(), any(), any(), any());
    verify(readingWrites, times(1)).insertAll(any());
    when(evidenceReads.content(evidence)).thenReturn(Optional.empty());
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.replace(
                actor,
                UUID.randomUUID(),
                assignmentId,
                1L,
                newMeterId,
                boundary,
                new BigDecimal("450.25"),
                new BigDecimal("10.00"),
                evidence,
                "Faulty display replaced"));
    verify(writes, times(1)).close(any(), anyLong(), any(), any(), any(), any(), any(), any());
    doThrow(new SourceCorrectionConflict("Protected result"))
        .when(sourceGuard)
        .requireUnprotected(anySet(), anySet());
    assertThatThrownBy(() ->
            handler.replace(
                actor,
                UUID.randomUUID(),
                assignmentId,
                1L,
                newMeterId,
                boundary,
                new BigDecimal("450.25"),
                new BigDecimal("10.00"),
                evidence,
                "Faulty display replaced"))
        .isInstanceOf(SourceCorrectionConflict.class);
    verify(writes, times(1)).close(any(), anyLong(), any(), any(), any(), any(), any(), any());
    verify(readingWrites, times(1)).insertAll(any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void protectedBasisRefusalDoesNotInsertOrCompleteAssignment() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    when(requests.claim(any())).thenReturn(Optional.empty());
    doThrow(new SourceCorrectionConflict("Protected result"))
        .when(sourceGuard)
        .requireUnprotected(anySet(), anySet());
    assertThatThrownBy(() -> handler().assign(actor, request, assignment, evidence))
        .isInstanceOfSatisfying(
            SourceCorrectionConflict.class,
            error -> assertThat(error.code()).isEqualTo("CORRECTION_CONFLICT"));
    verify(sourceGuard)
        .requireUnprotected(
            Set.of(assignment.meterId()),
            Set.of(
                new SourceChangeGuardWriteRepository.RoomUtility(
                    assignment.roomId(), assignment.utility())));
    verifyNoInteractions(writes);
    verify(requests, never()).complete(any(), anyString());
  }
}
