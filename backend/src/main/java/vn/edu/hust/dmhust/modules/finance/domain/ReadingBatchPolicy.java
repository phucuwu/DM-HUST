package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/** Semantic validation against an authoritative Finance snapshot, before any acceptance write. */
public final class ReadingBatchPolicy {
  private final Clock clock;

  public ReadingBatchPolicy(Clock clock) {
    this.clock = Objects.requireNonNull(clock);
  }

  public record SourceRow(MeterReadingPolicy.Reading reading, UUID evidenceReference) {
    public SourceRow {
      Objects.requireNonNull(reading);
      Objects.requireNonNull(evidenceReference);
    }
  }

  /** One documented full cycle with both actual observations and the configured register limit. */
  public record RolloverProof(
      UUID evidenceReference,
      UUID meterId,
      Instant from,
      Instant to,
      BigDecimal opening,
      BigDecimal closing,
      BigDecimal registerLimit,
      String reason) {
    public RolloverProof {
      Objects.requireNonNull(evidenceReference);
      Objects.requireNonNull(meterId);
      Objects.requireNonNull(from);
      ExactMoney.quantity(opening);
      ExactMoney.quantity(closing);
      ExactMoney.quantity(registerLimit);
      if (!to.isAfter(from)
          || registerLimit.signum() == 0
          || opening.compareTo(registerLimit) >= 0
          || closing.compareTo(registerLimit) >= 0
          || reason.isBlank()
          || reason.codePointCount(0, reason.length()) > 1000)
        throw new IllegalArgumentException("Invalid rollover evidence");
    }
  }

  /**
   * The Finance producer verifies evidence contents and source completeness under the command's
   * meter guards. Accepted observations must bracket every input and include the latest known
   * observation. Assignments include potential overlaps for the same meter and room/utility. The
   * completeHistory set identifies successful authoritative queries, including a known absence of
   * earlier readings for a first baseline.
   */
  public record Snapshot(
      Map<UUID, Meter> meters,
      List<MeterAssignmentPolicy.Assignment> assignments,
      List<MeterReadingPolicy.Reading> accepted,
      Set<UUID> completeHistory,
      Set<UUID> availableEvidence,
      Map<UUID, RolloverProof> rollovers) {
    public Snapshot {
      meters = Map.copyOf(meters);
      assignments = List.copyOf(assignments);
      accepted = List.copyOf(accepted);
      completeHistory = Set.copyOf(completeHistory);
      availableEvidence = Set.copyOf(availableEvidence);
      rollovers = Map.copyOf(rollovers);
    }
  }

  public record Consumption(
      UUID meterId,
      Instant from,
      Instant to,
      BigDecimal opening,
      BigDecimal closing,
      BigDecimal quantity,
      UUID rolloverEvidence) {}

  public record Result(
      boolean ready,
      List<ReadingImport.RowReport> report,
      List<SourceRow> newReadings,
      List<Consumption> consumption) {
    public Result {
      report = List.copyOf(report);
      newReadings = List.copyOf(newReadings);
      consumption = List.copyOf(consumption);
    }
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-04
  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-05 AC-S2-F15-002-06
  public Result validate(List<SourceRow> source, Snapshot snapshot) {
    var rows = List.copyOf(source);
    Objects.requireNonNull(snapshot);
    var checked = new MeterReadingPolicy().validate(rows.stream().map(SourceRow::reading).toList());
    var errors = new HashMap<Integer, String>();
    for (int at : checked.conflictingRows()) errors.put(at, "READING_CONFLICT");
    var byMeter =
        snapshot.assignments().stream()
            .collect(Collectors.groupingBy(MeterAssignmentPolicy.Assignment::meterId));
    var byRoom =
        snapshot.assignments().stream()
            .collect(Collectors.groupingBy(a -> new RoomUtility(a.roomId(), a.utility())));
    var conflicted = overlapMeters(byMeter.values());
    conflicted.addAll(overlapMeters(byRoom.values()));
    var history = history(snapshot.accepted());
    var candidates = new LinkedHashMap<Key, SourceRow>();
    var indices = new HashMap<Key, Integer>();
    var duplicates = new HashSet<Integer>();
    Instant now = clock.instant();
    for (int i = 0; i < rows.size(); i++) {
      var row = rows.get(i);
      String error = problem(row, snapshot, byMeter, conflicted, now);
      if (error != null) errors.putIfAbsent(i, error);
      if (errors.containsKey(i)) continue;
      var reading = row.reading();
      var key = new Key(reading.meterId(), reading.observedAt());
      var existing =
          history
              .getOrDefault(reading.meterId(), Collections.emptyNavigableMap())
              .get(reading.observedAt());
      if (existing != null) {
        if (same(existing, reading)) duplicates.add(i);
        else errors.put(i, "READING_CONFLICT");
      } else if (candidates.putIfAbsent(key, row) == null) indices.put(key, i);
      else duplicates.add(i);
    }
    var amounts = consumption(snapshot, history, candidates, indices, errors);
    var report = new ArrayList<ReadingImport.RowReport>();
    for (int i = 0; i < rows.size(); i++) {
      var reading = rows.get(i).reading();
      var candidate = indices.get(new Key(reading.meterId(), reading.observedAt()));
      String issue = errors.get(i);
      if (issue == null && candidate != null) issue = errors.get(candidate);
      var status = ReadingImport.Status.VALID;
      if (duplicates.contains(i)) status = ReadingImport.Status.DUPLICATE;
      if (issue != null) status = ReadingImport.Status.EXCEPTION;
      report.add(new ReadingImport.RowReport(i, status, issue));
    }
    boolean ready = report.stream().noneMatch(r -> r.status() == ReadingImport.Status.EXCEPTION);
    return new Result(
        ready,
        report,
        ready ? new ArrayList<>(candidates.values()) : List.of(),
        ready ? amounts : List.of());
  }

  private record Key(UUID meter, Instant at) {}

  private record RoomUtility(UUID room, Meter.Utility utility) {}

  /** Shared source checks; correction chronology is deliberately validated separately. */
  String sourceProblem(SourceRow row, Snapshot snapshot) {
    var byMeter =
        snapshot.assignments().stream()
            .collect(Collectors.groupingBy(MeterAssignmentPolicy.Assignment::meterId));
    var byRoom =
        snapshot.assignments().stream()
            .collect(Collectors.groupingBy(a -> new RoomUtility(a.roomId(), a.utility())));
    var conflicts = overlapMeters(byMeter.values());
    conflicts.addAll(overlapMeters(byRoom.values()));
    return problem(row, snapshot, byMeter, conflicts, clock.instant());
  }

  private boolean same(MeterReadingPolicy.Reading a, MeterReadingPolicy.Reading b) {
    return a.unit().equals(b.unit()) && a.value().compareTo(b.value()) == 0;
  }

  private Map<UUID, NavigableMap<Instant, MeterReadingPolicy.Reading>> history(
      List<MeterReadingPolicy.Reading> readings) {
    var grouped = new HashMap<UUID, NavigableMap<Instant, MeterReadingPolicy.Reading>>();
    for (var reading : readings) {
      var previous =
          grouped
              .computeIfAbsent(reading.meterId(), ignored -> new TreeMap<>())
              .putIfAbsent(reading.observedAt(), reading);
      if (previous != null && !same(previous, reading))
        throw new IllegalStateException("Conflicting canonical history");
    }
    return grouped;
  }

  private Set<UUID> overlapMeters(Collection<List<MeterAssignmentPolicy.Assignment>> groups) {
    var result = new HashSet<UUID>();
    for (var group : groups) {
      MeterAssignmentPolicy.Assignment previous = null;
      for (var row :
          group.stream()
              .sorted(Comparator.comparing(MeterAssignmentPolicy.Assignment::from))
              .toList()) {
        if (previous != null && (previous.to() == null || row.from().isBefore(previous.to()))) {
          result.add(previous.meterId());
          result.add(row.meterId());
          if (previous.to() != null && (row.to() == null || row.to().isAfter(previous.to())))
            previous = row;
        } else previous = row;
      }
    }
    return result;
  }

  private String problem(
      SourceRow row,
      Snapshot snapshot,
      Map<UUID, List<MeterAssignmentPolicy.Assignment>> assignments,
      Set<UUID> conflicts,
      Instant now) {
    var reading = row.reading();
    if (!snapshot.completeHistory().contains(reading.meterId())) return "SOURCE_INCOMPLETE";
    var meter = snapshot.meters().get(reading.meterId());
    if (meter == null) return "METER_UNKNOWN";
    if (!meter.id().equals(reading.meterId())) return "METER_SOURCE_MISMATCH";
    if (!meter.unit().equals(reading.unit())) return "METER_UNIT_MISMATCH";
    if (reading.observedAt().isAfter(now)) return "FUTURE_OBSERVATION";
    if (reading.observedAt().getNano() % 1000 != 0) return "TIMESTAMP_PRECISION";
    if (meter.registerLimit() != null
        && (meter.registerLimit().signum() == 0
            || reading.value().compareTo(meter.registerLimit()) >= 0))
      return "REGISTER_OUTSIDE_LIMIT";
    if (!snapshot.availableEvidence().contains(row.evidenceReference()))
      return "EVIDENCE_UNVERIFIED";
    if (conflicts.contains(reading.meterId())) return "ASSIGNMENT_CONFLICT";
    boolean assigned =
        assignments.getOrDefault(reading.meterId(), List.of()).stream()
            .anyMatch(a ->
                a.utility() == meter.utility()
                    && !reading.observedAt().isBefore(a.from())
                    && (a.to() == null || !reading.observedAt().isAfter(a.to())));
    return assigned ? null : "ASSIGNMENT_MISSING";
  }

  private List<Consumption> consumption(
      Snapshot snapshot,
      Map<UUID, NavigableMap<Instant, MeterReadingPolicy.Reading>> history,
      Map<Key, SourceRow> candidates,
      Map<Key, Integer> indices,
      Map<Integer, String> errors) {
    var timelines = new HashMap<UUID, NavigableMap<Instant, MeterReadingPolicy.Reading>>();
    for (var entry : candidates.entrySet()) {
      var key = entry.getKey();
      var existing = history.getOrDefault(key.meter(), Collections.emptyNavigableMap());
      if (!existing.isEmpty() && key.at().isBefore(existing.lastKey()))
        errors.putIfAbsent(indices.get(key), "OUT_OF_SEQUENCE_REQUIRES_REVIEW");
      timelines
          .computeIfAbsent(key.meter(), ignored -> new TreeMap<>(existing))
          .put(key.at(), entry.getValue().reading());
    }
    var amounts = new ArrayList<Consumption>();
    for (var entry : timelines.entrySet()) {
      MeterReadingPolicy.Reading previous = null;
      for (var reading : entry.getValue().values()) {
        var key = new Key(reading.meterId(), reading.observedAt());
        if (previous != null && candidates.containsKey(key)) {
          var source = candidates.get(key);
          var proof = snapshot.rollovers().get(source.evidenceReference());
          var meter = snapshot.meters().get(reading.meterId());
          if (proof != null
              && !matches(proof, meter, previous, reading, source.evidenceReference()))
            errors.putIfAbsent(indices.get(key), "ROLLOVER_BASIS_MISMATCH");
          else {
            try {
              BigDecimal quantity =
                  new MeterReadingPolicy()
                      .consumption(
                          previous.value(), reading.value(), meter.registerLimit(), proof != null);
              amounts.add(
                  new Consumption(
                      meter.id(),
                      previous.observedAt(),
                      reading.observedAt(),
                      previous.value(),
                      reading.value(),
                      quantity,
                      proof == null ? null : proof.evidenceReference()));
            } catch (IllegalArgumentException invalid) {
              errors.putIfAbsent(indices.get(key), "ROLLOVER_BASIS_REQUIRED");
            }
          }
        }
        previous = reading;
      }
    }
    return amounts.stream()
        .sorted(
            Comparator.comparing(Consumption::meterId, UtilitySharePolicy.STUDENT_ORDER)
                .thenComparing(Consumption::from)
                .thenComparing(Consumption::to))
        .toList();
  }

  private boolean matches(
      RolloverProof proof,
      Meter meter,
      MeterReadingPolicy.Reading open,
      MeterReadingPolicy.Reading close,
      UUID evidence) {
    return proof.evidenceReference().equals(evidence)
        && proof.meterId().equals(meter.id())
        && proof.from().equals(open.observedAt())
        && proof.to().equals(close.observedAt())
        && proof.opening().compareTo(open.value()) == 0
        && proof.closing().compareTo(close.value()) == 0
        && meter.registerLimit() != null
        && proof.registerLimit().compareTo(meter.registerLimit()) == 0;
  }
}
