package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.util.List;

/** One application with its revisions, reviews and latest appeal, for staff. */
public record StaffApplicationRow(
    ApplicationSummaryRow summary,
    String preferences,
    Instant withdrawnAt,
    String withdrawalReason,
    List<ApplicationRevisionRow> revisions,
    List<ApplicationReviewRow> reviews,
    AppealRow appeal) {

  public StaffApplicationRow {
    revisions = List.copyOf(revisions);
    reviews = List.copyOf(reviews);
  }
}
