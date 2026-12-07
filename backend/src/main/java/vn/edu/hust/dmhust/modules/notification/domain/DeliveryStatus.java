package vn.edu.hust.dmhust.modules.notification.domain;

/** The state of one channel delivery of a notice (S2-F17 data model §1.3, §4). */
public enum DeliveryStatus {
  PENDING,
  SENT,
  SUPPRESSED,
  FAILED
}
