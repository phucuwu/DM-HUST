package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillableNightPolicy;

/**
 * Internal calculation over the two published snapshots. Wire it only with the real producers.
 *
 * <p>Residency is read as C-09 is delivered ({@code ReadResidencyFactsHandler}, FC-5): coverage is
 * keyed by student, while the expected and returned revisions are keyed by stay, so one student can
 * have several stays in a month, each pinned by its own revision. Only {@code CheckedIn} segments
 * that do not hold a place are billable; an {@code Allocated} segment holds a place and is never
 * billed (a held-only month has no billable night). Any other status or combination refuses.
 *
 * <p>Fail closed: the student's coverage must be complete over the whole month, every expected stay
 * must come back with its expected revision and, once the caller pins stays, no other stay may
 * appear. Every segment must belong to the student and carry its stay's returned revision.
 */
public final class ReadMonthlyRentHandler {
  private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
  private final ResidencyFactsPort residency;
  private final EffectiveHousingFactsPort housing;
  private final BillableNightPolicy policy = new BillableNightPolicy(VIETNAM);

  public ReadMonthlyRentHandler(ResidencyFactsPort residency, EffectiveHousingFactsPort housing) {
    this.residency = Objects.requireNonNull(residency);
    this.housing = Objects.requireNonNull(housing);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14
  // TRACE: US-S2-F15-005 AC-S2-F15-005-03
  /**
   * The student's rent for the month.
   *
   * @param stayRevisions expected revision per stay id; empty reads the current stays unpinned
   * @param roomRevisions expected housing revision per room id
   */
  public BillableNightPolicy.Rent read(
      UUID student,
      YearMonth month,
      Map<UUID, String> stayRevisions,
      Map<UUID, String> roomRevisions) {
    var from = month.atDay(1).atStartOfDay(VIETNAM).toInstant();
    var end = month.plusMonths(1).atDay(1).atStartOfDay(VIETNAM).toInstant();
    var studentIds = Set.of(student);
    var expectedStays = Map.copyOf(stayRevisions);
    var expectedRooms = Map.copyOf(roomRevisions);
    var facts = residency.readFacts(studentIds, from, end, expectedStays);
    requireResidency(student, from, end, expectedStays, facts);
    var stays = new ArrayList<BillableNightPolicy.Stay>();
    for (var segment : facts.facts()) {
      boolean billable = billable(segment);
      stays.add(
          new BillableNightPolicy.Stay(
              student, segment.roomId(), segment.from(), segment.toExclusive(), billable));
    }
    var nights = policy.nights(month, stays);
    var rooms = new HashSet<UUID>();
    for (var night : nights) rooms.add(night.roomId());
    if (!rooms.containsAll(expectedRooms.keySet()))
      throw new IllegalStateException("Housing scope changed");
    if (rooms.isEmpty()) return policy.rent(month, List.of());
    var ids = Set.copyOf(rooms);
    var prices = housing.readFacts(ids, from, end, expectedRooms);
    requireCoverage(ids, from, end, expectedRooms, prices.coverage(), prices.revisions());
    var byRoom = new HashMap<UUID, NavigableMap<Instant, RentSegment>>();
    for (var rate : prices.segments()) {
      if (!ids.contains(rate.roomId()))
        throw new IllegalStateException("Housing returned another room");
      var timeline = byRoom.computeIfAbsent(rate.roomId(), ignored -> new TreeMap<>());
      if (timeline.put(rate.from(), rate) != null)
        throw new IllegalStateException("Duplicate effective housing rate");
    }
    for (var timeline : byRoom.values()) {
      Instant previousEnd = null;
      for (var segment : timeline.values()) {
        if (previousEnd != null && segment.from().isBefore(previousEnd))
          throw new IllegalStateException("Overlapping housing rates");
        previousEnd = segment.toExclusive();
      }
    }
    var segments = new ArrayList<BillableNightPolicy.RentSegment>();
    RentSegment previous = null;
    LocalDate last = null;
    for (var night : nights) {
      Instant midnight = night.day().plusDays(1).atStartOfDay(VIETNAM).toInstant();
      var timeline = byRoom.get(night.roomId());
      var entry = timeline == null ? null : timeline.lowerEntry(midnight);
      if (entry == null || entry.getValue().toExclusive().isBefore(midnight))
        throw new IllegalStateException("Missing rent at billed night");
      var rate = entry.getValue();
      if (rate.equals(previous) && night.day().equals(last.plusDays(1))) {
        var current = segments.removeLast();
        segments.add(
            new BillableNightPolicy.RentSegment(
                current.from(), rate.monthlyRentVnd(), current.nights() + 1));
      } else {
        segments.add(new BillableNightPolicy.RentSegment(night.day(), rate.monthlyRentVnd(), 1));
      }
      previous = rate;
      last = night.day();
    }
    return policy.rent(month, segments);
  }

  /**
   * C-09's keys: coverage by student, revisions by stay. Refuses unless the student is covered over
   * the whole month, every expected stay has its expected revision, a pinned read sees no other
   * stay, and every segment is the student's and carries its stay's returned revision.
   */
  private static void requireResidency(
      UUID student,
      Instant from,
      Instant end,
      Map<UUID, String> expected,
      ResidencyFactsBatch facts) {
    var revisions = facts.revisions();
    if (!facts.coverage().keySet().equals(Set.of(student))
        || !revisions.keySet().containsAll(expected.keySet())
        || (!expected.isEmpty() && !revisions.keySet().equals(expected.keySet())))
      throw new IllegalStateException("Incomplete source coverage or changed scope");
    var slice = facts.coverage().get(student);
    if (!slice.complete() || slice.from().isAfter(from) || slice.toExclusive().isBefore(end))
      throw new IllegalStateException("Incomplete or stale effective facts");
    for (var stay : revisions.entrySet()) {
      String revision = stay.getValue();
      if (revision == null
          || revision.isBlank()
          || (expected.containsKey(stay.getKey()) && !revision.equals(expected.get(stay.getKey()))))
        throw new IllegalStateException("Incomplete or stale effective facts");
    }
    for (var segment : facts.facts()) {
      if (!segment.studentId().equals(student))
        throw new IllegalStateException("Residency returned another student");
      if (!segment.revision().equals(revisions.get(segment.stayId())))
        throw new IllegalStateException("Residency segment of an unknown or changed stay");
    }
  }

  /** {@code CheckedIn} without a held place is billed; a held {@code Allocated} place never is. */
  private static boolean billable(ResidencySegment segment) {
    if ("CheckedIn".equals(segment.status()) && !segment.heldPlace()) return true;
    if ("Allocated".equals(segment.status()) && segment.heldPlace()) return false;
    throw new IllegalStateException("Unknown residency state");
  }

  private static void requireCoverage(
      Set<UUID> ids,
      Instant from,
      Instant end,
      Map<UUID, String> expected,
      Map<UUID, Coverage> coverage,
      Map<UUID, String> revisions) {
    if (!ids.containsAll(expected.keySet())
        || !ids.equals(coverage.keySet())
        || !ids.equals(revisions.keySet()))
      throw new IllegalStateException("Incomplete source coverage or changed scope");
    for (var id : ids) {
      var slice = coverage.get(id);
      String revision = revisions.get(id);
      if (!slice.complete()
          || slice.from().isAfter(from)
          || slice.toExclusive().isBefore(end)
          || revision.isBlank()
          || (expected.containsKey(id) && !revision.equals(expected.get(id))))
        throw new IllegalStateException("Incomplete or stale effective facts");
    }
  }
}
