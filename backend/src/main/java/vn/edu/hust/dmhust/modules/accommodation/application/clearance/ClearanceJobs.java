package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import java.time.Duration;
import java.util.UUID;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Keeps clearances up to date with Finance, one instance at a time. On in {@code application.yml};
 * off without {@code dms.accommodation.clearance.enabled=true}: it needs Finance's readiness query,
 * and the application does not start with the jobs on and the query missing.
 *
 * <p>A run works through its backlog one short transaction at a time, until nothing is left, its
 * time is up or the application stops. It holds one scheduler thread and at most one connection.
 */
@Component
@ConditionalOnProperty(name = "dms.accommodation.clearance.enabled", havingValue = "true")
public class ClearanceJobs {

  private static final Logger LOG = LoggerFactory.getLogger(ClearanceJobs.class);

  /** The longest one poll goes on, so that a long backlog never holds the scheduler. */
  static final Duration POLL_TIME = Duration.ofMinutes(1);

  /** The longest one sweep goes on. */
  static final Duration SWEEP_TIME = Duration.ofMinutes(2);

  /** A sweep ends at this many failures: the fault is then hardly one student's. */
  static final int SWEEP_FAILURES = 100;

  private final ManageClearanceHandler clearances;
  private final SingleRunJobs jobs;
  private final LongSupplier nanoTime;
  private volatile boolean stopping;

  @Autowired
  public ClearanceJobs(ManageClearanceHandler clearances, SingleRunJobs jobs) {
    this(clearances, jobs, System::nanoTime);
  }

  ClearanceJobs(ManageClearanceHandler clearances, SingleRunJobs jobs, LongSupplier nanoTime) {
    this.clearances = clearances;
    this.jobs = jobs;
    this.nanoTime = nanoTime;
  }

  /** The scheduler waits for a running job, so a run ends after its current transaction. */
  @EventListener(ContextClosedEvent.class)
  void stop() {
    stopping = true;
  }

  /** Handles Finance's changes in order, each in its own transaction; stops at a failure. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-04 AC-S2-F14-006-07
  @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
  public void pollFinance() {
    long end = nanoTime.getAsLong() + POLL_TIME.toNanos();
    boolean[] more = {true};
    while (more[0] && goesOnUntil(end)) {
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
   * have been complete before the departure. One student's failure does not stop the others. The
   * list is read once, so a run evaluates a student at most once, also one who stays blocked.
   */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-03
  @Scheduled(fixedDelay = 600_000, initialDelay = 120_000)
  public void sweepPending() {
    long end = nanoTime.getAsLong() + SWEEP_TIME.toNanos();
    int failures = 0;
    for (UUID student : clearances.due()) {
      if (failures == SWEEP_FAILURES || !goesOnUntil(end)) {
        return;
      }
      try {
        if (!jobs.runOnce("accommodation.clearance.sweep", () -> clearances.evaluate(student))) {
          return; // Another instance is sweeping the same list.
        }
      } catch (RuntimeException failed) {
        failures++;
        LOG.error("Clearance evaluation failed; it is retried: {}", failed.getClass());
      }
    }
  }

  private boolean goesOnUntil(long end) {
    return !stopping && nanoTime.getAsLong() - end < 0;
  }
}
