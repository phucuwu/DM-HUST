package vn.edu.hust.dmhust.modules.notification.application.delivery;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/**
 * Sends due email deliveries every minute, one instance at a time ([DEC19] AR-6; S2-F17 T119).
 * Disabled with {@code dms.notification.polling.enabled=false}, as the feed pollers are; tests call
 * {@link ManageDeliveryHandler#deliverDue} directly.
 */
@Component
@ConditionalOnProperty(
    name = "dms.notification.polling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class DeliveryJobs {

  /** The most deliveries one claim takes. */
  public static final int BATCH = 50;

  private final ManageDeliveryHandler deliveries;
  private final SingleRunJobs jobs;

  public DeliveryJobs(ManageDeliveryHandler deliveries, SingleRunJobs jobs) {
    this.deliveries = deliveries;
    this.jobs = jobs;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01
  @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
  public void deliver() {
    jobs.runOnce(
        "notification.deliver",
        () -> {
          while (deliveries.deliverDue(BATCH) == BATCH) {
            // keep sending until no due delivery is left
          }
        });
  }
}
