package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;

/**
 * Validates actual local Finance correction facts. The caller already owns fresh authorization and
 * the complete earlier billing/source/meter guards; this component neither acquires earlier locks
 * nor admits financial effects. Its output is not permission to change a source.
 */
public final class ReadReadingCorrectionSourceHandler {
  public record Source(
      ReadingReadRepository.Current original,
      ReadingBatchPolicy.SourceRow replacement,
      Instant evaluatedAt,
      ReadingCorrectionPolicy.Result intervals,
      Meter.Utility utility,
      Set<UUID> touchedRooms,
      List<Dependency> dependencies) {
    public Source {
      Objects.requireNonNull(utility);
      touchedRooms = Set.copyOf(touchedRooms);
      dependencies = List.copyOf(dependencies);
    }
  }

  /**
   * A consumption interval whose generated charges depend on this correction: half-open {@code
   * [from,to)}, or the observation instant itself when {@code from} equals {@code to}.
   */
  public record Dependency(Instant from, Instant to) {
    public Dependency {
      Objects.requireNonNull(from);
      if (Objects.requireNonNull(to).isBefore(from))
        throw new IllegalArgumentException("Invalid correction dependency");
    }

    public boolean point() {
      return from.equals(to);
    }
  }

  private final Function<UUID, Optional<ReadingReadRepository.Current>> readings;
  private final Function<UUID, Optional<EvidenceRow>> evidence;
  private final ReadingSnapshotReadRepository snapshots;
  private final Clock clock;

  public ReadReadingCorrectionSourceHandler(
      ReadingReadRepository readings,
      EvidenceReadRepository evidence,
      ReadingSnapshotReadRepository snapshots,
      Clock clock) {
    this.readings = Objects.requireNonNull(readings)::find;
    this.evidence = Objects.requireNonNull(evidence)::find;
    this.snapshots = Objects.requireNonNull(snapshots);
    this.clock = Objects.requireNonNull(clock);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08 AC-S2-F15-002-06
  public Source read(
      UUID readingId, long expectedRevision, ReadingBatchPolicy.SourceRow replacement) {
    return read(readingId, expectedRevision, replacement, null);
  }

  /**
   * As {@link #read(UUID, long, ReadingBatchPolicy.SourceRow)}, with an optional replacement
   * ROLLOVER proof for the interval the corrected observation closes. The proof must be retained
   * ROLLOVER evidence created no later than now; the snapshot then supersedes the target's own
   * proof with it, and the policy validates it against the corrected interval and register limit.
   */
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08 AC-S2-F15-002-06
  public Source read(
      UUID readingId,
      long expectedRevision,
      ReadingBatchPolicy.SourceRow replacement,
      UUID rolloverEvidence) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Correction source read requires caller write transaction");
    Objects.requireNonNull(readingId);
    Objects.requireNonNull(replacement);
    if (expectedRevision < 1 || expectedRevision == Long.MAX_VALUE)
      throw new IllegalArgumentException("Invalid expected reading revision");
    var current =
        readings
            .apply(readingId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown reading"));
    var revision = Objects.requireNonNull(current.revision());
    if (!readingId.equals(current.id()) || revision.revision() < 1)
      throw new IllegalStateException("Inconsistent canonical reading");
    if (revision.revision() != expectedRevision)
      throw new IllegalArgumentException("Stale reading revision");
    var next = replacement.reading();
    if (!current.meterId().equals(next.meterId()) || !current.unit().equals(next.unit()))
      throw new IllegalArgumentException("Reading identity cannot change");
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    if (at.isBefore(revision.recordedAt()))
      throw new IllegalStateException("Clock regressed before current reading revision");
    var proof =
        evidence
            .apply(replacement.evidenceReference())
            .orElseThrow(() -> new IllegalArgumentException("Correction evidence required"));
    if (!replacement.evidenceReference().equals(proof.id())
        || proof.kind() != FinanceEvidence.Kind.CORRECTION
        || proof.createdAt().isAfter(at))
      throw new IllegalArgumentException("Correction evidence purpose or time mismatch");
    if (rolloverEvidence != null) {
      var rollover =
          evidence
              .apply(rolloverEvidence)
              .orElseThrow(() -> new IllegalArgumentException("Rollover evidence required"));
      if (!rolloverEvidence.equals(rollover.id())
          || rollover.kind() != FinanceEvidence.Kind.ROLLOVER
          || rollover.createdAt().isAfter(at))
        throw new IllegalArgumentException("Rollover evidence purpose or time mismatch");
    }
    var sources =
        rolloverEvidence == null
            ? snapshots.readForCorrection(List.of(replacement), readingId)
            : snapshots.readForCorrection(List.of(replacement), readingId, rolloverEvidence);
    // The actual snapshot producer verifies retained content/digest and rollover context.
    var original =
        new MeterReadingPolicy.Reading(
            current.meterId(), revision.observedAt(), revision.value(), current.unit());
    var intervals =
        new ReadingCorrectionPolicy(Clock.fixed(at, ZoneOffset.UTC))
            .validate(original, replacement, sources);
    var meter = sources.meters().get(current.meterId());
    if (meter == null) throw new IllegalStateException("Correction snapshot lacks its meter");
    // Every interval the correction changes: the recalculated replacement intervals plus the
    // original intervals around the vacated observation (they disappear or change when the
    // observation moves past a neighbour). A meter's only observation has no interval; then the
    // observation instants themselves carry the dependency. Refused results carry none.
    var dependencies = new LinkedHashSet<Dependency>();
    if (intervals.ready()) {
      for (var interval : intervals.consumption())
        dependencies.add(new Dependency(interval.from(), interval.to()));
      Instant before = null, after = null;
      var vacated = revision.observedAt();
      for (var reading : sources.accepted()) {
        if (!reading.meterId().equals(current.meterId())) continue;
        var t = reading.observedAt();
        if (t.isBefore(vacated) && (before == null || t.isAfter(before))) before = t;
        if (t.isAfter(vacated) && (after == null || t.isBefore(after))) after = t;
      }
      if (before != null) dependencies.add(new Dependency(before, vacated));
      if (after != null) dependencies.add(new Dependency(vacated, after));
      if (dependencies.isEmpty()) {
        dependencies.add(new Dependency(vacated, vacated));
        dependencies.add(new Dependency(next.observedAt(), next.observedAt()));
      }
    }
    var rooms = new HashSet<UUID>();
    for (var dependency : dependencies)
      for (var assignment : sources.assignments()) {
        if (!assignment.meterId().equals(current.meterId())) continue;
        boolean covers =
            dependency.point()
                ? !dependency.from().isBefore(assignment.from())
                    && (assignment.to() == null || !dependency.from().isAfter(assignment.to()))
                : assignment.from().isBefore(dependency.to())
                    && (assignment.to() == null || assignment.to().isAfter(dependency.from()));
        if (covers) rooms.add(assignment.roomId());
      }
    return new Source(
        current, replacement, at, intervals, meter.utility(), rooms, List.copyOf(dependencies));
  }
}
