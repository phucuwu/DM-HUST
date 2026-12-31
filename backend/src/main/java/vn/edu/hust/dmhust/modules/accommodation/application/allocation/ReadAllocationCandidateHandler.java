package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import static vn.edu.hust.dmhust.modules.accommodation.application.allocation.ApplicationAllocations.held;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.AllocationCandidatesResult.Candidate;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * T-1 of http-api.md: 2.04's ranked queue, in its order, each candidate evaluated for one room. An
 * unlocked snapshot that helps staff choose; the allocation checks everything again under locks.
 */
@Service
public class ReadAllocationCandidateHandler {

  private final AccommodationActor actor;
  private final RoomDirectoryQuery directory;
  private final AccommodationScope scopes;
  private final RoomCapacityLock rooms;
  private final ApplicationAllocations applications;
  private final CandidateEvaluator evaluator;
  private final StudentLabels labels;
  private final Clock clock;

  public ReadAllocationCandidateHandler(
      AccommodationActor actor,
      RoomDirectoryQuery directory,
      AccommodationScope scopes,
      RoomCapacityLock rooms,
      ApplicationAllocations applications,
      CandidateEvaluator evaluator,
      StudentLabels labels,
      Clock clock) {
    this.actor = actor;
    this.directory = directory;
    this.scopes = scopes;
    this.rooms = rooms;
    this.applications = applications;
    this.evaluator = evaluator;
    this.labels = labels;
    this.clock = clock;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-02 AC-S2-F14-001-03
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public AllocationCandidatesResult candidates(UUID roomId, int page, int size) {
    UUID staff = actor.require(Operation.ROOM_ALLOCATE);
    RoomLabel room = directory.labels(Set.of(roomId)).get(roomId);
    if (room == null || !scopes.of(staff).includes(room.buildingId())) {
      throw DomainException.notFound();
    }
    Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
    RoomFacts facts =
        held(() -> rooms.read(Set.of(roomId), now, now.plus(1, ChronoUnit.DAYS)))
            .rooms()
            .get(roomId);
    if (facts == null || !CandidateEvaluator.allocatable(facts, now)) {
      throw AccommodationError.ROOM_NOT_ALLOCATABLE.exception();
    }
    List<RankedCandidate> queue = applications.queue(now);
    int from = (int) Math.min(queue.size(), (long) page * size);
    int to = Math.min(queue.size(), from + size);
    List<RankedCandidate> shown = queue.subList(from, to);
    List<Optional<SkipReason>> reasons = evaluator.evaluate(roomId, shown, now);
    return new AllocationCandidatesResult(
        room,
        now,
        first(roomId, queue, from, reasons, now),
        items(shown, reasons),
        page,
        size,
        queue.size());
  }

  /** The first candidate of the whole queue that qualifies; null when nobody does. */
  private UUID first(
      UUID roomId,
      List<RankedCandidate> queue,
      int from,
      List<Optional<SkipReason>> reasons,
      Instant now) {
    int searched = 0;
    if (from == 0) { // the page is the top of the queue, already evaluated
      for (int i = 0; i < reasons.size(); i++) {
        if (reasons.get(i).isEmpty()) {
          return queue.get(i).applicationId();
        }
      }
      searched = reasons.size();
    }
    return evaluator
        .firstQualifying(roomId, queue.subList(searched, queue.size()), now)
        .map(RankedCandidate::applicationId)
        .orElse(null);
  }

  private List<Candidate> items(List<RankedCandidate> queue, List<Optional<SkipReason>> reasons) {
    Map<UUID, StudentLabels.Label> names =
        labels.of(queue.stream().map(RankedCandidate::studentAccountId).distinct().toList());
    List<Candidate> items = new ArrayList<>(queue.size());
    for (int i = 0; i < queue.size(); i++) {
      RankedCandidate ranked = queue.get(i);
      items.add(
          new Candidate(
              ranked, StudentLabel.of(names.get(ranked.studentAccountId())), reasons.get(i)));
    }
    return items;
  }
}
