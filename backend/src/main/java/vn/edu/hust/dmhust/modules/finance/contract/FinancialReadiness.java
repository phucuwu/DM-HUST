package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * C-10 v1 answer, AGREED (record 29; R-5 pending the lead)
 * (specs/015-s2-metering-billing/contracts/financial-readiness-query-v1.md). It carries no amount,
 * invoice id, payment or evidence data. {@code hasPositivePostedDebt} is empty when the debt basis
 * is unknown or stale. {@code coveredStayRevision} is the stay revision C's scope was verified
 * against; it is empty when C could not verify the stay, and the answer is then never
 * source-complete.
 */
// TRACE: US-S2-F15-009 AC-S2-F15-009-01 AC-S2-F15-009-02 AC-S2-F15-009-03
public record FinancialReadiness(
    UUID studentId,
    UUID stayId,
    Optional<Boolean> hasPositivePostedDebt,
    boolean sourceComplete,
    boolean finalChargesComplete,
    Set<ReadinessBlock> blockingCategories,
    BalanceReference reference,
    long financeRevision,
    Optional<String> coveredStayRevision) {

  public FinancialReadiness {
    Objects.requireNonNull(studentId);
    Objects.requireNonNull(stayId);
    Objects.requireNonNull(hasPositivePostedDebt);
    Objects.requireNonNull(reference);
    Objects.requireNonNull(coveredStayRevision);
    blockingCategories =
        blockingCategories.isEmpty()
            ? Set.of()
            : Set.copyOf(EnumSet.copyOf(Objects.requireNonNull(blockingCategories)));
    if (financeRevision < 0 || financeRevision > reference.ledgerRevision())
      throw new IllegalArgumentException("Finance revision outside the reference");
    if (sourceComplete && (hasPositivePostedDebt.isEmpty() || coveredStayRevision.isEmpty()))
      throw new IllegalArgumentException(
          "A complete answer needs a debt value and a stay revision");
    if (coveredStayRevision.isPresent() && coveredStayRevision.get().isBlank())
      throw new IllegalArgumentException("Blank stay revision");
    if (blockingCategories.contains(ReadinessBlock.FINANCE_INCOMPLETE) == sourceComplete
        || blockingCategories.contains(ReadinessBlock.UNRESOLVED_FINAL_CHARGES)
            == finalChargesComplete
        || blockingCategories.contains(ReadinessBlock.POSITIVE_POSTED_BALANCE)
            != hasPositivePostedDebt.orElse(false))
      throw new IllegalArgumentException("Blocking categories disagree with the readiness facts");
  }

  /**
   * Financially ready for this stay revision only; D still owns every other precondition and the
   * clearance transition itself.
   */
  public boolean readyFor(String expectedStayRevision) {
    return blockingCategories.isEmpty()
        && coveredStayRevision.equals(Optional.of(expectedStayRevision));
  }
}
