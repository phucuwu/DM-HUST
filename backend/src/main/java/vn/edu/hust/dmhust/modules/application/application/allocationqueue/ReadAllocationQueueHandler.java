package vn.edu.hust.dmhust.modules.application.application.allocationqueue;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.port.read.AllocationQueueReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.QueueCandidateRow;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;

/**
 * The shared ranked queue (US-S2-F13-006, contract r2 §2): for 2.05 through {@link
 * AllocationQueue}, and for Accommodation Staff as a page. The order comes from the database query
 * and nobody can change it (006-04). Blocked candidates keep their position; {@code blocked} is an
 * unlocked eligibility snapshot.
 */
@Service
@Transactional(readOnly = true)
public class ReadAllocationQueueHandler implements AllocationQueue {

  private static final int ELIGIBILITY_BATCH = 1000;

  private final AllocationQueueReadRepository repository;
  private final StudentEligibility eligibility;
  private final ApplicationActor actor;
  private final Clock clock;

  public ReadAllocationQueueHandler(
      AllocationQueueReadRepository repository,
      StudentEligibility eligibility,
      ApplicationActor actor,
      Clock clock) {
    this.repository = repository;
    this.eligibility = eligibility;
    this.actor = actor;
    this.clock = clock;
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-02 AC-S2-F13-006-03 AC-S2-F13-006-06
  @Override
  public List<RankedCandidate> rankedCandidates(Instant at) {
    return withBlocked(repository.candidates(at));
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-02 AC-S2-F13-006-03 AC-S2-F13-006-06
  @Override
  public List<RankedCandidate> rankedOrder(Instant at) {
    return unchecked(repository.candidates(at));
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-02 AC-S2-F13-006-03 AC-S2-F13-006-06
  @Override
  public Optional<RankedCandidate> queued(Instant at, UUID applicationId) {
    return repository.candidate(at, applicationId).map(r -> candidate(r, Optional.empty()));
  }

  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-02 AC-S2-F13-006-03 AC-S2-F13-006-06
  @Override
  public List<RankedCandidate> rankedAbove(Instant at, RankedCandidate c) {
    return unchecked(repository.candidatesAbove(at, c.score(), c.applicationTime(), c.reference()));
  }

  private static List<RankedCandidate> unchecked(List<QueueCandidateRow> rows) {
    return rows.stream().map(r -> candidate(r, Optional.empty())).toList();
  }

  /** One page of the queue now, for staff with {@code ACCOMMODATION_APPLICATION_REVIEW}. */
  // TRACE: US-S2-F13-006 AC-S2-F13-006-01 AC-S2-F13-006-04
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  public Page<RankedCandidate> page(Pageable page) {
    actor.require(Operation.ACCOMMODATION_APPLICATION_REVIEW);
    var slice = repository.candidates(clock.instant(), page.getOffset(), page.getPageSize());
    return new PageImpl<>(withBlocked(slice.items()), page, slice.total());
  }

  private List<RankedCandidate> withBlocked(List<QueueCandidateRow> rows) {
    Map<UUID, StudentEligibility.Facts> facts = new HashMap<>();
    List<UUID> students =
        rows.stream().map(QueueCandidateRow::studentAccountId).distinct().toList();
    for (int from = 0; from < students.size(); from += ELIGIBILITY_BATCH) {
      int to = Math.min(students.size(), from + ELIGIBILITY_BATCH);
      facts.putAll(eligibility.readAll(students.subList(from, to)));
    }
    List<RankedCandidate> out = new ArrayList<>(rows.size());
    for (QueueCandidateRow r : rows) {
      out.add(candidate(r, blocked(facts.get(r.studentAccountId()))));
    }
    return out;
  }

  private static RankedCandidate candidate(QueueCandidateRow r, Optional<BlockReason> blocked) {
    return new RankedCandidate(
        r.applicationId(),
        r.revision(),
        r.reference(),
        r.studentAccountId(),
        r.intakeId(),
        r.stayStart(),
        r.stayEnd(),
        r.preferences(),
        r.score(),
        r.applicationTime(),
        r.position(),
        r.allocationClosesAt(),
        blocked);
  }

  /** The claim's order: an Inactive account before enrollment (contract r2 §3). */
  private static Optional<BlockReason> blocked(StudentEligibility.Facts facts) {
    if (facts == null || !facts.accountActive()) {
      return Optional.of(BlockReason.ACCOUNT_INACTIVE);
    }
    if (facts.enrollment().filter(e -> e == StudentEligibility.Enrollment.STUDYING).isEmpty()) {
      return Optional.of(BlockReason.NOT_STUDYING);
    }
    return Optional.empty();
  }
}
