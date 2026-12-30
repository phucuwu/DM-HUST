package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import java.time.Instant;

/** How far this module has handled a Finance feed ({@code finance_feed_checkpoint}). */
public interface FinanceFeedCheckpointWriteRepository {

  /** The last handled position; 0 before the first event. */
  long position(String feed);

  /** Moves the position forward in the caller's transaction; it never moves back. */
  void advance(String feed, long position, Instant now);
}
