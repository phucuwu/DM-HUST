package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * A student's accommodation application (US-S2-F13-002 to 004). The revision starts at 1 and grows
 * with every change, so a command that carries an older revision is refused (contract r2 §3).
 */
public final class Application {

  public static final int WITHDRAWAL_REASON_MAX = 500;

  private final UUID id;
  private final String reference;
  private final UUID intakeId;
  private final UUID studentAccountId;
  private final boolean declarationAccepted;
  private final Instant submittedAt;
  private ApplicationState state;
  private ApplicationDetails details;
  private Instant applicationTime;
  private long revision;
  private Instant allocatedAt;
  private Instant withdrawnAt;
  private String withdrawalReason;

  private Application(
      UUID id,
      String reference,
      UUID intakeId,
      UUID studentAccountId,
      boolean declarationAccepted,
      Instant submittedAt,
      ApplicationState state,
      ApplicationDetails details,
      Instant applicationTime,
      long revision,
      Instant allocatedAt,
      Instant withdrawnAt,
      String withdrawalReason) {
    this.id = Objects.requireNonNull(id, "id");
    this.reference = Objects.requireNonNull(reference, "reference");
    this.intakeId = Objects.requireNonNull(intakeId, "intakeId");
    this.studentAccountId = Objects.requireNonNull(studentAccountId, "studentAccountId");
    this.declarationAccepted = declarationAccepted;
    this.submittedAt = Objects.requireNonNull(submittedAt, "submittedAt");
    this.state = Objects.requireNonNull(state, "state");
    this.details = Objects.requireNonNull(details, "details");
    this.applicationTime = Objects.requireNonNull(applicationTime, "applicationTime");
    this.revision = revision;
    this.allocatedAt = allocatedAt;
    this.withdrawnAt = withdrawnAt;
    this.withdrawalReason = withdrawalReason;
  }

  /** A new Submitted application; the declaration must be accepted (002-01). */
  // TRACE: US-S2-F13-002 AC-S2-F13-002-01
  public static Application submit(
      UUID id,
      String reference,
      UUID intakeId,
      UUID studentAccountId,
      ApplicationDetails details,
      boolean declarationAccepted,
      Instant now) {
    if (!declarationAccepted) {
      throw DomainException.validation(
          List.of(new ValidationError("declarationAccepted", "REQUIRED", "Must be accepted.")));
    }
    return new Application(
        id,
        reference,
        intakeId,
        studentAccountId,
        true,
        now,
        ApplicationState.of(ApplicationStatus.SUBMITTED),
        details,
        now,
        1,
        null,
        null,
        null);
  }

  /** A stored application. */
  public static Application restore(
      UUID id,
      String reference,
      UUID intakeId,
      UUID studentAccountId,
      boolean declarationAccepted,
      Instant submittedAt,
      ApplicationStatus status,
      ApplicationDetails details,
      Instant applicationTime,
      long revision,
      Instant allocatedAt,
      Instant withdrawnAt,
      String withdrawalReason) {
    return new Application(
        id,
        reference,
        intakeId,
        studentAccountId,
        declarationAccepted,
        submittedAt,
        new ApplicationState(status, allocatedAt != null),
        details,
        applicationTime,
        revision,
        allocatedAt,
        withdrawnAt,
        withdrawalReason);
  }

  /** Refuses a command based on an older revision than the stored one. */
  // TRACE: US-S2-F13-004 AC-S2-F13-004-01
  public void requireRevision(Long expected) {
    if (expected == null || expected != revision) {
      throw ApplicationError.APPLICATION_REVISION_CHANGED.exception();
    }
  }

  /**
   * A student edit: the latest edit time becomes the application time, the submission time stays,
   * and an Approved application goes back to review (004-01, 004-02).
   */
  // TRACE: US-S2-F13-004 AC-S2-F13-004-01 AC-S2-F13-004-02 AC-S2-F13-004-03
  public void edit(ApplicationDetails next, Instant now) {
    state = state.edit();
    details = Objects.requireNonNull(next, "next");
    applicationTime = now;
    revision++;
  }

  /**
   * The student changed the profile file in {@code slot}. An Approved, unallocated application that
   * claims its category goes back to review, with the change as its application time; any other
   * application stays as it is (005-04).
   *
   * @return whether the application changed
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-04
  public boolean returnToReview(String slot, Instant now) {
    if (!state.inQueue() || !details.claimSupportedBy(slot)) {
      return false;
    }
    edit(details, now);
    return true;
  }

  /** A withdrawal before allocation, with an optional reason (004-04). */
  // TRACE: US-S2-F13-004 AC-S2-F13-004-04 AC-S2-F13-004-05
  public void withdraw(String reason, Instant now) {
    String text = reason == null || reason.isBlank() ? null : reason.strip();
    if (text != null && text.length() > WITHDRAWAL_REASON_MAX) {
      throw DomainException.validation(
          List.of(new ValidationError("reason", "TOO_LONG", "At most 500 characters.")));
    }
    state = state.withdraw();
    withdrawnAt = now;
    withdrawalReason = text;
    revision++;
  }

  /**
   * A staff decision on a Submitted or UnderReview application. The revision grows, so a student
   * command based on the reviewed content is refused afterwards (005-07, 004-07).
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-07
  public void decide(ReviewResult result) {
    state = state.review(result);
    revision++;
  }

  /** An upheld appeal approves the Rejected application (008-04, 008-06 record part). */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-04
  public void applyUpheldAppeal() {
    state = state.upholdAppeal();
    revision++;
  }

  /**
   * Marks the application allocated by 2.05 (contract r2 §3). There is no way back: a cancelled
   * allocation does not return the application to the queue (006-07).
   */
  // TRACE: US-S2-F13-007 AC-S2-F13-007-01 AC-S2-F13-007-02
  // TRACE: US-S2-F13-006 AC-S2-F13-006-07
  public void claim(Instant now) {
    state = state.claim();
    allocatedAt = Objects.requireNonNull(now, "now");
    revision++;
  }

  public UUID id() {
    return id;
  }

  public String reference() {
    return reference;
  }

  public UUID intakeId() {
    return intakeId;
  }

  public UUID studentAccountId() {
    return studentAccountId;
  }

  public boolean declarationAccepted() {
    return declarationAccepted;
  }

  public Instant submittedAt() {
    return submittedAt;
  }

  public ApplicationStatus status() {
    return state.status();
  }

  public ApplicationDetails details() {
    return details;
  }

  public Instant applicationTime() {
    return applicationTime;
  }

  public long revision() {
    return revision;
  }

  public Instant allocatedAt() {
    return allocatedAt;
  }

  public Instant withdrawnAt() {
    return withdrawnAt;
  }

  public String withdrawalReason() {
    return withdrawalReason;
  }
}
