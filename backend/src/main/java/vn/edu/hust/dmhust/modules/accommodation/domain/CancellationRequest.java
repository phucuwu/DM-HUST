package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * A student's reasoned request to cancel an allocated assignment before arrival (US-S2-F14-004,
 * data-model §3). At most one is PENDING per assignment; a Pending request keeps the reservation
 * unchanged. Rows are never deleted: a withdrawn request stays, with its time.
 */
public final class CancellationRequest {

  /** The longest reason, in Unicode code points (P-06). */
  public static final int MAX_REASON = 1000;

  private final UUID id;
  private final UUID assignmentId;
  private final String reason;
  private final CancellationRequestStatus status;
  private final Instant submittedAt;
  private final Instant withdrawnAt;
  private final Instant decidedAt;
  private final UUID decidedBy;
  private final String decisionReason;

  public CancellationRequest(
      UUID id,
      UUID assignmentId,
      String reason,
      CancellationRequestStatus status,
      Instant submittedAt,
      Instant withdrawnAt,
      Instant decidedAt,
      UUID decidedBy,
      String decisionReason) {
    this.id = Objects.requireNonNull(id, "id");
    this.assignmentId = Objects.requireNonNull(assignmentId, "assignmentId");
    this.reason = Objects.requireNonNull(reason, "reason");
    this.status = Objects.requireNonNull(status, "status");
    this.submittedAt = Objects.requireNonNull(submittedAt, "submittedAt");
    this.withdrawnAt = withdrawnAt;
    this.decidedAt = decidedAt;
    this.decidedBy = decidedBy;
    this.decisionReason = decisionReason;
  }

  /**
   * The reason, trimmed: nonblank and at most {@link #MAX_REASON} code points. Runs before any
   * lookup, so an invalid reason is refused with 400 whatever record it names (http-api.md §2).
   */
  public static String validReason(String raw) {
    String trimmed = raw == null ? "" : raw.strip();
    if (trimmed.isEmpty()) {
      throw invalidReason("REQUIRED", "Is required.");
    }
    if (trimmed.codePointCount(0, trimmed.length()) > MAX_REASON) {
      throw invalidReason("TOO_LONG", "Must be at most " + MAX_REASON + " characters.");
    }
    return trimmed;
  }

  /** A new PENDING request on {@code assignmentId}, submitted at {@code now}. */
  public static CancellationRequest submit(UUID id, UUID assignmentId, String reason, Instant now) {
    return new CancellationRequest(
        id,
        assignmentId,
        validReason(reason),
        CancellationRequestStatus.PENDING,
        now,
        null,
        null,
        null,
        null);
  }

  /** The request withdrawn at {@code now}; only a PENDING request can be withdrawn. */
  public CancellationRequest withdraw(Instant now) {
    if (status != CancellationRequestStatus.PENDING) {
      throw AccommodationError.CANCELLATION_REQUEST_STATE_CONFLICT.exception();
    }
    return new CancellationRequest(
        id,
        assignmentId,
        reason,
        CancellationRequestStatus.WITHDRAWN,
        submittedAt,
        Objects.requireNonNull(now, "now"),
        null,
        null,
        null);
  }

  /** The request decided at {@code now} by {@code reviewer}; the staff reason may be null. */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-04
  public CancellationRequest decide(
      boolean approved, UUID reviewer, String staffReason, Instant now) {
    if (status != CancellationRequestStatus.PENDING) {
      throw AccommodationError.CANCELLATION_REQUEST_STATE_CONFLICT.exception();
    }
    return new CancellationRequest(
        id,
        assignmentId,
        reason,
        approved ? CancellationRequestStatus.APPROVED : CancellationRequestStatus.REJECTED,
        submittedAt,
        null,
        Objects.requireNonNull(now, "now"),
        Objects.requireNonNull(reviewer, "reviewer"),
        staffReason);
  }

  /** An optional reason: absent or blank is null, anything else follows {@link #validReason}. */
  public static String optionalReason(String raw) {
    return raw == null || raw.isBlank() ? null : validReason(raw);
  }

  private static DomainException invalidReason(String code, String message) {
    return DomainException.validation(List.of(new ValidationError("reason", code, message)));
  }

  public UUID id() {
    return id;
  }

  public UUID assignmentId() {
    return assignmentId;
  }

  public String reason() {
    return reason;
  }

  public CancellationRequestStatus status() {
    return status;
  }

  public Instant submittedAt() {
    return submittedAt;
  }

  public Instant withdrawnAt() {
    return withdrawnAt;
  }

  public Instant decidedAt() {
    return decidedAt;
  }

  public UUID decidedBy() {
    return decidedBy;
  }

  public String decisionReason() {
    return decisionReason;
  }
}
