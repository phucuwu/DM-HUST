package vn.edu.hust.dmhust.modules.application.application.intake;

import java.time.Instant;

/** How an intake reads to staff: a draft, published, or cancelled (001-07). */
public enum IntakeStatus {
  DRAFT,
  PUBLISHED,
  CANCELLED;

  public static IntakeStatus of(Instant publishedAt, Instant cancelledAt) {
    if (cancelledAt != null) {
      return CANCELLED;
    }
    return publishedAt != null ? PUBLISHED : DRAFT;
  }
}
