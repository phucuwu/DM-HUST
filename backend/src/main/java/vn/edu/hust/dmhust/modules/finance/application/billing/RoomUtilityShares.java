package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthlyChargeAdmissionHandler.RoomUtility;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthlyChargeAdmissionHandler.Share;
import vn.edu.hust.dmhust.modules.finance.application.billing.MonthlyChargeAdmission.SourceChanged;
import vn.edu.hust.dmhust.modules.finance.application.port.read.RoomUtilitySourceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRoster;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRosterPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;
import vn.edu.hust.dmhust.modules.finance.domain.BillableNightPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord.Line;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MonthlyRoomUtilityPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.RoomUtilityCharge;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * C's production utility part of the admission (US-S2-F15-005): a student's share of a room's
 * monthly electricity or water, over the whole room.
 *
 * <ul>
 *   <li><b>Denominator.</b> Every resident of the room in the month, selected or not, from the C-09
 *       room roster ({@link ResidencyRosterPort}). Only {@code CheckedIn} nights count; a held
 *       ({@code Allocated}) place has no billable night and adds nothing. The student's nights from
 *       the roster must equal the nights its rent bills in the room.
 *   <li><b>Charge.</b> {@link ReadRoomUtilityHandler} over Finance's own meter assignment, reading
 *       and tariff snapshot, composed by {@link MonthlyRoomUtilityPolicy}: priced per assignment
 *       segment, rounded once half-up, apportioned by largest remainder (BSP §5.2, record 31).
 *   <li><b>Incomplete.</b> An incomplete roster ({@code FULL_ROOM_CONTRIBUTORS}), a missing
 *       reading, assignment or tariff ({@code ROOM_UTILITY_SOURCES}) or a room priced at several
 *       unit rates in one month ({@code MULTI_TARIFF_ROOM_PRICING}, which the v1 line basis cannot
 *       state) gives a typed gap and no line, never a zero. A room nobody lived in is never
 *       reached: its charge stays deferred, with no automatic zero and no charge to anyone.
 *   <li><b>Pins.</b> The share keeps the room's roster revision; the admission retains it and calls
 *       {@link #recheck} under the selected guards (FC-2, record 31). The line keeps the meter
 *       assignment, reading and tariff revisions and the student's own stays.
 * </ul>
 */
public final class RoomUtilityShares implements RoomUtility {
  static final String ROSTER_GAP = "FULL_ROOM_CONTRIBUTORS";
  static final String SOURCE_GAP = "ROOM_UTILITY_SOURCES";
  static final String TARIFF_GAP = "MULTI_TARIFF_ROOM_PRICING";
  private static final ZoneId VIETNAM = BusinessCalendar.defaultZone();
  private static final DateTimeFormatter INSTANT_TEXT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSSXXX").withZone(VIETNAM);
  private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

  private final ReadRoomUtilityHandler meters;
  private final ResidencyRosterPort rosters;
  private final ObjectWriter writer;

  public RoomUtilityShares(
      ReadRoomUtilityHandler meters, ResidencyRosterPort rosters, ObjectMapper json) {
    this.meters = Objects.requireNonNull(meters);
    this.rosters = Objects.requireNonNull(rosters);
    writer = Objects.requireNonNull(json).writer();
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-01 AC-S2-F15-005-02 AC-S2-F15-005-03 AC-S2-F15-005-04
  @Override
  public Share share(
      UUID student,
      YearMonth month,
      UUID roomId,
      UUID roomTypeId,
      int residentNights,
      Meter.Utility utility,
      Instant at) {
    return scoped(month, Set.of(roomId))
        .share(student, month, roomId, roomTypeId, residentNights, utility, at);
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-01 AC-S2-F15-005-03
  /** One admission: the rooms' rosters are read together, then their meter sources. */
  @Override
  public RoomUtility scoped(YearMonth scope, Set<UUID> roomIds) {
    var rooms = rosters(Set.copyOf(roomIds), scope);
    var sources = meters.readRooms(rooms.keySet(), scope);
    var charges = new HashMap<String, Charge>();
    return new RoomUtility() {
      @Override
      public Share share(
          UUID student,
          YearMonth month,
          UUID roomId,
          UUID roomTypeId,
          int residentNights,
          Meter.Utility utility,
          Instant at) {
        var roster = rooms.get(roomId);
        if (roster == null || !month.equals(scope))
          throw new IllegalStateException("Share of a room or month outside the admission");
        var charge =
            charges.computeIfAbsent(
                roomId + ":" + utility, key -> charge(sources, roomId, utility));
        return RoomUtilityShares.this.share(
            student, month, roomId, roomTypeId, residentNights, utility, roster, charge);
      }

      @Override
      public void recheck(YearMonth month, Map<UUID, String> rosterRevisions) {
        RoomUtilityShares.this.recheck(month, rosterRevisions);
      }
    };
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-03
  @Override
  public void recheck(YearMonth month, Map<UUID, String> rosterRevisions) {
    if (rosterRevisions.isEmpty()) return;
    var from = start(month);
    var end = start(month.plusMonths(1));
    var answer = rosters.readRoster(Set.copyOf(rosterRevisions.keySet()), from, end);
    for (var room : rosterRevisions.entrySet()) {
      var coverage = answer.coverage().get(room.getKey());
      if (!whole(coverage, from, end)
          || !room.getValue().equals(answer.revisions().get(room.getKey())))
        throw new SourceChanged(
            SourceChanged.Source.RESIDENCY_ROSTER, "Residency roster changed during issuance");
    }
  }

  /** A room's roster: its segments and revision, or why it cannot give the whole month. */
  private record Roster(
      List<ResidencySegment> segments, String revision, Set<SourceProblem> problems) {}

  /** A room utility's priced snapshot, or why it cannot be priced. */
  private record Charge(
      ReadRoomUtilityHandler.Result result, String gap, Set<SourceProblem> problems) {}

  private Map<UUID, Roster> rosters(Set<UUID> rooms, YearMonth month) {
    var from = start(month);
    var end = start(month.plusMonths(1));
    var answer = rosters.readRoster(rooms, from, end);
    for (var segment : answer.segments())
      if (!rooms.contains(segment.roomId()))
        throw new IllegalStateException("Roster returned another room");
    var result = new HashMap<UUID, Roster>();
    for (var room : rooms) {
      var own = answer.segments().stream().filter(s -> s.roomId().equals(room)).toList();
      result.put(room, roster(room, answer, own, from, end));
    }
    return result;
  }

  private static Roster roster(
      UUID room,
      ResidencyRoster answer,
      List<ResidencySegment> segments,
      Instant from,
      Instant end) {
    var coverage = answer.coverage().get(room);
    var revision = answer.revisions().get(room);
    if (coverage == null || revision == null || revision.isBlank())
      return new Roster(List.of(), null, Set.of(SourceProblem.MISSING));
    if (!coverage.complete()) return new Roster(List.of(), null, coverage.reasons());
    if (!whole(coverage, from, end))
      return new Roster(List.of(), null, Set.of(SourceProblem.MISSING));
    return new Roster(segments, revision, Set.of());
  }

  private static Charge charge(
      ReadRoomUtilityHandler.Rooms sources, UUID room, Meter.Utility utility) {
    try {
      var result = sources.read(room, utility);
      var prices = new TreeSet<BigDecimal>();
      result.charge().segments().forEach(s -> prices.add(s.rate().price()));
      if (prices.size() != 1)
        return new Charge(null, TARIFF_GAP, Set.of(SourceProblem.INCONSISTENT));
      return new Charge(result, null, Set.of());
    } catch (IllegalArgumentException missing) {
      // Missing or ambiguous readings, assignment coverage, tariff or rollover proof.
      return new Charge(null, SOURCE_GAP, Set.of(SourceProblem.MISSING));
    }
  }

  private Share share(
      UUID student,
      YearMonth month,
      UUID room,
      UUID roomTypeId,
      int residentNights,
      Meter.Utility utility,
      Roster roster,
      Charge charge) {
    if (!roster.problems().isEmpty()) return new Share(List.of(), ROSTER_GAP, roster.problems());
    var stays = new ArrayList<BillableNightPolicy.Stay>();
    var ownStays = new TreeMap<UUID, String>(ManageMonthlyChargeAdmissionHandler.ORDER);
    for (var segment : roster.segments()) {
      var kind = kind(segment);
      if (kind == SegmentKind.UNKNOWN) return inconsistent(roster);
      stays.add(
          new BillableNightPolicy.Stay(
              segment.studentId(),
              room,
              segment.from(),
              segment.toExclusive(),
              kind == SegmentKind.BILLED));
      if (segment.studentId().equals(student)) ownStays.put(segment.stayId(), segment.revision());
    }
    if (charge.result() == null)
      return new Share(List.of(), charge.gap(), charge.problems(), roster.revision());
    MonthlyRoomUtilityPolicy.Result result;
    try {
      result =
          new MonthlyRoomUtilityPolicy()
              .calculate(room, utility, month, charge.result().basis().segments(), stays);
    } catch (IllegalArgumentException overlapping) {
      return inconsistent(roster);
    }
    var nights = result.residentNights().getOrDefault(student, 0);
    if (nights != residentNights
        || nights < 1
        || !result.charge().chargeVnd().equals(charge.result().charge().chargeVnd()))
      return inconsistent(roster);
    var amount = result.allocation().shares().get(student);
    return new Share(
        List.of(
            line(
                student,
                month,
                room,
                roomTypeId,
                utility,
                nights,
                result,
                amount,
                charge.result().basis(),
                ownStays,
                roster.revision())),
        null,
        Set.of(),
        roster.revision());
  }

  private static Share inconsistent(Roster roster) {
    return new Share(List.of(), ROSTER_GAP, Set.of(SourceProblem.INCONSISTENT), roster.revision());
  }

  private enum SegmentKind {
    BILLED,
    HELD,
    UNKNOWN
  }

  /** As rent reads C-09: {@code CheckedIn} is billed, a held {@code Allocated} place never is. */
  private static SegmentKind kind(ResidencySegment segment) {
    if ("CheckedIn".equals(segment.status()) && !segment.heldPlace()) return SegmentKind.BILLED;
    if ("Allocated".equals(segment.status()) && segment.heldPlace()) return SegmentKind.HELD;
    return SegmentKind.UNKNOWN;
  }

  /** One ELECTRICITY or WATER line in the retained v1 line-basis format. */
  private Line line(
      UUID student,
      YearMonth month,
      UUID room,
      UUID roomTypeId,
      Meter.Utility utility,
      int nights,
      MonthlyRoomUtilityPolicy.Result result,
      BigInteger amount,
      RoomUtilitySourceReadRepository.Snapshot basis,
      Map<UUID, String> ownStays,
      String rosterRevision) {
    var priced = result.charge().segments();
    var consumption =
        priced.stream()
            .map(RoomUtilityCharge.PricedSegment::quantity)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    var roomCharge = result.charge().chargeVnd();
    int roomNights =
        result.residentNights().values().stream()
            .mapToInt(Integer::intValue)
            .reduce(0, Math::addExact);
    int days = month.lengthOfMonth();
    var numerator = roomCharge.multiply(BigInteger.valueOf(nights));
    var denominator = BigInteger.valueOf(roomNights);
    var adjustment = amount.subtract(numerator.divide(denominator));
    if (adjustment.signum() < 0
        || adjustment.compareTo(BigInteger.ONE) > 0
        || (numerator.remainder(denominator).signum() == 0 && adjustment.signum() != 0))
      throw new IllegalStateException("Utility share outside the approved rounding rule");
    var unit = basis.segments().getFirst().meter().unit();
    var calculation = NODES.objectNode();
    calculation.put("periodStart", INSTANT_TEXT.format(start(month)));
    calculation.put("periodEnd", INSTANT_TEXT.format(start(month.plusMonths(1))));
    calculation.put("unit", unit);
    calculation.put("quantity", plain(consumption));
    calculation.put("unitRateVnd", plain(priced.getFirst().rate().price()));
    calculation.put("residentBillableNights", nights);
    calculation.put("actualMonthDays", days);
    calculation.put("roomBillableNights", roomNights);
    calculation.put("roomConsumption", plain(consumption));
    calculation.put("roundedRoomChargeVnd", roomCharge.toString());
    var exact = calculation.putObject("exactAmountVnd");
    exact.put("numerator", numerator.toString());
    exact.put("denominator", denominator.toString());
    calculation.put("roundingAdjustmentVnd", adjustment.toString());
    calculation.put("roundingRuleVersion", ManageMonthlyChargeAdmissionHandler.ROUNDING_RULE);
    var kind = BillingIssueRecord.Kind.valueOf(utility.name());
    var exactBasis = NODES.objectNode();
    exactBasis.put("version", ManageMonthlyChargeAdmissionHandler.CALCULATION_VERSION);
    exactBasis.put("roomId", room.toString());
    exactBasis.put("roomTypeId", roomTypeId.toString());
    exactBasis.put("serviceMonth", month.atDay(1).toString());
    exactBasis.put("kind", kind.name());
    exactBasis.set("calculation", calculation);

    var references = new TreeMap<String, String[]>();
    ownStays.forEach((stay, revision) -> reference(references, "RESIDENCY", stay, revision));
    var readings = new TreeSet<String>();
    var tariffs = new TreeSet<String>();
    for (var segment : priced) {
      reference(
          references,
          "METER_ASSIGNMENT",
          segment.assignmentId(),
          segment.assignmentRevision().toString());
      var tariff = Objects.requireNonNull(basis.tariffRevisions().get(segment.assignmentId()));
      var rateRevision = Long.toString(segment.rate().revision());
      reference(references, "TARIFF", tariff, rateRevision);
      tariffs.add(segment.assignmentId() + ":" + tariff + ":" + rateRevision);
      for (var observation : segment.observations()) {
        var reading = observation.readingRevision();
        reference(references, "READING", reading, reading.toString());
        readings.add(reading.toString());
      }
    }
    var refs = NODES.objectNode();
    refs.put("version", ManageMonthlyChargeAdmissionHandler.REFERENCES_VERSION);
    var sources = refs.putArray("sourceReferences");
    for (var reference : references.values()) {
      ObjectNode item = sources.addObject();
      item.put("kind", reference[0]);
      item.put("resourceId", reference[1]);
      item.put("revision", reference[2]);
    }
    return new Line(
        UUID.randomUUID(),
        room,
        roomTypeId,
        month.atDay(1),
        kind,
        nights,
        days,
        consumption,
        writer.writeValueAsString(exactBasis),
        amount,
        ManageMonthlyChargeAdmissionHandler.ROUNDING_RULE,
        rosterRevision,
        writer.writeValueAsString(refs),
        null,
        "readings-v1:"
            + MonthlyChargeBasis.digest("F15-UTILITY-READINGS:v1", List.copyOf(readings)),
        "tariffs-v1:" + MonthlyChargeBasis.digest("F15-UTILITY-TARIFFS:v1", List.copyOf(tariffs)));
  }

  private static void reference(
      Map<String, String[]> references, String kind, UUID resource, String revision) {
    references.put(kind + "\n" + resource, new String[] {kind, resource.toString(), revision});
  }

  private static boolean whole(Coverage coverage, Instant from, Instant end) {
    return coverage != null
        && coverage.complete()
        && !coverage.from().isAfter(from)
        && !coverage.toExclusive().isBefore(end);
  }

  private static String plain(BigDecimal value) {
    return value.stripTrailingZeros().toPlainString();
  }

  private static Instant start(YearMonth month) {
    return month.atDay(1).atStartOfDay(VIETNAM).toInstant();
  }
}
