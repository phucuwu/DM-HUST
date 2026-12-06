package vn.edu.hust.dmhust.modules.notification.contract;

/**
 * A producer's outcomes for 2.08, pulled by cursor (S2-F17 contract N-01, N-02; record 01 L-8 of
 * 2.05). B (2.04) implements it: APPLICATION_APPROVED, APPLICATION_REJECTED, APPEAL_DECIDED (record
 * 11 X-1 of S2-F17).
 *
 * <p>Rules: a snapshot read that takes no lock; events written in the producer's command
 * transaction, none for a rolled-back command; gapless ascending positions; the producer never
 * waits for 2.08.
 */
public interface ApplicationOutcomeFeed {

  /** At most {@code limit} events with a position above {@code position}, ascending. */
  OutcomePage readAfter(long position, int limit);
}
