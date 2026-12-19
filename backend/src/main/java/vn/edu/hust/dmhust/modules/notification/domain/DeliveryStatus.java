package vn.edu.hust.dmhust.modules.notification.domain;

/**
 * The state of one channel delivery of a notice (S2-F17 data model §1.3 and §4). A {@code FAILED}
 * delivery is an entry of its owning team's failure queue; a {@code SUPPRESSED} one is never
 * attempted and is no failure (AC-S2-F17-005-05).
 */
// TRACE: US-S2-F17-005 AC-S2-F17-005-02 AC-S2-F17-005-05
public enum DeliveryStatus {
  PENDING,
  SENT,
  SUPPRESSED,
  FAILED
}
