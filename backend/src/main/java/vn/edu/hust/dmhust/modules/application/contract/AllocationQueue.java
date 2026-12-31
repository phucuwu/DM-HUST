package vn.edu.hust.dmhust.modules.application.contract;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The shared ranked queue that 2.05 allocates from: contract {@code
 * specs/013-s2-applications/contracts/allocation-queue.md} r2 §2.
 *
 * <p>The read takes no lock. Callers must not rely on it for correctness: {@link AllocationClaim}
 * rechecks everything under lock.
 */
public interface AllocationQueue {

  /**
   * The ranked queue at {@code at}, best candidate first: score descending, then application time
   * ascending, then reference ascending. Blocked candidates keep their position.
   */
  List<RankedCandidate> rankedCandidates(Instant at);

  /**
   * One candidate in the queue.
   *
   * @param stayStart first day of the stay, inclusive
   * @param stayEnd last day of the stay, inclusive
   * @param preferences advisory free text, may be {@code null}
   * @param score priority score, 0 to 2
   * @param position 1-based position within the returned list
   * @param allocationClosesAt the allocation cutoff of the candidate's own intake
   * @param blocked why a claim for this candidate would be refused now, from an unlocked snapshot
   */
  record RankedCandidate(
      UUID applicationId,
      long revision,
      String reference,
      UUID studentAccountId,
      UUID intakeId,
      LocalDate stayStart,
      LocalDate stayEnd,
      String preferences,
      int score,
      Instant applicationTime,
      int position,
      Instant allocationClosesAt,
      Optional<BlockReason> blocked) {}

  /** Why a listed candidate cannot be claimed now. */
  enum BlockReason {
    NOT_STUDYING,
    ACCOUNT_INACTIVE
  }
}
