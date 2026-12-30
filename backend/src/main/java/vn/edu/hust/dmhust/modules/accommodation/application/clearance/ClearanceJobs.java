package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Keeps clearances up to date with Finance, one instance at a time. On with {@code
 * dms.accommodation.clearance.enabled=true}, the default of {@code application.yml} since T139
 * proved the S5 tests on Finance's real readiness query (record 31). The handler needs that query
 * bean, so the application does not start without it.
 */
@Component
@ConditionalOnProperty(name = "dms.accommodation.clearance.enabled", havingValue = "true")
public class ClearanceJobs {

  private static final Logger LOG = LoggerFactory.getLogger(ClearanceJobs.class);

  /** The most events one run handles, so that a long backlog never holds the scheduler. */
  static final int BATCH = 200;

  private final ManageClearanceHandler clearances;
  private final SingleRunJobs jobs;

  public ClearanceJobs(ManageClearanceHandler clearances, SingleRunJobs jobs) {
    this.clearances = clearances;
    this.jobs = jobs;
  }

  /** Handles Finance's changes in order, each in its own transaction; stops at a failure. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-04 AC-S2-F14-006-07
  @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
  public void pollFinance() {
    boolean[] more = {true};
    for (int i = 0; i < BATCH && more[0]; i++) {
      more[0] = false;
      try {
        jobs.runOnce("accommodation.clearance.poll", () -> more[0] = clearances.handleNextChange());
      } catch (RuntimeException failed) {
        more[0] = false;
        LOG.error("Clearance poll failed; the event is read again: {}", failed.getClass());
      }
    }
  }

  /**
   * Evaluates PENDING clearances that no finance event has touched lately: the finance results may
   * have been complete before the departure. One student's failure does not stop the others.
   */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-03
  @Scheduled(fixedDelay = 600_000, initialDelay = 120_000)
  public void sweepPending() {
    for (UUID student : clearances.due()) {
      try {
        jobs.runOnce("accommodation.clearance.sweep", () -> clearances.evaluate(student));
      } catch (RuntimeException failed) {
        LOG.error("Clearance evaluation failed; it is retried: {}", failed.getClass());
      }
    }
  }
}
