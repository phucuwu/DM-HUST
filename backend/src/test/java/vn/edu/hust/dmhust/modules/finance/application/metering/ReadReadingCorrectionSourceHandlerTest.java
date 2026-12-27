package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;

class ReadReadingCorrectionSourceHandlerTest {
  private static final Instant AT = Instant.parse("2027-01-15T00:00:00Z");
  private final ReadingReadRepository readings = mock(ReadingReadRepository.class);
  private final EvidenceReadRepository evidence = mock(EvidenceReadRepository.class);
  private final ReadingSnapshotReadRepository snapshots = mock(ReadingSnapshotReadRepository.class);
  private final UUID id = UUID.randomUUID(), meter = UUID.randomUUID(), proof = UUID.randomUUID();
  private final ReadingBatchPolicy.SourceRow replacement =
      new ReadingBatchPolicy.SourceRow(
          new MeterReadingPolicy.Reading(meter, AT.minusSeconds(10), new BigDecimal("15"), "m3"),
          proof);
  private final ReadReadingCorrectionSourceHandler handler =
      new ReadReadingCorrectionSourceHandler(
          readings, evidence, snapshots, Clock.fixed(AT, ZoneOffset.UTC));

  @AfterEach
  void clearTransaction() {
    TransactionSynchronizationManager.clear();
  }

  private void writable() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
  }

  private ReadingReadRepository.Current current(long revision) {
    return new ReadingReadRepository.Current(
        id,
        meter,
        "m3",
        AT.minusSeconds(30),
        null,
        new ReadingReadRepository.Revision(
            UUID.randomUUID(),
            revision,
            new BigDecimal("14"),
            AT.minusSeconds(10),
            UUID.randomUUID(),
            AT.minusSeconds(5),
            UUID.randomUUID(),
            null));
  }

  private void evidence(FinanceEvidence.Kind kind, Instant created) {
    when(evidence.find(proof))
        .thenReturn(
            Optional.of(
                new EvidenceRow(
                    proof,
                    kind,
                    "a".repeat(64),
                    2,
                    "application/json",
                    UUID.randomUUID(),
                    created,
                    true)));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void noTransactionAndReadOnlyTransactionsNeverReadSources() {
    assertThatThrownBy(() -> handler.read(id, 1, replacement))
        .isInstanceOf(IllegalStateException.class);
    writable();
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatThrownBy(() -> handler.read(id, 1, replacement))
        .isInstanceOf(IllegalStateException.class);
    verifyNoInteractions(readings, evidence, snapshots);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void staleSourceFailsBeforeEvidenceOrSnapshotAccess() {
    writable();
    when(readings.find(id)).thenReturn(Optional.of(current(2)));
    assertThatThrownBy(() -> handler.read(id, 1, replacement))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Stale reading revision");
    verifyNoInteractions(evidence, snapshots);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void missingIdentityChangesAndRegressedClockRefuseBeforeEvidence() {
    writable();
    when(readings.find(id)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> handler.read(id, 1, replacement))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Unknown reading");
    when(readings.find(id)).thenReturn(Optional.of(current(1)));
    var other =
        new ReadingBatchPolicy.SourceRow(
            new MeterReadingPolicy.Reading(
                UUID.randomUUID(), AT.minusSeconds(10), BigDecimal.ONE, "m3"),
            proof);
    assertThatThrownBy(() -> handler.read(id, 1, other))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Reading identity cannot change");
    var regressed =
        new ReadReadingCorrectionSourceHandler(
            readings, evidence, snapshots, Clock.fixed(AT.minusSeconds(6), ZoneOffset.UTC));
    assertThatThrownBy(() -> regressed.read(id, 1, replacement))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Clock regressed before current reading revision");
    verifyNoInteractions(evidence, snapshots);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void wrongPurposeAndLaterEvidenceCannotAdmitIntervals() {
    writable();
    when(readings.find(id)).thenReturn(Optional.of(current(1)));
    evidence(FinanceEvidence.Kind.READING_SOURCE, AT.minusSeconds(1));
    assertThatThrownBy(() -> handler.read(id, 1, replacement))
        .isInstanceOf(IllegalArgumentException.class);
    evidence(FinanceEvidence.Kind.CORRECTION, AT.plusSeconds(1));
    assertThatThrownBy(() -> handler.read(id, 1, replacement))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(snapshots);
  }

  private ReadingBatchPolicy.Snapshot snapshot(Set<UUID> verified, BigDecimal next) {
    return new ReadingBatchPolicy.Snapshot(
        Map.of(meter, Meter.create(meter, Meter.Utility.WATER, "m3", "Water1", null)),
        List.of(
            new MeterAssignmentPolicy.Assignment(
                meter, UUID.randomUUID(), Meter.Utility.WATER, AT.minusSeconds(100), null)),
        List.of(
            new MeterReadingPolicy.Reading(meter, AT.minusSeconds(20), BigDecimal.TEN, "m3"),
            new MeterReadingPolicy.Reading(meter, AT.minusSeconds(1), next, "m3")),
        Set.of(meter),
        verified,
        Map.of());
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void actualPolicyCalculatesBothTouchedIntervalsWithoutWritingOrFinancialAdmission() {
    writable();
    var original = current(1);
    when(readings.find(id)).thenReturn(Optional.of(original));
    evidence(FinanceEvidence.Kind.CORRECTION, AT.minusSeconds(1));
    when(snapshots.readForCorrection(List.of(replacement), id))
        .thenReturn(snapshot(Set.of(proof), new BigDecimal("22")));
    var source = handler.read(id, 1, replacement);
    assertThat(source.original()).isEqualTo(original);
    assertThat(source.evaluatedAt()).isEqualTo(AT);
    assertThat(source.intervals().ready()).isTrue();
    assertThat(source.intervals().consumption())
        .extracting(ReadingBatchPolicy.Consumption::quantity)
        .containsExactly(new BigDecimal("5"), new BigDecimal("7"));
    verify(snapshots).readForCorrection(List.of(replacement), id);
    verifyNoMoreInteractions(snapshots);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void metadataWithoutVerifiedContentAndInvalidNeighborYieldNoPartialConsumption() {
    writable();
    when(readings.find(id)).thenReturn(Optional.of(current(1)));
    evidence(FinanceEvidence.Kind.CORRECTION, AT.minusSeconds(1));
    when(snapshots.readForCorrection(List.of(replacement), id))
        .thenReturn(snapshot(Set.of(), new BigDecimal("22")));
    var missing = handler.read(id, 1, replacement);
    assertThat(missing.intervals().ready()).isFalse();
    assertThat(missing.intervals().reason()).isEqualTo("EVIDENCE_UNVERIFIED");
    assertThat(missing.intervals().consumption()).isEmpty();
    when(snapshots.readForCorrection(List.of(replacement), id))
        .thenReturn(snapshot(Set.of(proof), new BigDecimal("12")));
    var invalid = handler.read(id, 1, replacement);
    assertThat(invalid.intervals().ready()).isFalse();
    assertThat(invalid.intervals().consumption()).isEmpty();
  }
}
