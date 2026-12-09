package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.time.*;
import java.util.*;

/** Validates the complete supplied source; an exception report contains no accepted subset. */
public final class MeterReadingPolicy {
  public record Reading(UUID meterId, Instant observedAt, BigDecimal value, String unit) {
    public Reading {
      Objects.requireNonNull(meterId);
      Objects.requireNonNull(observedAt);
      ExactMoney.quantity(value);
      if (!Set.of("kWh", "m3").contains(unit))
        throw new IllegalArgumentException("Unknown reading unit");
    }
  }

  private record Key(UUID meterId, Instant observedAt) {}

  public record Validation(boolean ready, List<Reading> readings, List<Integer> conflictingRows) {
    public Validation {
      readings = List.copyOf(readings);
      conflictingRows = List.copyOf(conflictingRows);
    }
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-03 AC-S2-F15-002-04
  public Validation validate(List<Reading> rows) {
    var snapshot = List.copyOf(rows);
    if (snapshot.isEmpty() || snapshot.size() > 50000)
      throw new IllegalArgumentException("Reading count outside file limits");
    var grouped = new LinkedHashMap<Key, List<Integer>>();
    for (int i = 0; i < snapshot.size(); i++) {
      var row = snapshot.get(i);
      grouped
          .computeIfAbsent(new Key(row.meterId(), row.observedAt()), ignored -> new ArrayList<>())
          .add(i);
    }
    var accepted = new ArrayList<Reading>();
    var conflicts = new TreeSet<Integer>();
    for (var indices : grouped.values()) {
      Reading first = snapshot.get(indices.getFirst());
      boolean same =
          indices.stream()
              .map(snapshot::get)
              .allMatch(
                  r -> r.value().compareTo(first.value()) == 0 && r.unit().equals(first.unit()));
      if (same) accepted.add(first);
      else indices.forEach(conflicts::add);
    }
    return conflicts.isEmpty()
        ? new Validation(true, accepted, List.of())
        : new Validation(false, List.of(), new ArrayList<>(conflicts));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-06
  public BigDecimal consumption(
      BigDecimal open, BigDecimal close, BigDecimal limit, boolean rolloverVerified) {
    ExactMoney.quantity(open);
    ExactMoney.quantity(close);
    if (limit != null) {
      ExactMoney.quantity(limit);
      if (limit.signum() == 0 || open.compareTo(limit) >= 0 || close.compareTo(limit) >= 0)
        throw new IllegalArgumentException("Register outside rollover limit");
    }
    if (rolloverVerified) {
      if (limit == null) throw new IllegalArgumentException("Rollover requires evidence and limit");
      return limit.subtract(open).add(close);
    }
    if (close.compareTo(open) >= 0) return close.subtract(open);
    throw new IllegalArgumentException("Rollover requires evidence and limit");
  }
}
