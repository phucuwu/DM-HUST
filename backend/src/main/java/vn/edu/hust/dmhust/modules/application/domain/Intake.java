package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * An application window and its fixed rules (US-S2-F13-001). A draft may change freely; publishing
 * checks it is complete and freezes it (001-01, 001-02). After publication the only change is a
 * cancellation before opening (001-07).
 */
public final class Intake {

  /** The fixed ranking rule of APP-Q02 (data-model.md {@code ranking_policy}). */
  public static final String RANKING_POLICY = "S2-APP-V1";

  /** Default review period after the closing date, in days (F13-BA-07). */
  public static final int DEFAULT_REVIEW_DAYS = 7;

  private final UUID id;
  private final String rankingPolicy;
  private IntakeDraft draft;
  private Instant publishedAt;
  private UUID publishedBy;
  private Instant cancelledAt;
  private UUID cancelledBy;

  private Intake(
      UUID id,
      IntakeDraft draft,
      String rankingPolicy,
      Instant publishedAt,
      UUID publishedBy,
      Instant cancelledAt,
      UUID cancelledBy) {
    this.id = Objects.requireNonNull(id, "id");
    this.draft = Objects.requireNonNull(draft, "draft");
    this.rankingPolicy = rankingPolicy;
    this.publishedAt = publishedAt;
    this.publishedBy = publishedBy;
    this.cancelledAt = cancelledAt;
    this.cancelledBy = cancelledBy;
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-01
  public static Intake create(UUID id, IntakeDraft draft) {
    draft.requireConsistent();
    return new Intake(id, draft, RANKING_POLICY, null, null, null, null);
  }

  /** A stored intake, as read back from the database. */
  public static Intake restore(
      UUID id,
      IntakeDraft draft,
      String rankingPolicy,
      Instant publishedAt,
      UUID publishedBy,
      Instant cancelledAt,
      UUID cancelledBy) {
    return new Intake(id, draft, rankingPolicy, publishedAt, publishedBy, cancelledAt, cancelledBy);
  }

  /**
   * Replaces the draft. A published intake refuses every change, even one that sets equal values
   * (001-02, 001-03: no command reopens or extends a window).
   *
   * @return whether any field changed
   */
  // TRACE: US-S2-F13-001 AC-S2-F13-001-02 AC-S2-F13-001-03
  public boolean edit(IntakeDraft next) {
    requireDraft();
    next.requireConsistent();
    if (next.equals(draft)) {
      return false;
    }
    draft = next;
    return true;
  }

  /**
   * Publishes a complete draft. A missing review deadline becomes 00:00 of the eighth day after the
   * closing date in {@code zone}, the end of the seventh day (001-05, F13-BA-17).
   */
  // TRACE: US-S2-F13-001 AC-S2-F13-001-01 AC-S2-F13-001-05
  public void publish(Instant now, UUID by, ZoneId zone) {
    requireDraft();
    List<String> missing = draft.missingForPublication();
    if (!missing.isEmpty()) {
      throw ApplicationError.INTAKE_INCOMPLETE.exception("Missing: " + String.join(", ", missing));
    }
    if (draft.reviewDeadline() == null) {
      draft = draft.withReviewDeadline(defaultReviewDeadline(draft.closesAt(), zone));
    }
    draft.requireConsistent();
    publishedAt = Objects.requireNonNull(now, "now");
    publishedBy = Objects.requireNonNull(by, "by");
  }

  /**
   * Cancels a published intake before it opens; cancelling it again changes nothing (001-07).
   *
   * @return whether the intake was cancelled now
   */
  // TRACE: US-S2-F13-001 AC-S2-F13-001-07
  public boolean cancel(Instant now, UUID by) {
    if (!isPublished()) {
      throw ApplicationError.INTAKE_NOT_PUBLISHED.exception();
    }
    if (isCancelled()) {
      return false;
    }
    if (!now.isBefore(draft.opensAt())) {
      throw ApplicationError.INTAKE_ALREADY_OPEN.exception();
    }
    cancelledAt = now;
    cancelledBy = Objects.requireNonNull(by, "by");
    return true;
  }

  /**
   * Whether submissions and student edits are accepted at {@code at}: published, not cancelled,
   * from the opening instant up to, but not including, the closing instant (001-03).
   */
  // TRACE: US-S2-F13-001 AC-S2-F13-001-03
  public boolean isOpenAt(Instant at) {
    return isPublished()
        && !isCancelled()
        && !at.isBefore(draft.opensAt())
        && at.isBefore(draft.closesAt());
  }

  /** A date given without a time ends at 00:00 of the next day in {@code zone} (001-05). */
  public static Instant endOfDay(LocalDate date, ZoneId zone) {
    return date.plusDays(1).atStartOfDay(zone).toInstant();
  }

  static Instant defaultReviewDeadline(Instant closesAt, ZoneId zone) {
    LocalDate closingDate = closesAt.atZone(zone).toLocalDate();
    return endOfDay(closingDate.plusDays(DEFAULT_REVIEW_DAYS), zone);
  }

  private void requireDraft() {
    if (isPublished()) {
      throw ApplicationError.INTAKE_PUBLISHED.exception();
    }
  }

  public boolean isPublished() {
    return publishedAt != null;
  }

  public boolean isCancelled() {
    return cancelledAt != null;
  }

  public UUID id() {
    return id;
  }

  public IntakeDraft draft() {
    return draft;
  }

  public String rankingPolicy() {
    return rankingPolicy;
  }

  public Instant publishedAt() {
    return publishedAt;
  }

  public UUID publishedBy() {
    return publishedBy;
  }

  public Instant cancelledAt() {
    return cancelledAt;
  }

  public UUID cancelledBy() {
    return cancelledBy;
  }
}
