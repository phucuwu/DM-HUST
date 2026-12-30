package vn.edu.hust.dmhust.modules.notification.application.delivery;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends due email deliveries every minute ([DEC19] AR-6; S2-F17 T119). Concurrency across instances
 * relies on a short-lived database lease, {@code FOR UPDATE SKIP LOCKED}, and the row lease in
 * {@link ManageDeliveryHandler}, so global daily quota is enforced across workers while no database
 * connection or advisory lock is held across SMTP I/O. Each tick is bounded by {@code
 * dms.notification.delivery.max-batches-per-run} and {@code
 * dms.notification.delivery.max-run-duration}, and stops immediately when another worker holds the
 * lease, the daily quota is exhausted, mail is unconfigured, authentication fails, or the SMTP
 * circuit breaker opens.
 *
 * <p>Disabled with {@code dms.notification.polling.enabled=false}, as the feed pollers are; tests
 * call {@link ManageDeliveryHandler#deliverDue} or {@link ManageDeliveryHandler#deliverBatch}
 * directly.
 */
@Component
@ConditionalOnProperty(
    name = "dms.notification.polling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public final class DeliveryJobs {

  /** The most deliveries one claim takes. */
  public static final int BATCH = 50;

  private final ManageDeliveryHandler deliveries;
  private final int maxBatchesPerRun;
  private final Duration maxRunDuration;

  public DeliveryJobs(ManageDeliveryHandler deliveries) {
    this(deliveries, 20, Duration.ofMinutes(2));
  }

  @Autowired
  public DeliveryJobs(
      ManageDeliveryHandler deliveries,
      @Value("${dms.notification.delivery.max-batches-per-run:20}") int maxBatchesPerRun,
      @Value("${dms.notification.delivery.max-run-duration:PT2M}") Duration maxRunDuration) {
    if (maxBatchesPerRun < 1) {
      throw new IllegalArgumentException(
          "dms.notification.delivery.max-batches-per-run must be at least 1");
    }
    if (maxRunDuration.isNegative() || maxRunDuration.isZero()) {
      throw new IllegalArgumentException(
          "dms.notification.delivery.max-run-duration must be positive");
    }
    this.deliveries = deliveries;
    this.maxBatchesPerRun = maxBatchesPerRun;
    this.maxRunDuration = maxRunDuration;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01
  @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
  public void deliver() {
    long deadlineNanos = System.nanoTime() + maxRunDuration.toNanos();
    for (int batch = 0; batch < maxBatchesPerRun; batch++) {
      ManageDeliveryHandler.BatchResult result = deliveries.deliverBatch(BATCH);
      if (result.stopRun() || System.nanoTime() >= deadlineNanos) {
        return;
      }
    }
  }
}
