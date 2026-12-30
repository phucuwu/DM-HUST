package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.UUID;

/**
 * C-10 v1, AGREED by C and D (record 29; R-5 still needs the lead):
 * specs/015-s2-metering-billing/contracts/financial-readiness-query-v1.md. Implemented by {@code
 * finance.application.clearance.ReadStayFinancialReadinessHandler}.
 *
 * <p>C reads D's residency facts ({@link ResidencyFactsPort}) for the stay over {@code [stayFrom,
 * stayToExclusive)} with {@code expectedStayRevision}, verifies that revision and derives the
 * months touched by the stay's {@code CheckedIn} and {@code Allocated} segments in
 * Asia/Ho_Chi_Minh. {@code stayFrom} must lie at or before the start of the stay's first held place
 * and {@code stayToExclusive} at or after its final departure, and not after now: C cannot see a
 * segment cut off by a narrower window, and a window that ends in the future is never covered.
 *
 * <p>A pure snapshot read. It joins the caller's transaction, takes no row or advisory lock, writes
 * nothing and never changes a D record. It has no actor: the caller authorizes before the call. A
 * caller that finalizes clearance holds C's billing guard for the student and passes a reference
 * captured after the guard.
 *
 * @throws IllegalArgumentException for an empty or reversed window, a blank revision, a reference
 *     beyond the committed Finance head, and a verified stay that has no residency segment (R-2)
 */
public interface FinancialReadinessQuery {
  FinancialReadiness evaluate(
      UUID studentId,
      UUID stayId,
      String expectedStayRevision,
      Instant stayFrom,
      Instant stayToExclusive,
      BalanceReference reference);
}
