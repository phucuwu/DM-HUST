package vn.edu.hust.dmhust.modules.finance.contract;

import java.util.UUID;

/**
 * PROPOSED C-10 v1 (specs/015-s2-metering-billing/contracts/financial-readiness-query-v1.md), not
 * agreed with D and not implemented: the stay scope it needs is an open decision. C's composition
 * of its own inputs is {@code application.clearance.ReadFinancialReadinessHandler}.
 *
 * <p>A pure snapshot read. It joins the caller's transaction, takes no row or advisory lock, writes
 * nothing and never changes a D record. A caller that finalizes clearance holds C's billing guard
 * for the student and passes a reference captured after the guard.
 */
public interface FinancialReadinessQuery {
  FinancialReadiness evaluate(
      UUID studentId, UUID stayId, String expectedStayRevision, BalanceReference reference);
}
