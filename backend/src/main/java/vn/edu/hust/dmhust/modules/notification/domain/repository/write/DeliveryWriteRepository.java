package vn.edu.hust.dmhust.modules.notification.domain.repository.write;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.notification.domain.ClaimedDelivery;
import vn.edu.hust.dmhust.modules.notification.domain.DeliveryStatus;

/**
 * Writes of email deliveries (S2-F17 T118); participates in the caller's transaction. Each result
 * is recorded only on the row version the claim returned, and only while the row is {@code
 * PENDING}.
 */
public interface DeliveryWriteRepository {

  /**
   * Claims up to {@code limit} {@code PENDING} deliveries due at {@code now}, oldest due first,
   * skipping rows another run has locked ({@code FOR UPDATE SKIP LOCKED}), and leases them: their
   * {@code next_attempt_at} becomes {@code leaseUntil} and their version goes up by one.
   */
  List<ClaimedDelivery> claimDue(Instant now, Instant leaseUntil, int limit);

  /** {@code SENT} at {@code now}, with one more attempt. */
  boolean markSent(ClaimedDelivery delivery, Instant now);

  /** {@code SUPPRESSED}, with no attempt: never due again and never a failure entry. */
  boolean markSuppressed(ClaimedDelivery delivery, Instant now);

  /**
   * One more failed attempt of class {@code errorClass}: {@code PENDING} again at {@code
   * nextAttemptAt} when present, else {@code FAILED}.
   */
  boolean markFailed(
      ClaimedDelivery delivery, String errorClass, Optional<Instant> nextAttemptAt, Instant now);

  /** The number of deliveries sent in {@code [from, to)}, for the daily sending limit. */
  int sentBetween(Instant from, Instant to);

  /**
   * Locks the delivery ({@code FOR UPDATE}); a {@code FAILED} one becomes {@code PENDING}, due at
   * {@code now}, so the next delivery run makes one more attempt. Any other status is left as it
   * is.
   *
   * @return the status after the call; empty for a missing id
   */
  Optional<DeliveryStatus> requeueIfFailed(UUID deliveryId, Instant now);
}
