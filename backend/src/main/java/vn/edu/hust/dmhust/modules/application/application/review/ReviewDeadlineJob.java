package vn.edu.hust.dmhust.modules.application.application.review;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Rejects applications left unreviewed at their intake's review deadline (005-08), in batches that
 * each commit on their own, on one instance at a time.
 */
@Component
@ConditionalOnProperty(
    name = "dms.application.review-deadline.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class ReviewDeadlineJob {

  static final int BATCH = 100;

  private final ManageReviewHandler reviews;
  private final SingleRunJobs jobs;

  public ReviewDeadlineJob(ManageReviewHandler reviews, SingleRunJobs jobs) {
    this.reviews = reviews;
    this.jobs = jobs;
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
  public void run() {
    int[] done = {BATCH};
    while (done[0] == BATCH) {
      done[0] = 0;
      if (!jobs.runOnce(
          "application.review-deadline", () -> done[0] = reviews.rejectOverdue(BATCH))) {
        return;
      }
    }
  }
}
