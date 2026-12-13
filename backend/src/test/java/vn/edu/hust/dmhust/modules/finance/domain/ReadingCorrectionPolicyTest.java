package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.*;

class ReadingCorrectionPolicyTest {
  private final UUID meter = UUID.randomUUID(),
      room = UUID.randomUUID(),
      evidence = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");
  private final Meter device =
      Meter.create(meter, Meter.Utility.WATER, "m3", "Synthetic", new BigDecimal("100"));
  private final ReadingCorrectionPolicy policy =
      new ReadingCorrectionPolicy(Clock.fixed(at.plusSeconds(300), ZoneOffset.UTC));

  private MeterReadingPolicy.Reading reading(int second, String value) {
    return new MeterReadingPolicy.Reading(
        meter, at.plusSeconds(second), new BigDecimal(value), "m3");
  }

  private SourceRow row(int second, String value) {
    return new SourceRow(reading(second, value), evidence);
  }

  private Snapshot snapshot(List<MeterReadingPolicy.Reading> history) {
    return new Snapshot(
        Map.of(meter, device),
        List.of(new MeterAssignmentPolicy.Assignment(meter, room, Meter.Utility.WATER, at, null)),
        history,
        Set.of(meter),
        Set.of(evidence),
        Map.of());
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void sparseSnapshotMatchesFullAuthoritativeTimelineForEveryMoveAndBoundary() {
    var full = new TreeMap<Instant, MeterReadingPolicy.Reading>();
    for (int second = 0; second <= 600; second += 60)
      full.put(at.plusSeconds(second), reading(second, Integer.toString(second / 10)));
    var laterPolicy =
        new ReadingCorrectionPolicy(Clock.fixed(at.plusSeconds(1000), ZoneOffset.UTC));
    int comparisons = 0;
    for (var original : full.values()) {
      for (int second = 0; second <= 660; second += 30) {
        var replacement = row(second, Integer.toString(second / 10));
        if (full.containsKey(replacement.reading().observedAt())
            && !replacement.reading().observedAt().equals(original.observedAt())) continue;
        var remaining = new TreeMap<>(full);
        remaining.remove(original.observedAt());
        var anchors = new TreeMap<Instant, MeterReadingPolicy.Reading>();
        for (var point : List.of(original.observedAt(), replacement.reading().observedAt())) {
          var lower = remaining.floorEntry(point);
          var upper = remaining.higherEntry(point);
          if (lower != null) anchors.put(lower.getKey(), lower.getValue());
          if (upper != null) anchors.put(upper.getKey(), upper.getValue());
        }
        if (!remaining.isEmpty())
          anchors.put(remaining.lastKey(), remaining.lastEntry().getValue());
        var actual =
            laterPolicy.validate(
                original, replacement, snapshot(new ArrayList<>(anchors.values())));
        remaining.put(replacement.reading().observedAt(), replacement.reading());
        var expected = new ArrayList<Consumption>();
        MeterReadingPolicy.Reading previous = null;
        for (var close : remaining.values()) {
          if (previous != null
              && (previous.equals(replacement.reading())
                  || close.equals(replacement.reading())
                  || (previous.observedAt().isBefore(original.observedAt())
                      && close.observedAt().isAfter(original.observedAt()))))
            expected.add(
                new Consumption(
                    meter,
                    previous.observedAt(),
                    close.observedAt(),
                    previous.value(),
                    close.value(),
                    close.value().subtract(previous.value()),
                    null));
          previous = close;
        }
        assertThat(actual.ready())
            .as("move %s to %s", original.observedAt(), replacement.reading().observedAt())
            .isTrue();
        assertThat(actual.consumption()).containsExactlyElementsOf(expected);
        comparisons++;
      }
    }
    assertThat(comparisons).isEqualTo(143);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void proofsAndAssignmentsMustBeUnambiguousVerifiedAndActuallyRelevant() {
    var known = snapshot(List.of(reading(0, "99")));
    var proofId = UUID.randomUUID();
    var proof =
        new RolloverProof(
            proofId,
            meter,
            at,
            at.plusSeconds(60),
            new BigDecimal("99"),
            new BigDecimal("2"),
            new BigDecimal("100"),
            "Actual cycle");
    var unverified =
        new Snapshot(
            known.meters(),
            known.assignments(),
            known.accepted(),
            known.completeHistory(),
            known.availableEvidence(),
            Map.of(proofId, proof));
    assertThat(policy.validate(reading(60, "3"), row(60, "2"), unverified).reason())
        .isEqualTo("EVIDENCE_UNVERIFIED");
    var wrongKey =
        new Snapshot(
            known.meters(),
            known.assignments(),
            known.accepted(),
            known.completeHistory(),
            Set.of(evidence, proofId),
            Map.of(evidence, proof));
    assertThat(policy.validate(reading(60, "3"), row(60, "2"), wrongKey).reason())
        .isEqualTo("ROLLOVER_BASIS_MISMATCH");
    var wrongLimit =
        new RolloverProof(
            evidence,
            meter,
            at,
            at.plusSeconds(60),
            new BigDecimal("99"),
            new BigDecimal("2"),
            new BigDecimal("200"),
            "Wrong limit");
    var mismatch =
        new Snapshot(
            known.meters(),
            known.assignments(),
            known.accepted(),
            known.completeHistory(),
            known.availableEvidence(),
            Map.of(evidence, wrongLimit));
    assertThat(policy.validate(reading(60, "3"), row(60, "2"), mismatch).reason())
        .isEqualTo("ROLLOVER_BASIS_MISMATCH");
    var assignments = new ArrayList<>(known.assignments());
    assignments.add(
        new MeterAssignmentPolicy.Assignment(
            UUID.randomUUID(), room, Meter.Utility.WATER, at, null));
    var overlap =
        new Snapshot(
            known.meters(),
            assignments,
            known.accepted(),
            known.completeHistory(),
            known.availableEvidence(),
            Map.of());
    assertThat(policy.validate(reading(60, "3"), row(60, "2"), overlap).reason())
        .isEqualTo("ASSIGNMENT_CONFLICT");
    assertThatThrownBy(() ->
            new ReadingCorrectionPolicy.Result(
                false,
                "FAIL",
                List.of(
                    new Consumption(
                        meter,
                        at,
                        at.plusSeconds(60),
                        BigDecimal.ONE,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        null))))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void correctionValidatesBothSidesRatherThanRejectingEveryHistoricalObservation() {
    var original = reading(60, "10");
    var result =
        policy.validate(
            original,
            row(60, "12"),
            snapshot(List.of(reading(0, "1"), reading(120, "20"), reading(240, "40"))));
    assertThat(result.ready()).isTrue();
    assertThat(result.reason()).isNull();
    assertThat(result.consumption())
        .extracting(c -> c.quantity().stripTrailingZeros().toPlainString())
        .containsExactly("11", "8");
    assertThat(result.consumption())
        .extracting(Consumption::to)
        .doesNotContain(at.plusSeconds(240));
    var invalid =
        policy.validate(
            original, row(60, "21"), snapshot(List.of(reading(0, "1"), reading(120, "20"))));
    assertThat(invalid.ready()).isFalse();
    assertThat(invalid.reason()).isEqualTo("ROLLOVER_BASIS_REQUIRED");
    assertThat(invalid.consumption()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void movingAnObservationRechecksTheVacatedGapAndBothNewNeighborsWithoutSparseAnchorIntervals() {
    var forward =
        policy.validate(
            reading(60, "10"),
            row(180, "30"),
            snapshot(
                List.of(
                    reading(0, "1"), reading(120, "20"), reading(240, "40"), reading(300, "50"))));
    assertThat(forward.ready()).isTrue();
    assertThat(forward.consumption())
        .extracting(Consumption::from)
        .containsExactly(at, at.plusSeconds(120), at.plusSeconds(180));
    assertThat(forward.consumption())
        .extracting(c -> c.quantity().stripTrailingZeros().toPlainString())
        .containsExactly("19", "10", "10");
    var backwards =
        policy.validate(
            reading(180, "30"),
            row(60, "10"),
            snapshot(List.of(reading(0, "1"), reading(120, "20"), reading(240, "40"))));
    assertThat(backwards.ready()).isTrue();
    assertThat(backwards.consumption())
        .extracting(Consumption::from)
        .containsExactly(at, at.plusSeconds(60), at.plusSeconds(120));
    var sameGap =
        policy.validate(
            reading(60, "10"),
            row(80, "12"),
            snapshot(List.of(reading(0, "1"), reading(120, "20"))));
    assertThat(sameGap.consumption()).hasSize(2);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void firstLastAndOnlyObservationKeepKnownAbsenceDistinctFromMissingHistory() {
    assertThat(
            policy
                .validate(reading(0, "1"), row(0, "2"), snapshot(List.of(reading(60, "10"))))
                .consumption())
        .hasSize(1);
    assertThat(
            policy
                .validate(reading(120, "20"), row(120, "21"), snapshot(List.of(reading(60, "10"))))
                .consumption())
        .hasSize(1);
    assertThat(policy.validate(reading(0, "1"), row(0, "2"), snapshot(List.of())).ready()).isTrue();
    var known = snapshot(List.of());
    var missing =
        new Snapshot(
            known.meters(),
            known.assignments(),
            List.of(),
            Set.of(),
            known.availableEvidence(),
            Map.of());
    assertThat(policy.validate(reading(0, "1"), row(0, "2"), missing).reason())
        .isEqualTo("SOURCE_INCOMPLETE");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void occupiedTimeAndForeignIdentityCannotMergeCanonicalReadingsOrUseUnexcludedHistory() {
    assertThat(
            policy
                .validate(
                    reading(60, "10"),
                    row(120, "20.0"),
                    snapshot(List.of(reading(0, "1"), reading(120, "20"))))
                .reason())
        .isEqualTo("READING_CONFLICT");
    assertThatThrownBy(() ->
            policy.validate(reading(60, "10"), row(60, "12"), snapshot(List.of(reading(60, "10")))))
        .isInstanceOf(IllegalStateException.class);
    var foreign =
        new SourceRow(
            new MeterReadingPolicy.Reading(UUID.randomUUID(), at, BigDecimal.ONE, "m3"), evidence);
    assertThat(policy.validate(reading(60, "10"), foreign, snapshot(List.of())).reason())
        .isEqualTo("READING_IDENTITY_MISMATCH");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void sourceEvidenceTimeAndRegisterRulesCannotBeBypassedByCorrection() {
    var known = snapshot(List.of());
    assertThat(policy.validate(reading(0, "1"), row(301, "2"), known).reason())
        .isEqualTo("FUTURE_OBSERVATION");
    assertThat(policy.validate(reading(0, "1"), row(0, "100"), known).reason())
        .isEqualTo("REGISTER_OUTSIDE_LIMIT");
    var missing =
        new Snapshot(
            known.meters(),
            known.assignments(),
            List.of(),
            known.completeHistory(),
            Set.of(),
            Map.of());
    assertThat(policy.validate(reading(0, "1"), row(0, "2"), missing).reason())
        .isEqualTo("EVIDENCE_UNVERIFIED");
    var subMicrosecond =
        new SourceRow(
            new MeterReadingPolicy.Reading(meter, at.plusNanos(1), BigDecimal.ONE, "m3"), evidence);
    assertThat(policy.validate(reading(0, "1"), subMicrosecond, known).reason())
        .isEqualTo("TIMESTAMP_PRECISION");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void consumptionCannotBridgeAnUnobservedAssignmentBoundaryOrRoomGap() {
    var known = snapshot(List.of(reading(0, "1"), reading(120, "20")));
    var split =
        new Snapshot(
            known.meters(),
            List.of(
                new MeterAssignmentPolicy.Assignment(
                    meter, room, Meter.Utility.WATER, at, at.plusSeconds(90)),
                new MeterAssignmentPolicy.Assignment(
                    meter, UUID.randomUUID(), Meter.Utility.WATER, at.plusSeconds(90), null)),
            known.accepted(),
            known.completeHistory(),
            known.availableEvidence(),
            Map.of());
    var result = policy.validate(reading(60, "10"), row(60, "12"), split);
    assertThat(result.ready()).isFalse();
    assertThat(result.reason()).isEqualTo("ASSIGNMENT_INTERVAL_UNSUPPORTED");
    assertThat(result.consumption()).isEmpty();
    var boundary = policy.validate(reading(60, "10"), row(90, "12"), split);
    assertThat(boundary.ready()).isTrue();
    assertThat(boundary.consumption()).hasSize(2);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void rolloverMustMatchTheActualChangedIntervalAndVerifiedLimitIncludingIncreasingFullCycle() {
    var known = snapshot(List.of(reading(0, "99")));
    var proof =
        new RolloverProof(
            evidence,
            meter,
            at,
            at.plusSeconds(60),
            new BigDecimal("99"),
            new BigDecimal("2"),
            new BigDecimal("100"),
            "Actual full cycle");
    var verified =
        new Snapshot(
            known.meters(),
            known.assignments(),
            known.accepted(),
            known.completeHistory(),
            known.availableEvidence(),
            Map.of(evidence, proof));
    var result = policy.validate(reading(60, "3"), row(60, "2"), verified);
    assertThat(result.ready()).isTrue();
    assertThat(result.consumption().getFirst().quantity()).isEqualByComparingTo("3");
    assertThat(result.consumption().getFirst().rolloverEvidence()).isEqualTo(evidence);
    assertThat(policy.validate(reading(60, "3"), row(60, "4"), verified).reason())
        .isEqualTo("ROLLOVER_BASIS_MISMATCH");
    var upward =
        new RolloverProof(
            evidence,
            meter,
            at,
            at.plusSeconds(60),
            new BigDecimal("1"),
            new BigDecimal("2"),
            new BigDecimal("100"),
            "Increasing full cycle");
    var upwardFacts =
        new Snapshot(
            known.meters(),
            known.assignments(),
            List.of(reading(0, "1")),
            known.completeHistory(),
            known.availableEvidence(),
            Map.of(evidence, upward));
    assertThat(
            policy
                .validate(reading(60, "3"), row(60, "2"), upwardFacts)
                .consumption()
                .getFirst()
                .quantity())
        .isEqualByComparingTo("101");
  }
}
