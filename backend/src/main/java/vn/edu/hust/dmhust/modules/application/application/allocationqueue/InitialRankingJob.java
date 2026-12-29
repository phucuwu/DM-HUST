package vn.edu.hust.dmhust.modules.application.application.allocationqueue;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/** Records the first ranking of each intake (006-02), on one instance at a time. */
@Component
@ConditionalOnProperty(
    name = "dms.application.initial-ranking.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class InitialRankingJob {

  static final int BATCH = 20;

  private final ManageQueueCalculationHandler calculations;
  private final SingleRunJobs jobs;

  public InitialRankingJob(ManageQueueCalculationHandler calculations, SingleRunJobs jobs) {
    this.calculations = calculations;
    this.jobs = jobs;
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-02
  @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
  public void run() {
    jobs.runOnce("application.initial-ranking", () -> calculations.rankDue(BATCH));
  }
}
