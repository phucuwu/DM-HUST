package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.util.List;

/** The shared ranked queue, read without locks (contract r2 §2). */
public interface AllocationQueueReadRepository {

  /** Every candidate at {@code at}, best first. */
  List<QueueCandidateRow> candidates(Instant at);

  /** One page of the candidates at {@code at}, best first, with the queue size as total. */
  ReadSlice<QueueCandidateRow> candidates(Instant at, long offset, int size);
}
