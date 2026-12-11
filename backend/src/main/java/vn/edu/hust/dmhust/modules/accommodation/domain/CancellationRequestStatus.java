package vn.edu.hust.dmhust.modules.accommodation.domain;

/** The status of a student's pre-arrival cancellation request (data-model §3). */
public enum CancellationRequestStatus {
  PENDING,
  WITHDRAWN,
  APPROVED,
  REJECTED
}
