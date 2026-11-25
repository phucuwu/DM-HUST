package vn.edu.hust.dmhust.modules.identity.contract;

/**
 * Account classification (BR-AUTH-58, 59; BQ-26). Immutable once set; self-registration always
 * gives {@link #STUDENT}.
 */
// TRACE: US-S1-F02-006 AC-S1-F02-006-01
public enum Classification {
  STUDENT,
  STAFF
}
