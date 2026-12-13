package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillableNightPolicy;

/** Internal calculation over the two published snapshots. Wire it only with the real producers. */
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
    requireCoverage(studentIds, from, end, expectedStays, facts.coverage(), facts.revisions());
    var stays = new ArrayList<BillableNightPolicy.Stay>();
    for (var segment : facts.facts()) {
      if (!segment.studentId().equals(student))
        throw new IllegalStateException("Residency returned another student");
      boolean billable =
          switch (segment.status()) {
            case "CheckedIn" -> true;
            case "Allocated", "CheckedOut", "Cancelled" -> false;
            default -> throw new IllegalStateException("Unknown residency state");
          };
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
