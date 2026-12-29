package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Whether every required student-month has a final Finance result. Pure: the caller supplies the
 * required months (the stay scope) and the committed month results it read.
 */
public final class FinalChargePolicy {
  /** The most months one evaluation accepts: ten years of a stay. */
  public static final int MAX_MONTHS = 120;

  public enum State {
    PREVIEW,
    ISSUED,
    NO_CHARGE
  }

  /** One committed month result of the student. */
  public record Month(
      LocalDate billingMonth, State state, boolean hasOriginalInvoice, boolean currentRevision) {
    public Month {
      Objects.requireNonNull(billingMonth);
      Objects.requireNonNull(state);
    }
  }

  /**
   * {@code unresolved}: no result, or a preview (also a reopened one that keeps its original
   * invoice). {@code inconsistent}: a result whose stored facts contradict its state.
   */
  public record Result(SortedSet<LocalDate> unresolved, SortedSet<LocalDate> inconsistent) {
    public Result {
      unresolved = Collections.unmodifiableSortedSet(new TreeSet<>(unresolved));
      inconsistent = Collections.unmodifiableSortedSet(new TreeSet<>(inconsistent));
    }

    public boolean complete() {
      return unresolved.isEmpty() && inconsistent.isEmpty();
    }
  }

  /** Rejects an empty, oversized or misaligned scope, and a result outside it. */
  public static void requireScope(Set<LocalDate> required) {
    Objects.requireNonNull(required);
    if (required.isEmpty() || required.size() > MAX_MONTHS)
      throw new IllegalArgumentException("Required months must be 1 to " + MAX_MONTHS);
    for (LocalDate month : required)
      if (month.getDayOfMonth() != 1)
        throw new IllegalArgumentException("Required month is not a billing month");
  }

  // TRACE: US-S2-F15-009 AC-S2-F15-009-02
  public Result evaluate(Set<LocalDate> required, Collection<Month> found) {
    requireScope(required);
    var byMonth = new HashMap<LocalDate, Month>();
    for (Month month : found) {
      if (!required.contains(month.billingMonth())
          || byMonth.put(month.billingMonth(), month) != null)
        throw new IllegalStateException("Foreign or duplicate month result");
    }
    var unresolved = new TreeSet<LocalDate>();
    var inconsistent = new TreeSet<LocalDate>();
    for (LocalDate month : required) {
      Month result = byMonth.get(month);
      if (result == null) {
        unresolved.add(month);
      } else if (!result.currentRevision() || contradicts(result)) {
        inconsistent.add(month);
      } else if (result.state() == State.PREVIEW) {
        unresolved.add(month);
      }
    }
    return new Result(unresolved, inconsistent);
  }

  /** An issued result needs its original invoice; a no-charge result has none. */
  private static boolean contradicts(Month result) {
    return switch (result.state()) {
      case ISSUED -> !result.hasOriginalInvoice();
      case NO_CHARGE -> result.hasOriginalInvoice();
      case PREVIEW -> false;
    };
  }
}
