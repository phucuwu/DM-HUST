package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * A formal appeal against one rejection (US-S2-F13-008; data-model.md, {@code application_appeal}).
 * It is decided once, by any Accommodation Staff member, and finally.
 */
public final class Appeal {

  public static final int REASON_MAX = 2000;
  public static final int NOTE_MAX = 1000;

  private final UUID id;
  private final UUID applicationId;
  private final UUID rejectionReviewId;
  private final String reason;
  private final Instant filedAt;
  private AppealStatus status;
  private String decisionNote;
  private UUID decidedBy;
  private Instant decidedAt;

  private Appeal(
      UUID id,
      UUID applicationId,
      UUID rejectionReviewId,
      String reason,
      Instant filedAt,
      AppealStatus status,
      String decisionNote,
      UUID decidedBy,
      Instant decidedAt) {
    this.id = Objects.requireNonNull(id, "id");
    this.applicationId = Objects.requireNonNull(applicationId, "applicationId");
    this.rejectionReviewId = Objects.requireNonNull(rejectionReviewId, "rejectionReviewId");
    this.reason = Objects.requireNonNull(reason, "reason");
    this.filedAt = Objects.requireNonNull(filedAt, "filedAt");
    this.status = Objects.requireNonNull(status, "status");
    this.decisionNote = decisionNote;
    this.decidedBy = decidedBy;
    this.decidedAt = decidedAt;
  }

  /**
   * A pending appeal against {@code rejection}, filed before its appeal period ends (008-01). The
   * application stays Rejected (008-03).
   */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-01 AC-S2-F13-008-03
  public static Appeal file(ReviewDecision rejection, String reason, Instant now) {
    if (rejection.result() != ReviewResult.REJECTED) {
      throw ApplicationError.APPLICATION_STATE_CONFLICT.exception();
    }
    String text = text(reason, "reason", REASON_MAX, true);
    if (!now.isBefore(rejection.appealOpenUntil())) {
      throw ApplicationError.APPEAL_WINDOW_CLOSED.exception();
    }
    return new Appeal(
        UUID.randomUUID(),
        rejection.applicationId(),
        rejection.id(),
        text,
        now,
        AppealStatus.PENDING,
        null,
        null,
        null);
  }

  public static Appeal restore(
      UUID id,
      UUID applicationId,
      UUID rejectionReviewId,
      String reason,
      Instant filedAt,
      AppealStatus status,
      String decisionNote,
      UUID decidedBy,
      Instant decidedAt) {
    return new Appeal(
        id,
        applicationId,
        rejectionReviewId,
        reason,
        filedAt,
        status,
        decisionNote,
        decidedBy,
        decidedAt);
  }

  /** Upholds the appeal; the note is optional (008-04). */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-04
  public void uphold(String note, UUID by, Instant now) {
    decide(AppealStatus.UPHELD, text(note, "decisionNote", NOTE_MAX, false), by, now);
  }

  /** Dismisses the appeal with a required note (008-04). */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-04
  public void dismiss(String note, UUID by, Instant now) {
    decide(AppealStatus.DISMISSED, text(note, "decisionNote", NOTE_MAX, true), by, now);
  }

  /** Throws {@code APPEAL_DECIDED} once the appeal has been decided (008-04). */
  public void requirePending() {
    if (status != AppealStatus.PENDING) {
      throw ApplicationError.APPEAL_DECIDED.exception();
    }
  }

  private void decide(AppealStatus next, String note, UUID by, Instant now) {
    requirePending();
    status = next;
    decisionNote = note;
    decidedBy = Objects.requireNonNull(by, "by");
    decidedAt = Objects.requireNonNull(now, "now");
  }

  private static String text(String value, String field, int max, boolean required) {
    if (value == null || value.isBlank()) {
      if (required) {
        throw DomainException.validation(
            List.of(new ValidationError(field, "REQUIRED", "Must not be blank.")));
      }
      return null;
    }
    String text = value.strip();
    if (text.length() > max) {
      throw DomainException.validation(
          List.of(new ValidationError(field, "TOO_LONG", "At most " + max + " characters.")));
    }
    return text;
  }

  public UUID id() {
    return id;
  }

  public UUID applicationId() {
    return applicationId;
  }

  public UUID rejectionReviewId() {
    return rejectionReviewId;
  }

  public String reason() {
    return reason;
  }

  public Instant filedAt() {
    return filedAt;
  }

  public AppealStatus status() {
    return status;
  }

  public String decisionNote() {
    return decisionNote;
  }

  public UUID decidedBy() {
    return decidedBy;
  }

  public Instant decidedAt() {
    return decidedAt;
  }
}
