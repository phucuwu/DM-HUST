package vn.edu.hust.dmhust.modules.notification.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;

/** Reads of the failure queues (S2-F17 T124); never an email address. */
public interface DeliveryReadRepository {

  /** The team's {@code FAILED} deliveries, newest failure first, delivery id as tie-breaker. */
  List<FailureRow> failures(OwningTeam team, long offset, int limit);

  /** The number of the team's {@code FAILED} deliveries. */
  long countFailures(OwningTeam team);

  /**
   * The delivery whatever its status, with its notice's team and source, for authorizing a retry;
   * empty for a missing id. {@code failedAt} is then the row's last update.
   */
  Optional<FailureRow> find(UUID deliveryId);
}
