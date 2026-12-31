package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim.ClaimedApplication;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * 2.04's queue and claim (contracts C-01 and C-02), with their failures mapped to 2.05's own codes
 * (research R-14), so that a code renamed by 2.04 never changes 2.05's API. While a producer is
 * missing or its database is unreachable, the allocation is held (P-04).
 */
@Component
public class ApplicationAllocations {

  private static final Map<String, AccommodationError> CLAIM_REFUSALS =
      Map.of(
          "APPLICATION_REVISION_CHANGED", AccommodationError.APPLICATION_REVISION_CHANGED,
          "APPLICATION_NOT_APPROVED", AccommodationError.APPLICATION_NOT_APPROVED,
          "APPLICATION_ALREADY_ALLOCATED", AccommodationError.APPLICATION_ALREADY_ALLOCATED,
          "ALLOCATION_CLOSED", AccommodationError.ALLOCATION_CLOSED,
          "ACCOUNT_INACTIVE", AccommodationError.STUDENT_ACCOUNT_INACTIVE,
          "STUDENT_NOT_STUDYING", AccommodationError.STUDENT_NOT_STUDYING);

  private final ObjectProvider<AllocationQueue> queue;
  private final ObjectProvider<AllocationClaim> claim;

  public ApplicationAllocations(
      ObjectProvider<AllocationQueue> queue, ObjectProvider<AllocationClaim> claim) {
    this.queue = queue;
    this.claim = claim;
  }

  /**
   * The ranked queue at {@code at}, best candidate first; unlocked. {@code blocked} is not filled
   * in: {@link CandidateEvaluator} reads eligibility for the candidates that need it.
   */
  public List<RankedCandidate> queue(Instant at) {
    AllocationQueue source = available(queue);
    return held(() -> source.rankedOrder(at));
  }

  /** The application as a candidate at {@code at}; empty when it is not in the queue; unlocked. */
  public Optional<RankedCandidate> queued(Instant at, UUID applicationId) {
    AllocationQueue source = available(queue);
    return held(() -> source.queued(at, applicationId));
  }

  /** Who ranks above {@code candidate} at {@code at}, best first; unlocked. */
  public List<RankedCandidate> above(Instant at, RankedCandidate candidate) {
    AllocationQueue source = available(queue);
    return held(() -> source.rankedAbove(at, candidate));
  }

  /** Claims the application in the caller's transaction, or throws with a 2.05 code. */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-04 AC-S2-F14-001-05 AC-S2-F14-001-12
  public ClaimedApplication claim(UUID applicationId, long expectedRevision) {
    AllocationClaim source = available(claim);
    try {
      return held(() -> source.claim(applicationId, expectedRevision));
    } catch (DomainException refused) {
      if ("APPLICATION_NOT_FOUND".equals(refused.code())) {
        throw DomainException.notFound();
      }
      AccommodationError mapped = CLAIM_REFUSALS.get(refused.code());
      throw mapped == null ? refused : mapped.exception();
    }
  }

  private static <T> T available(ObjectProvider<T> producer) {
    T source = producer.getIfAvailable();
    if (source == null) {
      throw AccommodationError.ALLOCATION_HELD.exception();
    }
    return source;
  }

  /** Runs a read of another module; an unreachable or timed-out database holds the allocation. */
  static <T> T held(Supplier<T> producer) {
    try {
      return producer.get();
    } catch (DataAccessResourceFailureException | QueryTimeoutException unavailable) {
      throw AccommodationError.ALLOCATION_HELD.exception();
    }
  }
}
