package vn.edu.hust.dmhust.modules.finance.contract;

/**
 * PROPOSED C-10 v1 (specs/015-s2-metering-billing/contracts/financial-readiness-query-v1.md): the
 * three blocking categories D may show to Accommodation Staff ([DEC3] BA-9). No amount, invoice or
 * evidence detail travels with them.
 */
public enum ReadinessBlock {
  POSITIVE_POSTED_BALANCE,
  UNRESOLVED_FINAL_CHARGES,
  FINANCE_INCOMPLETE
}
