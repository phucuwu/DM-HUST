package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.*;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.BillableNightPolicy;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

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
  private static final ZoneId VIETNAM = BusinessCalendar.defaultZone();
  private final ResidencyFactsPort residency;
  private final EffectiveHousingFactsPort housing;
  private final BillableNightPolicy policy = new BillableNightPolicy(VIETNAM);

  /**
   * A source that cannot give the whole month: incomplete or stale coverage, a changed pinned
   * scope, an unknown residency state or a billed night without a rent. It is still an {@link
   * IllegalStateException}, so {@link #read} refuses as before; an admitting caller records the
   * problems as an incomplete basis instead of a charge (never a zero).
   */
  public static final class SourceUnavailable extends IllegalStateException {
    private static final long serialVersionUID = 1L;
    private final transient Set<Coverage.SourceProblem> problems;

    SourceUnavailable(String message, Set<Coverage.SourceProblem> problems) {
      super(message);
      var copy = EnumSet.noneOf(Coverage.SourceProblem.class);
      copy.addAll(problems);
      if (copy.isEmpty()) copy.add(Coverage.SourceProblem.INCONSISTENT);
      this.problems = Collections.unmodifiableSet(copy);
    }

    SourceUnavailable(String message, Coverage.SourceProblem problem) {
      this(message, Set.of(problem));
    }

    public Set<Coverage.SourceProblem> problems() {
      return problems;
    }
  }

  /**
   * One rent line: consecutive billed nights at one effective housing rate.
   *
   * @param segment the nights and monthly rate, as {@link BillableNightPolicy#rent} prices them
   * @param rate the housing fact the nights are priced at (room, room type, revision, source rows)
   * @param lastNight the last billed night of the line
   * @param stays the residency stays whose nights the line bills
   * @param amount the line's whole VND after the policy's rounding and apportionment
   */
  public record PricedNights(
      BillableNightPolicy.RentSegment segment,
      RentSegment rate,
      LocalDate lastNight,
      Set<UUID> stays,
      java.math.BigInteger amount) {
    public PricedNights {
      Objects.requireNonNull(segment);
      Objects.requireNonNull(rate);
      Objects.requireNonNull(lastNight);
      stays = Set.copyOf(stays);
      Objects.requireNonNull(amount);
    }
  }

  /**
   * The month's rent with the facts it rests on.
   *
   * @param residency C-09's answer for the student
   * @param housing FC-6's answer for the billed rooms; empty without a billed night
   * @param lines the rent lines in ascending first night
   * @param rent the rounded total and its line amounts
   */
  public record Detail(
      ResidencyFactsBatch residency,
      HousingFactsBatch housing,
      List<PricedNights> lines,
      BillableNightPolicy.Rent rent) {
    public Detail {
      Objects.requireNonNull(residency);
      Objects.requireNonNull(housing);
      lines = List.copyOf(lines);
      Objects.requireNonNull(rent);
    }
  }

  public ReadMonthlyRentHandler(ResidencyFactsPort residency, EffectiveHousingFactsPort housing) {
    this.residency = Objects.requireNonNull(residency);
    this.housing = Objects.requireNonNull(housing);
  }

  /** One month's rent of students whose sources were read together. */
  @FunctionalInterface
  public interface Month {
    /**
     * As {@link ReadMonthlyRentHandler#detail} without expected revisions.
     *
     * @throws SourceUnavailable when a source cannot give this student's whole month
     */
    Detail detail(UUID student);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14
  /**
   * {@link #detail} for each of these students, over one residency answer and one housing answer.
   * Each student gets the part of them that reading the student alone would give. The caller holds
   * the students' billing guards, so their residency cannot change between the reads.
   */
  public Month forStudents(Set<UUID> students, YearMonth month) {
    var from = month.atDay(1).atStartOfDay(VIETNAM).toInstant();
    var end = month.plusMonths(1).atDay(1).atStartOfDay(VIETNAM).toInstant();
    var facts = residency.readFacts(Set.copyOf(students), from, end, Map.of());
    var rooms = new HashSet<UUID>();
    var located = new HashSet<UUID>();
    for (var segment : facts.facts()) {
      located.add(segment.stayId());
      if (!segment.heldPlace()) rooms.add(segment.roomId());
    }
    ResidencyFactsPort ofStudent = residency;
    // A stay that began and ended at one instant has a revision but no segment, so this answer does
    // not say whose it is. It is part of its student's basis: each student is then read alone.
    if (located.equals(facts.revisions().keySet()))
      ofStudent =
          (ids, a, b, expected) -> {
            var own = facts.facts().stream().filter(s -> ids.contains(s.studentId())).toList();
            var stays = new HashSet<UUID>();
            for (var segment : own) stays.add(segment.stayId());
            return new ResidencyFactsBatch(
                own, only(facts.coverage(), ids), only(facts.revisions(), stays));
          };
    var prices =
        rooms.isEmpty()
            ? new HousingFactsBatch(List.of(), Map.of(), Map.of())
            : housing.readFacts(Set.copyOf(rooms), from, end, Map.of());
    EffectiveHousingFactsPort ofRooms =
        (ids, a, b, expected) ->
            new HousingFactsBatch(
                prices.segments().stream().filter(s -> ids.contains(s.roomId())).toList(),
                only(prices.coverage(), ids),
                only(prices.revisions(), ids));
    var each = new ReadMonthlyRentHandler(ofStudent, ofRooms);
    return student -> each.detail(student, month, Map.of(), Map.of());
  }

  private static <V> Map<UUID, V> only(Map<UUID, V> all, Set<UUID> ids) {
    var part = new HashMap<UUID, V>();
    for (var id : ids) if (all.containsKey(id)) part.put(id, all.get(id));
    return part;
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
    return detail(student, month, stayRevisions, roomRevisions).rent();
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14
  // TRACE: US-S2-F15-005 AC-S2-F15-005-03
  /**
   * {@link #read}, with the residency and housing answers and one priced line per run of nights at
   * one housing rate. Each line names the stays whose nights it bills.
   *
   * @throws SourceUnavailable when a source cannot give the whole month
   */
  public Detail detail(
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
    var stayOfNight = new HashMap<LocalDate, UUID>();
    for (var segment : facts.facts()) {
      boolean billable = billable(segment);
      var stay =
          new BillableNightPolicy.Stay(
              student, segment.roomId(), segment.from(), segment.toExclusive(), billable);
      stays.add(stay);
      if (billable)
        for (var night : policy.nights(month, List.of(stay)))
          stayOfNight.put(night.day(), segment.stayId());
    }
    var nights = policy.nights(month, stays);
    var rooms = new HashSet<UUID>();
    for (var night : nights) rooms.add(night.roomId());
    if (!rooms.containsAll(expectedRooms.keySet()))
      throw new SourceUnavailable(
          "Housing scope changed", Coverage.SourceProblem.REVISION_MISMATCH);
    if (rooms.isEmpty())
      return new Detail(
          facts,
          new HousingFactsBatch(List.of(), Map.of(), Map.of()),
          List.of(),
          policy.rent(month, List.of()));
    var ids = Set.copyOf(rooms);
    var prices = housing.readFacts(ids, from, end, expectedRooms);
    requireCoverage(ids, from, end, expectedRooms, prices.coverage(), prices.revisions());
    var byRoom = new HashMap<UUID, NavigableMap<Instant, RentSegment>>();
    for (var rate : prices.segments()) {
      if (!ids.contains(rate.roomId()))
        throw new IllegalStateException("Housing returned another room");
      var timeline = byRoom.computeIfAbsent(rate.roomId(), ignored -> new TreeMap<>());
      if (timeline.put(rate.from(), rate) != null)
        throw new SourceUnavailable(
            "Duplicate effective housing rate", Coverage.SourceProblem.INCONSISTENT);
    }
    for (var timeline : byRoom.values()) {
      Instant previousEnd = null;
      for (var segment : timeline.values()) {
        if (previousEnd != null && segment.from().isBefore(previousEnd))
          throw new SourceUnavailable(
              "Overlapping housing rates", Coverage.SourceProblem.INCONSISTENT);
        previousEnd = segment.toExclusive();
      }
    }
    var segments = new ArrayList<BillableNightPolicy.RentSegment>();
    var rates = new ArrayList<RentSegment>();
    var lastNights = new ArrayList<LocalDate>();
    var stayIds = new ArrayList<Set<UUID>>();
    RentSegment previous = null;
    LocalDate last = null;
    for (var night : nights) {
      Instant midnight = night.day().plusDays(1).atStartOfDay(VIETNAM).toInstant();
      var timeline = byRoom.get(night.roomId());
      var entry = timeline == null ? null : timeline.lowerEntry(midnight);
      if (entry == null || entry.getValue().toExclusive().isBefore(midnight))
        throw new SourceUnavailable(
            "Missing rent at billed night", Coverage.SourceProblem.INCONSISTENT);
      var rate = entry.getValue();
      var stay = Objects.requireNonNull(stayOfNight.get(night.day()));
      if (rate.equals(previous) && night.day().equals(last.plusDays(1))) {
        var current = segments.removeLast();
        segments.add(
            new BillableNightPolicy.RentSegment(
                current.from(), rate.monthlyRentVnd(), current.nights() + 1));
        lastNights.set(lastNights.size() - 1, night.day());
        var merged = new HashSet<>(stayIds.getLast());
        merged.add(stay);
        stayIds.set(stayIds.size() - 1, merged);
      } else {
        segments.add(new BillableNightPolicy.RentSegment(night.day(), rate.monthlyRentVnd(), 1));
        rates.add(rate);
        lastNights.add(night.day());
        stayIds.add(Set.of(stay));
      }
      previous = rate;
      last = night.day();
    }
    var rent = policy.rent(month, segments);
    var lines = new ArrayList<PricedNights>();
    // policy.rent returns its lines in ascending segment start, the order built above.
    for (int i = 0; i < segments.size(); i++)
      lines.add(
          new PricedNights(
              segments.get(i),
              rates.get(i),
              lastNights.get(i),
              stayIds.get(i),
              rent.lines().get(i)));
    return new Detail(facts, prices, lines, rent);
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
      throw new SourceUnavailable(
          "Incomplete source coverage or changed scope",
          facts.coverage().containsKey(student) && !facts.coverage().get(student).complete()
              ? facts.coverage().get(student).reasons()
              : Set.of(Coverage.SourceProblem.REVISION_MISMATCH));
    var slice = facts.coverage().get(student);
    if (!slice.complete())
      throw new SourceUnavailable("Incomplete or stale effective facts", slice.reasons());
    if (slice.from().isAfter(from) || slice.toExclusive().isBefore(end))
      throw new SourceUnavailable(
          "Incomplete or stale effective facts", Coverage.SourceProblem.MISSING);
    for (var stay : revisions.entrySet()) {
      String revision = stay.getValue();
      if (revision == null
          || revision.isBlank()
          || (expected.containsKey(stay.getKey()) && !revision.equals(expected.get(stay.getKey()))))
        throw new SourceUnavailable(
            "Incomplete or stale effective facts", Coverage.SourceProblem.REVISION_MISMATCH);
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
    throw new SourceUnavailable("Unknown residency state", Coverage.SourceProblem.INCONSISTENT);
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
      throw new SourceUnavailable(
          "Incomplete source coverage or changed scope", Coverage.SourceProblem.MISSING);
    for (var id : ids) {
      var slice = coverage.get(id);
      String revision = revisions.get(id);
      if (!slice.complete())
        throw new SourceUnavailable("Incomplete or stale effective facts", slice.reasons());
      if (slice.from().isAfter(from) || slice.toExclusive().isBefore(end) || revision.isBlank())
        throw new SourceUnavailable(
            "Incomplete or stale effective facts", Coverage.SourceProblem.MISSING);
      if (expected.containsKey(id) && !revision.equals(expected.get(id)))
        throw new SourceUnavailable(
            "Incomplete or stale effective facts", Coverage.SourceProblem.REVISION_MISMATCH);
    }
  }
}
