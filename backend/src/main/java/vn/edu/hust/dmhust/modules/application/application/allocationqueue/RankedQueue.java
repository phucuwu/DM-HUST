package vn.edu.hust.dmhust.modules.application.application.allocationqueue;

import java.util.AbstractList;
import java.util.List;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.function.Function;
import vn.edu.hust.dmhust.modules.application.application.port.read.QueueCandidateRow;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;

/**
 * The ranked queue as an unmodifiable list. Who is in it and in which order is fixed when it is
 * made; {@code blocked} is read when a candidate is first used, for that one and those after it, in
 * growing parts. A caller that needs only the top of the queue so reads eligibility for the top
 * only, and a failure of that read reaches the caller where it uses the candidate. For one thread.
 */
final class RankedQueue extends AbstractList<RankedCandidate> implements RandomAccess {

  private static final int FIRST_PART = 50;

  private final List<QueueCandidateRow> rows;
  private final Function<List<QueueCandidateRow>, List<RankedCandidate>> withBlocked;
  private final RankedCandidate[] candidates;
  private final int largestPart;
  private int part = FIRST_PART;

  RankedQueue(
      List<QueueCandidateRow> rows,
      Function<List<QueueCandidateRow>, List<RankedCandidate>> withBlocked,
      int largestPart) {
    this.rows = rows;
    this.withBlocked = withBlocked;
    this.candidates = new RankedCandidate[rows.size()];
    this.largestPart = largestPart;
  }

  @Override
  public int size() {
    return candidates.length;
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01
  @Override
  public RankedCandidate get(int index) {
    Objects.checkIndex(index, candidates.length);
    if (candidates[index] == null) {
      read(index);
    }
    return candidates[index];
  }

  /** Reads one part from {@code from}, up to the next candidate that was read before. */
  private void read(int from) {
    int limit = Math.min(candidates.length, from + part);
    int to = from + 1;
    while (to < limit && candidates[to] == null) {
      to++;
    }
    List<RankedCandidate> read = withBlocked.apply(rows.subList(from, to));
    for (int i = from; i < to; i++) {
      candidates[i] = read.get(i - from);
    }
    part = Math.min(largestPart, part * 4);
  }
}
