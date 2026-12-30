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

  /** Outcome of a claimed delivery to record in a batch write. */
  record OutcomeUpdate(
      ClaimedDelivery delivery,
      Kind kind,
      String errorClass,
      Optional<Instant> nextAttemptAt,
      Instant now) {

    /** The transition to apply to the claimed row. */
    public enum Kind {
      SENT,
      SUPPRESSED,
      FAILED,
      RELEASED
    }

    public static OutcomeUpdate sent(ClaimedDelivery delivery, Instant now) {
      return new OutcomeUpdate(delivery, Kind.SENT, null, Optional.empty(), now);
    }

    public static OutcomeUpdate suppressed(ClaimedDelivery delivery, Instant now) {
      return new OutcomeUpdate(delivery, Kind.SUPPRESSED, null, Optional.empty(), now);
    }

    public static OutcomeUpdate failed(
        ClaimedDelivery delivery, String errorClass, Optional<Instant> nextAttemptAt, Instant now) {
      return new OutcomeUpdate(delivery, Kind.FAILED, errorClass, nextAttemptAt, now);
    }

    public static OutcomeUpdate released(
        ClaimedDelivery delivery, Instant nextAttemptAt, Instant now) {
      return new OutcomeUpdate(delivery, Kind.RELEASED, null, Optional.of(nextAttemptAt), now);
    }
  }

  /**
   * Records all {@code outcomes} in the caller's transaction, guarded by each row's claimed
   * version. Returns the IDs of deliveries that had already been reclaimed or moved out of {@code
   * PENDING}.
   */
  List<UUID> recordOutcomes(List<OutcomeUpdate> outcomes);

  /**
   * Acquires a short-lived database lease for {@code jobKey} until {@code leaseUntil}, or takes
   * over an expired lease whose {@code lease_until <= now}.
   *
   * @return {@code true} if {@code ownerToken} now holds the lease
   */
  boolean acquireJobLease(String jobKey, UUID ownerToken, Instant now, Instant leaseUntil);

  /** Releases the lease for {@code jobKey} only if {@code ownerToken} still owns it. */
  void releaseJobLease(String jobKey, UUID ownerToken);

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
