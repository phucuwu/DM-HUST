package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageMeterReplacementHandlerTest {
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final MeterAssignmentWriteRepository assignments =
      mock(MeterAssignmentWriteRepository.class);
  private final MeterWriteRepository meterWrites = mock(MeterWriteRepository.class);
  private final MeterReadRepository meters = mock(MeterReadRepository.class);
  private final MeterAssignmentReadRepository current = mock(MeterAssignmentReadRepository.class);
  private final MeterReplacementReadRepository protection =
      mock(MeterReplacementReadRepository.class);
  private final EvidenceReadRepository evidence = mock(EvidenceReadRepository.class);
  private final ReadingSnapshotReadRepository snapshots = mock(ReadingSnapshotReadRepository.class);
  private final ReadingWriteRepository readings = mock(ReadingWriteRepository.class);
  private final Instant at = Instant.parse("2027-01-15T00:00:00Z");
  private final UUID actor = UUID.randomUUID(),
      request = UUID.randomUUID(),
      oldAssignment = UUID.randomUUID(),
      oldMeter = UUID.randomUUID(),
      newMeter = UUID.randomUUID(),
      room = UUID.randomUUID();
  private final ManageMeterReplacementHandler handler =
      new ManageMeterReplacementHandler(
          manager,
          Clock.fixed(at, ZoneOffset.UTC),
          ZoneId.of("Asia/Ho_Chi_Minh"),
          requests,
          assignments,
          meterWrites,
          meters,
          current,
          protection,
          evidence,
          snapshots,
          readings,
          JsonMapper.builder().build(),
          entry -> {});

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void noCallerTransactionCannotClaimOrChangeAnyPhysicalSource() {
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.replace(
                actor,
                request,
                oldAssignment,
                "revision",
                newMeter,
                at,
                UUID.randomUUID(),
                "Replacement"));
    verifyNoInteractions(
        requests,
        assignments,
        meterWrites,
        meters,
        current,
        protection,
        evidence,
        snapshots,
        readings);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void aMissingActualRetainedProofCannotBecomeVerifiedReplacement() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(requests.claim(any())).thenReturn(Optional.empty());
    var revision = UUID.randomUUID();
    var assignment =
        new MeterAssignmentPolicy.Assignment(
            oldMeter, room, Meter.Utility.WATER, at.minusSeconds(100), null);
    when(current.find(oldAssignment))
        .thenReturn(
            Optional.of(
                new MeterAssignmentReadRepository.Current(
                    oldAssignment,
                    new MeterAssignmentReadRepository.Revision(
                        revision,
                        1,
                        assignment,
                        UUID.randomUUID(),
                        at.minusSeconds(100),
                        actor,
                        null,
                        null))));
    when(meterWrites.lock(anySet())).thenReturn(Set.of(oldMeter, newMeter));
    when(meters.find(oldMeter))
        .thenReturn(Optional.of(Meter.create(oldMeter, Meter.Utility.WATER, "m3", "old", null)));
    when(meters.find(newMeter))
        .thenReturn(Optional.of(Meter.create(newMeter, Meter.Utility.WATER, "m3", "new", null)));
    when(evidence.find(any())).thenReturn(Optional.empty());
    assertThatThrownBy(() ->
            handler.replace(
                actor,
                request,
                oldAssignment,
                revision.toString(),
                newMeter,
                at,
                UUID.randomUUID(),
                "Replacement"))
        .isInstanceOf(NoSuchElementException.class);
    verifyNoInteractions(assignments, readings);
    verify(requests, never()).complete(any(), anyString());
  }

  private record Ready(UUID revision, UUID proof, MeterAssignmentPolicy.Assignment assignment) {}

  private Ready ready(boolean protectedCharge, boolean invalidHistory) {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(requests.claim(any())).thenReturn(Optional.empty());
    var revision = UUID.randomUUID();
    var proof = UUID.randomUUID();
    var a =
        new MeterAssignmentPolicy.Assignment(
            oldMeter, room, Meter.Utility.WATER, at.minusSeconds(100), at.plusSeconds(100));
    when(current.find(oldAssignment))
        .thenReturn(
            Optional.of(
                new MeterAssignmentReadRepository.Current(
                    oldAssignment,
                    new MeterAssignmentReadRepository.Revision(
                        revision,
                        1,
                        a,
                        UUID.randomUUID(),
                        at.minusSeconds(100),
                        actor,
                        null,
                        null))));
    when(meterWrites.lock(anySet())).thenReturn(Set.of(oldMeter, newMeter));
    var old = Meter.create(oldMeter, Meter.Utility.WATER, "m3", "old", null);
    var next = Meter.create(newMeter, Meter.Utility.WATER, "m3", "new", null);
    when(meters.find(oldMeter)).thenReturn(Optional.of(old));
    when(meters.find(newMeter)).thenReturn(Optional.of(next));
    var body =
        """
        {"version":"v1","oldMeterId":"%s","newMeterId":"%s","effectiveBoundary":"%s",
        "observations":[{"meterId":"%s","observedAt":"%s","registerValue":"20","unit":"m3"},
        {"meterId":"%s","observedAt":"%s","registerValue":"3","unit":"m3"}],"reason":"Replacement"}
        """
            .formatted(oldMeter, newMeter, at, oldMeter, at, newMeter, at);
    var retained =
        FinanceEvidence.create(
            proof,
            FinanceEvidence.Kind.REPLACEMENT,
            "application/json",
            body.getBytes(java.nio.charset.StandardCharsets.UTF_8),
            actor,
            at);
    when(evidence.find(proof))
        .thenReturn(
            Optional.of(
                new EvidenceRow(
                    proof,
                    retained.kind(),
                    retained.sha256(),
                    retained.sizeBytes(),
                    retained.mediaType(),
                    actor,
                    at,
                    false)));
    when(evidence.content(proof)).thenReturn(Optional.of(retained.content()));
    lenient().when(protection.remaining(any(), anySet(), any())).thenReturn(List.of());
    lenient()
        .when(protection.hasProtectedBasis(any(), any(), any(), any()))
        .thenReturn(protectedCharge);
    lenient()
        .when(snapshots.readFor(anyList()))
        .thenReturn(
            new ReadingBatchPolicy.Snapshot(
                Map.of(oldMeter, old, newMeter, next),
                List.of(
                    new MeterAssignmentPolicy.Assignment(
                        oldMeter, room, Meter.Utility.WATER, a.from(), at),
                    new MeterAssignmentPolicy.Assignment(
                        newMeter, room, Meter.Utility.WATER, at, a.to())),
                invalidHistory
                    ? List.of(
                        new MeterReadingPolicy.Reading(
                            oldMeter, at.minusSeconds(1), new java.math.BigDecimal("30"), "m3"))
                    : List.of(),
                Set.of(oldMeter, newMeter),
                Set.of(proof),
                Map.of()));
    lenient()
        .when(readings.insertAll(anyList()))
        .thenReturn(List.of(UUID.randomUUID(), UUID.randomUUID()));
    return new Ready(revision, proof, a);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void verifiedObservationsCloseAndOpenFiniteIntervalsThenReplayOriginalIds() {
    var r = ready(false, false);
    var result =
        handler.replace(
            actor,
            request,
            oldAssignment,
            r.revision.toString(),
            newMeter,
            at,
            r.proof,
            "Replacement");
    assertThat(result.closedAssignment().to()).isEqualTo(at);
    assertThat(result.openedAssignment().from()).isEqualTo(at);
    assertThat(result.openedAssignment().to()).isEqualTo(r.assignment.to());
    var saved = org.mockito.ArgumentCaptor.forClass(String.class);
    verify(requests).complete(any(), saved.capture());
    when(requests.claim(any())).thenReturn(Optional.of(saved.getValue()));
    clearInvocations(assignments, readings, current, evidence, snapshots, protection);
    assertThat(
            handler.replace(
                actor,
                request,
                oldAssignment,
                r.revision.toString(),
                newMeter,
                at,
                r.proof,
                "Replacement"))
        .isEqualTo(result);
    verifyNoInteractions(assignments, readings, current, evidence, snapshots, protection);
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void protectedPostedSourceCannotBeReplacedWithoutLinkedCorrection() {
    var r = ready(true, false);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.replace(
                actor,
                request,
                oldAssignment,
                r.revision.toString(),
                newMeter,
                at,
                r.proof,
                "Replacement"));
    verifyNoInteractions(assignments, readings, snapshots);
    verify(requests, never()).complete(any(), any());
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void decreasingOldRegisterWithoutActualRolloverProofRejectsEntireCommand() {
    var r = ready(false, true);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.replace(
                actor,
                request,
                oldAssignment,
                r.revision.toString(),
                newMeter,
                at,
                r.proof,
                "Replacement"));
    verifyNoInteractions(readings);
    verify(requests, never()).complete(any(), any());
    verify(manager).rollback(any());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void staleOpaqueRevisionIsRejectedAfterBothMeterLocks() {
    var r = ready(false, false);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.replace(
                actor,
                request,
                oldAssignment,
                UUID.randomUUID().toString(),
                newMeter,
                at,
                r.proof,
                "Replacement"));
    verify(meterWrites).lock(Set.of(oldMeter, newMeter));
    verifyNoInteractions(assignments, readings, evidence, snapshots);
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void retainedEvidenceWhoseDigestNoLongerMatchesIsNotTrusted() {
    var r = ready(false, false);
    when(evidence.content(r.proof))
        .thenReturn(Optional.of("tampered".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.replace(
                actor,
                request,
                oldAssignment,
                r.revision.toString(),
                newMeter,
                at,
                r.proof,
                "Replacement"));
    verifyNoInteractions(assignments, readings, snapshots);
  }
}
