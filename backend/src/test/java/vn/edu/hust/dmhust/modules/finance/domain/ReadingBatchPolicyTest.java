package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.*;

class ReadingBatchPolicyTest {
  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-02")
  void overlappingRoomMetersAndMismatchedUnitsHoldTheWholeSource() {
    var current = snapshot(List.of(), Map.of());
    var otherMeter = UUID.randomUUID();
    var assignments = new ArrayList<>(current.assignments());
    assignments.add(
        new MeterAssignmentPolicy.Assignment(otherMeter, room, Meter.Utility.WATER, open, null));
    var conflicted =
        new Snapshot(
            current.meters(), assignments, List.of(), Set.of(meterId), Set.of(evidence), Map.of());
    var overlap = policy.validate(List.of(row(open, "1")), conflicted);
    assertThat(overlap.ready()).isFalse();
    assertThat(overlap.report().getFirst().reason()).isEqualTo("ASSIGNMENT_CONFLICT");
    var wrongUnit =
        new SourceRow(
            new MeterReadingPolicy.Reading(meterId, open, BigDecimal.ONE, "kWh"), evidence);
    assertThat(policy.validate(List.of(wrongUnit), current).ready()).isFalse();
  }

  private final Instant open = Instant.parse("2026-12-01T00:00:00Z"),
      close = open.plusSeconds(3600);
  private final UUID meterId = UUID.randomUUID(),
      room = UUID.randomUUID(),
      evidence = UUID.randomUUID();
  private final Meter meter =
      Meter.create(meterId, Meter.Utility.WATER, "m3", "Synthetic", new BigDecimal("100"));
  private final ReadingBatchPolicy policy =
      new ReadingBatchPolicy(Clock.fixed(close, ZoneOffset.UTC));

  private SourceRow row(Instant at, String value) {
    return new SourceRow(
        new MeterReadingPolicy.Reading(meterId, at, new BigDecimal(value), "m3"), evidence);
  }

  private Snapshot snapshot(
      List<MeterReadingPolicy.Reading> accepted, Map<UUID, RolloverProof> proofs) {
    return new Snapshot(
        Map.of(meterId, meter),
        List.of(
            new MeterAssignmentPolicy.Assignment(
                meterId, room, Meter.Utility.WATER, open.minusSeconds(1), null)),
        accepted,
        Set.of(meterId),
        Set.of(evidence),
        proofs);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  void baselineAndDuplicateRowsPreserveOneNewEffectAndActualObservation() {
    var first = row(open, "1");
    var result = policy.validate(List.of(first, row(open, "1.0")), snapshot(List.of(), Map.of()));
    assertThat(result.ready()).isTrue();
    assertThat(result.newReadings()).containsExactly(first);
    assertThat(result.report())
        .extracting(ReadingImport.RowReport::status)
        .containsExactly(ReadingImport.Status.VALID, ReadingImport.Status.DUPLICATE);
    var repeated = policy.validate(List.of(first), snapshot(List.of(first.reading()), Map.of()));
    assertThat(repeated.ready()).isTrue();
    assertThat(repeated.newReadings()).isEmpty();
    assertThat(repeated.report().getFirst().status()).isEqualTo(ReadingImport.Status.DUPLICATE);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-04")
  void conflictingLastObservationWithholdsEveryNewReading() {
    var existing = row(close, "9").reading();
    var result =
        policy.validate(
            List.of(row(open, "1"), row(close, "10")), snapshot(List.of(existing), Map.of()));
    assertThat(result.ready()).isFalse();
    assertThat(result.newReadings()).isEmpty();
    assertThat(result.report().getLast().status()).isEqualTo(ReadingImport.Status.EXCEPTION);
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-002-06")
  void acceptsDocumentedRolloverOnlyWhenActualMeterLimitAndBothObservationsMatch() {
    var opening = row(open, "99");
    var closing = row(close, "2");
    var proof =
        new RolloverProof(
            evidence,
            meterId,
            open,
            close,
            new BigDecimal("99"),
            new BigDecimal("2"),
            new BigDecimal("100"),
            "Observed rollover");
    assertThat(
            policy
                .validate(
                    List.of(closing), snapshot(List.of(opening.reading()), Map.of(evidence, proof)))
                .ready())
        .isTrue();
    var higherProof =
        new RolloverProof(
            evidence,
            meterId,
            open,
            close,
            new BigDecimal("10"),
            new BigDecimal("20"),
            new BigDecimal("100"),
            "Observed full cycle");
    var higher =
        policy.validate(
            List.of(row(close, "20")),
            snapshot(List.of(row(open, "10").reading()), Map.of(evidence, higherProof)));
    assertThat(higher.ready()).isTrue();
    assertThat(higher.consumption().getFirst().quantity()).isEqualByComparingTo("110");
    var absent = policy.validate(List.of(closing), snapshot(List.of(opening.reading()), Map.of()));
    assertThat(absent.ready()).isFalse();
    var wrong =
        new RolloverProof(
            evidence,
            meterId,
            open,
            close,
            new BigDecimal("98"),
            new BigDecimal("2"),
            new BigDecimal("100"),
            "Wrong opening");
    assertThat(
            policy
                .validate(
                    List.of(closing), snapshot(List.of(opening.reading()), Map.of(evidence, wrong)))
                .ready())
        .isFalse();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-05")
  void missingHistoryEvidenceAssignmentAndFutureDataCannotBecomeReady() {
    var complete = snapshot(List.of(), Map.of());
    var first = row(open, "1");
    for (var missing :
        List.of(
            new Snapshot(
                complete.meters(),
                complete.assignments(),
                List.of(),
                Set.of(),
                Set.of(evidence),
                Map.of()),
            new Snapshot(
                complete.meters(),
                complete.assignments(),
                List.of(),
                Set.of(meterId),
                Set.of(),
                Map.of()),
            new Snapshot(
                complete.meters(),
                List.of(),
                List.of(),
                Set.of(meterId),
                Set.of(evidence),
                Map.of()))) {
      assertThat(policy.validate(List.of(first), missing).ready()).isFalse();
    }
    assertThat(policy.validate(List.of(row(close.plusSeconds(1), "1")), complete).ready())
        .isFalse();
    assertThat(policy.validate(List.of(row(close, "100")), complete).ready()).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  void oldFinalReadingAtReplacementBoundaryIsSupportedButNewBackdatedInputNeedsReview() {
    var ending =
        new Snapshot(
            Map.of(meterId, meter),
            List.of(
                new MeterAssignmentPolicy.Assignment(
                    meterId, room, Meter.Utility.WATER, open, close)),
            List.of(),
            Set.of(meterId),
            Set.of(evidence),
            Map.of());
    assertThat(policy.validate(List.of(row(close, "3")), ending).ready()).isTrue();
    var backdated =
        policy.validate(
            List.of(row(open, "1")), snapshot(List.of(row(close, "3").reading()), Map.of()));
    assertThat(backdated.ready()).isFalse();
    assertThat(backdated.newReadings()).isEmpty();
  }
}
