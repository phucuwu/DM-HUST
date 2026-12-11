package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.*;

/** Validates the changed intervals of one retained canonical observation. */
public final class ReadingCorrectionPolicy {
  private final ReadingBatchPolicy sources;

  public ReadingCorrectionPolicy(Clock clock) {
    sources = new ReadingBatchPolicy(Objects.requireNonNull(clock));
  }

  public record Result(boolean ready, String reason, List<Consumption> consumption) {
    public Result {
      consumption = List.copyOf(consumption);
      if (ready != (reason == null) || (!ready && !consumption.isEmpty()))
        throw new IllegalArgumentException("Inconsistent correction result");
    }
  }

  private record Edge(MeterReadingPolicy.Reading open, MeterReadingPolicy.Reading close) {}

  /**
   * Snapshot must exclude the exact canonical target and bracket BOTH original and replacement
   * points, plus latest. It is not a complete timeline; only touched edges may be reconstructed.
   * Evidence/proofs are verified Finance facts supplied under the caller's existing meter guards.
   */
  // TRACE: US-S2-F15-002 AC-S2-F15-002-08 AC-S2-F15-002-06
  public Result validate(
      MeterReadingPolicy.Reading original, SourceRow replacement, Snapshot snapshot) {
    Objects.requireNonNull(original);
    Objects.requireNonNull(snapshot);
    var next = replacement.reading();
    if (!original.meterId().equals(next.meterId()) || !original.unit().equals(next.unit()))
      return failure("READING_IDENTITY_MISMATCH");
    String problem = sources.sourceProblem(replacement, snapshot);
    if (problem != null) return failure(problem);
    problem =
        sources.sourceProblem(new SourceRow(original, replacement.evidenceReference()), snapshot);
    if (problem != null) return failure(problem);
    var history = new TreeMap<Instant, MeterReadingPolicy.Reading>();
    for (var reading : snapshot.accepted()) {
      if (!reading.meterId().equals(original.meterId())) continue;
      if (reading.observedAt().equals(original.observedAt()))
        throw new IllegalStateException(
            "Correction snapshot still contains the target observation");
      if (!reading.unit().equals(original.unit())
          || history.putIfAbsent(reading.observedAt(), reading) != null)
        throw new IllegalStateException("Inconsistent canonical correction history");
    }
    if (history.containsKey(next.observedAt())) return failure("READING_CONFLICT");
    history.put(next.observedAt(), next);
    var edges = new LinkedHashSet<Edge>();
    add(edges, history.lowerEntry(next.observedAt()), history.floorEntry(next.observedAt()));
    add(edges, history.floorEntry(next.observedAt()), history.higherEntry(next.observedAt()));
    if (!original.observedAt().equals(next.observedAt()))
      add(
          edges,
          history.lowerEntry(original.observedAt()),
          history.ceilingEntry(original.observedAt()));
    var ordered = edges.stream().sorted(Comparator.comparing(e -> e.open().observedAt())).toList();
    var consumption = new ArrayList<Consumption>();
    var usedProofs = new HashSet<UUID>();
    var meter = snapshot.meters().get(original.meterId());
    for (var edge : ordered) {
      boolean assigned =
          snapshot.assignments().stream()
              .anyMatch(a ->
                  a.meterId().equals(meter.id())
                      && a.utility() == meter.utility()
                      && !edge.open().observedAt().isBefore(a.from())
                      && (a.to() == null || !edge.close().observedAt().isAfter(a.to())));
      if (!assigned) return failure("ASSIGNMENT_INTERVAL_UNSUPPORTED");
      var proofs =
          snapshot.rollovers().entrySet().stream()
              .filter(e ->
                  e.getValue().meterId().equals(meter.id())
                      && e.getValue().from().equals(edge.open().observedAt())
                      && e.getValue().to().equals(edge.close().observedAt()))
              .toList();
      if (proofs.size() > 1) return failure("ROLLOVER_BASIS_MISMATCH");
      RolloverProof proof = proofs.isEmpty() ? null : proofs.getFirst().getValue();
      if (proof != null) {
        if (!proofs.getFirst().getKey().equals(proof.evidenceReference())
            || proof.opening().compareTo(edge.open().value()) != 0
            || proof.closing().compareTo(edge.close().value()) != 0
            || meter.registerLimit() == null
            || proof.registerLimit().compareTo(meter.registerLimit()) != 0)
          return failure("ROLLOVER_BASIS_MISMATCH");
        if (!snapshot.availableEvidence().contains(proof.evidenceReference()))
          return failure("EVIDENCE_UNVERIFIED");
        usedProofs.add(proof.evidenceReference());
      }
      try {
        var quantity =
            new MeterReadingPolicy()
                .consumption(
                    edge.open().value(),
                    edge.close().value(),
                    meter.registerLimit(),
                    proof != null);
        consumption.add(
            new Consumption(
                meter.id(),
                edge.open().observedAt(),
                edge.close().observedAt(),
                edge.open().value(),
                edge.close().value(),
                quantity,
                proof == null ? null : proof.evidenceReference()));
      } catch (IllegalArgumentException invalid) {
        return failure("ROLLOVER_BASIS_REQUIRED");
      }
    }
    if (!usedProofs.equals(snapshot.rollovers().keySet()))
      return failure("ROLLOVER_BASIS_MISMATCH");
    return new Result(true, null, consumption);
  }

  private void add(
      Set<Edge> edges,
      Map.Entry<Instant, MeterReadingPolicy.Reading> open,
      Map.Entry<Instant, MeterReadingPolicy.Reading> close) {
    if (open != null && close != null) edges.add(new Edge(open.getValue(), close.getValue()));
  }

  private Result failure(String reason) {
    return new Result(false, reason, List.of());
  }
}
