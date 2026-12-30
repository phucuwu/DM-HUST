package vn.edu.hust.dmhust.modules.accommodation.application.billing;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyFactsReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyFactsReadRepository.Residence;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyFactsReadRepository.StayFact;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;

/**
 * Contract C-09: what billing reads about residency. It has no permission check of its own, joins
 * the caller's transaction and takes no lock.
 *
 * <p>Revisions are keyed by stay and coverage by student. The future is not known, so the facts and
 * the coverage end now at the latest; a caller that needs the whole period checks the coverage's
 * end. A student with complete coverage and no segment did not live here. An assignment without an
 * arrival belongs to no stay and is left out: it is never billed.
 */
@Service
public class ReadResidencyFactsHandler implements ResidencyFactsPort {

  private static final String HELD = "Allocated";
  private static final String RESIDENT = "CheckedIn";

  private final ResidencyFactsReadRepository stays;
  private final Clock clock;

  public ReadResidencyFactsHandler(ResidencyFactsReadRepository stays, Clock clock) {
    this.stays = stays;
    this.clock = clock;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-11 BR-RM-40
  @Override
  @Transactional(readOnly = true)
  public ResidencyFactsBatch readFacts(
      Set<UUID> studentIds,
      Instant from,
      Instant toExclusive,
      Map<UUID, String> expectedRevisions) {
    if (!from.isBefore(toExclusive)) {
      throw new IllegalArgumentException("from must be before toExclusive");
    }
    if (studentIds.isEmpty()) {
      return new ResidencyFactsBatch(List.of(), Map.of(), Map.of());
    }
    Instant now = clock.instant();
    Map<UUID, Set<SourceProblem>> problems = new HashMap<>();
    studentIds.forEach(id -> problems.put(id, EnumSet.noneOf(SourceProblem.class)));
    boolean future = !now.isAfter(from);
    if (future) {
      problems.values().forEach(p -> p.add(SourceProblem.MISSING));
    }
    Instant until = future || now.isAfter(toExclusive) ? toExclusive : now;

    List<ResidencySegment> segments = new ArrayList<>();
    Map<UUID, String> revisions = new HashMap<>();
    for (StayFact fact : stays.factsOf(studentIds, expectedRevisions.keySet(), from, until)) {
      Set<SourceProblem> found = problems.get(fact.studentAccountId());
      if (found == null) {
        continue; // An expected stay of a student who was not asked for: reported below.
      }
      String revision = Long.toString(fact.revision());
      revisions.put(fact.stayId(), revision);
      if (!revision.equals(expectedRevisions.getOrDefault(fact.stayId(), revision))) {
        found.add(SourceProblem.REVISION_MISMATCH);
      }
      if (!future && fact.residence() != null) {
        addSegments(segments, fact, from, until);
      }
    }
    Set<UUID> unknown = new HashSet<>(expectedRevisions.keySet());
    unknown.removeAll(revisions.keySet());
    if (!unknown.isEmpty()) {
      // Nothing says whose stay it was meant to be, so no student is reported as complete.
      problems.values().forEach(p -> p.add(SourceProblem.MISSING));
    }

    Map<UUID, Coverage> coverage = new HashMap<>();
    problems.forEach((id, p) -> coverage.put(id, new Coverage(p.isEmpty(), p, from, until)));
    return new ResidencyFactsBatch(segments, coverage, revisions);
  }

  /**
   * The bed held before the arrival, then the residence: an overstay lasts until its checkout. The
   * room roster ({@link ReadResidencyRosterHandler}) builds its segments the same way.
   */
  static void addSegments(
      List<ResidencySegment> segments, StayFact fact, Instant from, Instant until) {
    Residence r = fact.residence();
    add(segments, fact, HELD, r.effectiveStartAt(), r.checkedInAt(), from, until);
    add(segments, fact, RESIDENT, r.checkedInAt(), r.checkedOutAt(), from, until);
  }

  private static void add(
      List<ResidencySegment> segments,
      StayFact fact,
      String status,
      Instant start,
      Instant end,
      Instant from,
      Instant until) {
    Instant first = start.isBefore(from) ? from : start;
    Instant last = end == null || end.isAfter(until) ? until : end;
    if (first.isBefore(last)) {
      segments.add(
          new ResidencySegment(
              fact.studentAccountId(),
              fact.stayId(),
              fact.residence().roomId(),
              first,
              last,
              status,
              HELD.equals(status),
              fact.recordedAt(),
              Long.toString(fact.revision()),
              "ROOM_ASSIGNMENT:" + fact.residence().assignmentId()));
    }
  }
}
