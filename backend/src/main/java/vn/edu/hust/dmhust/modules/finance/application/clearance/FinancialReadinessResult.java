package vn.edu.hust.dmhust.modules.finance.application.clearance;

import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.contract.ReadinessBlock;

/**
 * C's readiness facts for one student over an explicit set of required months. It carries no amount
 * or invoice id. {@code unresolvedMonths} and {@code incompleteReasons} are Finance-internal
 * diagnostics; the proposed C-10 projection to D does not include them.
 */
public record FinancialReadinessResult(
    UUID studentAccountId,
    Optional<Boolean> hasPositivePostedDebt,
    boolean sourceComplete,
    boolean finalChargesComplete,
    Set<ReadinessBlock> blockingCategories,
    BalanceReference reference,
    long financeRevision,
    SortedSet<LocalDate> unresolvedMonths,
    Set<IncompleteReason> incompleteReasons) {

  /** Why the Finance sources are not complete. */
  public enum IncompleteReason {
    /** The posted balance at the reference is incomplete or inconsistent. */
    BALANCE_INCOMPLETE,
    /** The student has a finance change committed after the reference. */
    STALE_REFERENCE,
    /** A required month result contradicts its own state. */
    INCONSISTENT_RESULT
  }

  public FinancialReadinessResult {
    Objects.requireNonNull(studentAccountId);
    Objects.requireNonNull(hasPositivePostedDebt);
    Objects.requireNonNull(reference);
    blockingCategories =
        blockingCategories.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(blockingCategories));
    unresolvedMonths = Collections.unmodifiableSortedSet(new TreeSet<>(unresolvedMonths));
    incompleteReasons =
        incompleteReasons.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(incompleteReasons));
    if (sourceComplete != incompleteReasons.isEmpty()
        || (sourceComplete && hasPositivePostedDebt.isEmpty())
        || (finalChargesComplete && !unresolvedMonths.isEmpty())
        || (sourceComplete && finalChargesComplete != unresolvedMonths.isEmpty()))
      throw new IllegalArgumentException("Inconsistent readiness facts");
  }

  /** Financially ready on C's own inputs; the stay scope still has to be D's agreed one. */
  public boolean ready() {
    return blockingCategories.isEmpty();
  }
}
