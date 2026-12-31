package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The shared ranked queue, read without locks (contract r2 §2). */
public interface AllocationQueueReadRepository {

  /** Every candidate at {@code at}, best first. */
  List<QueueCandidateRow> candidates(Instant at);

  /** One candidate at {@code at}, with position 0; empty when the application is not queued. */
  Optional<QueueCandidateRow> candidate(Instant at, UUID applicationId);

  /** The candidates at {@code at} that rank above the given place in the order, best first. */
  List<QueueCandidateRow> candidatesAbove(
      Instant at, int score, Instant applicationTime, String reference);

  /** One page of the candidates at {@code at}, best first, with the queue size as total. */
  ReadSlice<QueueCandidateRow> candidates(Instant at, long offset, int size);
}
