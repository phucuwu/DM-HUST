package vn.edu.hust.dmhust.modules.accommodation.domain;

/**
 * What still blocks a clearance, as Finance reports it ([DEC3] BA-9). Staff see these categories
 * and never an amount, an invoice or a payment.
 */
public enum ClearanceBlock {
  POSITIVE_POSTED_BALANCE,
  UNRESOLVED_FINAL_CHARGES,
  FINANCE_INCOMPLETE
}
