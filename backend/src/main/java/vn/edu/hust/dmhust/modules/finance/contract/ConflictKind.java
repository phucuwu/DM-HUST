package vn.edu.hust.dmhust.modules.finance.contract;

/** What generated attribution blocks a housing change ({@link ObligationConflict}). */
public enum ConflictKind {
  /** An issued invoice line, paid or unpaid; a reopened invoice keeps its lines. */
  ISSUED_INVOICE,
  /** A NO_CHARGE month the change could turn positive (record 29 G-5: block). */
  NO_CHARGE_RESULT
}
