package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** A finance change after a clearance became FINAL, for staff to review ([DEC2] BA-4). */
public record ClearanceReviewItem(
    UUID id,
    UUID clearanceId,
    Instant raisedAt,
    UUID financeEventId,
    List<ClearanceBlock> blocks,
    Instant resolvedAt,
    UUID resolvedBy,
    String note) {

  public static final int MAX_NOTE = 1000;

  public ClearanceReviewItem {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(clearanceId, "clearanceId");
    Objects.requireNonNull(raisedAt, "raisedAt");
    Objects.requireNonNull(financeEventId, "financeEventId");
    blocks = List.copyOf(blocks);
    if (blocks.isEmpty()) {
      throw new IllegalArgumentException("A review item needs a blocking category");
    }
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-07
  public static ClearanceReviewItem raised(
      UUID id, UUID clearanceId, UUID financeEventId, ClearanceEvaluation result) {
    return new ClearanceReviewItem(
        id, clearanceId, result.evaluatedAt(), financeEventId, result.blocks(), null, null, null);
  }

  /** The item reviewed by staff; refused when it already was. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-08
  public ClearanceReviewItem resolve(UUID staff, String validNote, Instant now) {
    if (resolvedAt != null) {
      throw AccommodationError.CLEARANCE_REVIEW_ITEM_RESOLVED.exception();
    }
    return new ClearanceReviewItem(
        id,
        clearanceId,
        raisedAt,
        financeEventId,
        blocks,
        Objects.requireNonNull(now, "now"),
        Objects.requireNonNull(staff, "staff"),
        validNote);
  }

  /** The optional note, trimmed: absent or blank is null, else at most 1000 code points. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-08
  public static String validNote(String raw) {
    String trimmed = raw == null ? "" : raw.strip();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (trimmed.codePointCount(0, trimmed.length()) > MAX_NOTE) {
      throw DomainException.validation(
          List.of(
              new ValidationError(
                  "note", "TOO_LONG", "Must be at most " + MAX_NOTE + " characters.")));
    }
    return trimmed;
  }
}
