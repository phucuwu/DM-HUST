package vn.edu.hust.dmhust.modules.notification.contract;

/**
 * A producer's outcomes for 2.08, pulled by cursor (S2-F17 contract N-01, N-02; record 01 L-8 of
 * 2.05). D (2.05) implements it: ROOM_ALLOCATED, ROOM_TRANSFERRED, ASSIGNMENT_CANCELLED,
 * CANCELLATION_REQUEST_DECIDED; an approved cancellation request is one event (record 11 X-2).
 *
 * <p>Rules: a snapshot read that takes no lock; events written in the producer's command
 * transaction, none for a rolled-back command; positions ascending in commit order (S2-F14 record
 * 26 Q13-A-2); the producer never waits for 2.08. Implemented by {@code
 * accommodation.infrastructure.notification.AccommodationOutcomeFeedAdapter} (record 22 D-2).
 */
public interface AccommodationOutcomeFeed {

  /** At most {@code limit} events with a position above {@code position}, ascending. */
  OutcomePage readAfter(long position, int limit);
}
