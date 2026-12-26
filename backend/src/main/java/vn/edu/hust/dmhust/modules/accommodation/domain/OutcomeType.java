package vn.edu.hust.dmhust.modules.accommodation.domain;

/** The outcomes of the feed (data-model §3, {@code assignment_outcome}); one per command. */
public enum OutcomeType {
  ALLOCATED,
  CANCELLATION_DECIDED,
  CANCELLED,
  CHECKED_IN,
  TRANSFERRED,
  CONTINUED,
  CHECKED_OUT,
  CORRECTED,
  REVERSED
}
