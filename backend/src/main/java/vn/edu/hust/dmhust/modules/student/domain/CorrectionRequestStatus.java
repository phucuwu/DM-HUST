package vn.edu.hust.dmhust.modules.student.domain;

/**
 * The states of a correction request (data-model.md): OPEN, then APPROVED or REJECTED, never back.
 */
// TRACE: US-S1-F03-008 AC-S1-F03-008-06 AC-S1-F03-008-08 AC-S1-F03-008-10
public enum CorrectionRequestStatus {
  OPEN,
  APPROVED,
  REJECTED;

  /** Whether a request in this state may move to {@code next}. */
  public boolean mayBecome(CorrectionRequestStatus next) {
    return this == OPEN && next != OPEN;
  }
}
