package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord.Line;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/**
 * C's production {@link MonthlyChargeAdmission}: a student-month's charges from the real sources,
 * read under the Finance billing guards.
 *
 * <ul>
 *   <li><b>Guards.</b> It takes the billing guards of every selected student, in ascending order,
 *       before it reads any source. D takes the same guard before it changes residency ({@code
 *       ResidencyLocks#guardBilling}), so the residency read below cannot change until commit. The
 *       guard tier is after the caller's early identity/student locks, and nothing earlier is taken
 *       afterwards.
 *   <li><b>Rent.</b> {@link ReadMonthlyRentHandler#detail} over C-09 ({@code ResidencyFactsPort},
 *       stays and revisions keyed by stay, FC-5) and FC-6 ({@code EffectiveHousingFactsPort}),
 *       unpinned: the retained basis pins the revisions it read, and the issuer compares a fresh
 *       admission with it. Held ({@code Allocated}) nights are never billed, so a held-only or
 *       no-show month has no line: a complete basis with no line, which the issuer turns into
 *       {@code NO_CHARGE} (record 29 C-R2).
 *   <li><b>Utility.</b> The room charge must be shared over every resident of the room in the
 *       month, selected or not. Neither C-09 (student-scoped) nor C-18 (names no student) can list
 *       them, so production passes {@link #FULL_ROOM_ROSTER_UNAVAILABLE}: every room with a billed
 *       night leaves the basis incomplete ({@code UNAVAILABLE}), never a partial denominator or a
 *       zero.
 *   <li><b>Rounding.</b> The BSP §5.2 proposal the policies already code (F15-P00-03 is still
 *       open): exact rent per segment, total rounded half-up, segments floored and the remaining
 *       dong given by descending remainder, ties to the earlier segment.
 *   <li><b>Basis.</b> Every line is written in the retained v1 line-basis format ({@code
 *       InvoiceLineBasisDecoder}); the source JSON keeps stay and room revisions, the residency
 *       segments and every gap; the coverage JSON keeps completeness and the typed reasons.
 * </ul>
 *
 * <p>{@link #recheck} is G-3 (a) of record 29: under the same guards, just before the issuer
 * writes, it re-reads the effective housing revisions the calculation rests on.
 */
public final class ManageMonthlyChargeAdmissionHandler implements MonthlyChargeAdmission {
  static final String SOURCE_VERSION = "F15-MONTHLY-CHARGE-SOURCES-v1";
  static final String CALCULATION_VERSION = "F15-LINE-CALCULATION-v1";
  static final String REFERENCES_VERSION = "F15-LINE-SOURCE-REFERENCES-v1";
  static final String ROUNDING_RULE = "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1";
  private static final JsonNodeFactory NODES = JsonNodeFactory.instance;
  private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final DateTimeFormatter INSTANT_TEXT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSSXXX").withZone(VIETNAM);
  private static final Comparator<UUID> ORDER =
      (a, b) -> {
        int first = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return first != 0
            ? first
            : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
      };

  /** A student's share of one room utility in a month, or why it cannot be known. */
  public record Share(List<Line> lines, String gap, Set<SourceProblem> problems) {
    public Share {
      lines = List.copyOf(lines);
      problems = problems.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(problems));
      if ((gap == null) != problems.isEmpty() || (!problems.isEmpty() && !lines.isEmpty()))
        throw new IllegalArgumentException("A utility gap has reasons and no line");
    }
  }

  /** The utility part of the admission, per room and utility. */
  @FunctionalInterface
  public interface RoomUtility {
    Share share(UUID student, YearMonth month, UUID roomId, Meter.Utility utility, Instant at);
  }

  /**
   * Production: no reviewed producer lists every resident of a room (unselected co-residents
   * included), so no denominator can be proven complete.
   */
  public static final RoomUtility FULL_ROOM_ROSTER_UNAVAILABLE =
      (student, month, room, utility, at) ->
          new Share(List.of(), "FULL_ROOM_CONTRIBUTORS", Set.of(SourceProblem.UNAVAILABLE));

  private final Clock clock;
  private final FinanceBillingGuard guards;
  private final ReadMonthlyRentHandler rent;
  private final EffectiveHousingFactsPort housing;
  private final RoomUtility utility;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageMonthlyChargeAdmissionHandler(
      Clock clock,
      FinanceBillingGuard guards,
      ReadMonthlyRentHandler rent,
      EffectiveHousingFactsPort housing,
      RoomUtility utility,
      ObjectMapper json) {
    this.clock = Objects.requireNonNull(clock);
    this.guards = Objects.requireNonNull(guards);
    this.rent = Objects.requireNonNull(rent);
    this.housing = Objects.requireNonNull(housing);
    this.utility = Objects.requireNonNull(utility);
    reader =
        Objects.requireNonNull(json)
            .readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-01 AC-S2-F15-004-02 AC-S2-F15-004-03
  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14
  // TRACE: US-S2-F15-005 AC-S2-F15-005-03
  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-04
  @Override
  public List<Calculation> admit(
      LocalDate month, Set<UUID> selectedStudents, Set<UUID> pendingStudents) {
    Objects.requireNonNull(month);
    var selected = Set.copyOf(selectedStudents);
    var pending = Set.copyOf(pendingStudents);
    if (month.getDayOfMonth() != 1
        || selected.isEmpty()
        || selected.size() > 250
        || !selected.containsAll(pending))
      throw new IllegalArgumentException("Invalid admission month or scope");
    // The whole contributor set this admission can know: utility, which would need the room's
    // other residents, is reported unavailable instead of guarded partially.
    guards.lock(selected);
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var period = YearMonth.from(month);
    if (at.isBefore(period.plusMonths(1).atDay(1).atStartOfDay(VIETNAM).toInstant()))
      throw new IllegalArgumentException("Admission requires an ended billing month");
    var result = new ArrayList<Calculation>();
    for (var student : pending.stream().sorted(ORDER).toList())
      result.add(calculate(student, period, at));
    return List.copyOf(result);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-03 BR-RT-15 BR-RT-16
  /** G-3 (a): the issuer calls it under its guards after the last read and before writing. */
  @Override
  public void recheck(LocalDate month, List<Calculation> calculations) {
    var expected = new TreeMap<UUID, String>(ORDER);
    for (var calculation : calculations) {
      if (!calculation.month().equals(month))
        throw new IllegalArgumentException("Recheck of another month");
      JsonNode source = reader.readValue(calculation.sourceBasisJson());
      var version = source == null ? null : source.get("version");
      if (version == null || !version.isString() || !SOURCE_VERSION.equals(version.stringValue()))
        throw new IllegalStateException("Unknown admitted source format");
      var rooms = source.path("housing").path("rooms");
      for (var room : rooms) {
        var id = UUID.fromString(room.get("roomId").stringValue());
        var revision = room.get("revision").stringValue();
        var previous = expected.putIfAbsent(id, revision);
        if (previous != null && !previous.equals(revision))
          throw new IllegalStateException("Effective housing changed during issuance");
      }
    }
    if (expected.isEmpty()) return;
    var period = YearMonth.from(month);
    var from = period.atDay(1).atStartOfDay(VIETNAM).toInstant();
    var end = period.plusMonths(1).atDay(1).atStartOfDay(VIETNAM).toInstant();
    var answer = housing.readFacts(Set.copyOf(expected.keySet()), from, end, Map.copyOf(expected));
    for (var room : expected.entrySet()) {
      var coverage = answer.coverage().get(room.getKey());
      if (coverage == null
          || !coverage.complete()
          || !room.getValue().equals(answer.revisions().get(room.getKey())))
        throw new IllegalStateException("Effective housing changed during issuance");
    }
  }

  private Calculation calculate(UUID student, YearMonth month, Instant at) {
    var source = NODES.objectNode();
    source.put("version", SOURCE_VERSION);
    source.put("month", month.toString());
    source.put("roundingRuleVersion", ROUNDING_RULE);
    var problems = EnumSet.noneOf(SourceProblem.class);
    ReadMonthlyRentHandler.Detail detail;
    try {
      detail = rent.detail(student, month, Map.of(), Map.of());
    } catch (ReadMonthlyRentHandler.SourceUnavailable unavailable) {
      problems.addAll(unavailable.problems());
      var gap = source.putObject("rent");
      gap.put("complete", false);
      reasons(gap, unavailable.problems());
      return calculation(student, month, at, List.of(), source, problems);
    }
    residency(source.putObject("residency"), detail);
    var rooms = source.putObject("housing");
    rooms.put("producer", "FC-6");
    var roomList = rooms.putArray("rooms");
    for (var room : new TreeMap<>(detail.housing().revisions()).entrySet()) {
      var item = roomList.addObject();
      item.put("roomId", room.getKey().toString());
      item.put("revision", room.getValue());
    }
    var lines = new ArrayList<Line>();
    var billedRooms = new TreeMap<UUID, UUID>(ORDER);
    for (var priced : detail.lines()) {
      lines.add(rentLine(month, priced, detail));
      billedRooms.putIfAbsent(priced.rate().roomId(), priced.rate().roomTypeId());
    }
    var utilities = source.putArray("utility");
    for (var room : billedRooms.keySet())
      for (var kind : Meter.Utility.values()) {
        var share = utility.share(student, month, room, kind, at);
        var item = utilities.addObject();
        item.put("roomId", room.toString());
        item.put("utility", kind.name());
        item.put("complete", share.problems().isEmpty());
        reasons(item, share.problems());
        if (share.gap() == null) item.putNull("gap");
        else item.put("gap", share.gap());
        problems.addAll(share.problems());
        for (var line : share.lines()) {
          if (!line.roomId().equals(room)
              || line.kind() != BillingIssueRecord.Kind.valueOf(kind.name())
              || !line.serviceMonth().equals(month.atDay(1)))
            throw new IllegalStateException("Utility line of another room, kind or month");
          lines.add(line);
        }
      }
    return calculation(student, month, at, lines, source, problems);
  }

  private Calculation calculation(
      UUID student,
      YearMonth month,
      Instant at,
      List<Line> lines,
      ObjectNode source,
      Set<SourceProblem> problems) {
    var coverage = NODES.objectNode();
    coverage.put("complete", problems.isEmpty());
    reasons(coverage, problems);
    return new Calculation(
        student,
        month.atDay(1),
        at,
        lines,
        writer.writeValueAsString(source),
        writer.writeValueAsString(coverage));
  }

  private static void reasons(ObjectNode node, Set<SourceProblem> problems) {
    var reasons = node.putArray("reasons");
    new TreeSet<>(problems).forEach(p -> reasons.add(p.name()));
  }

  private static void residency(ObjectNode node, ReadMonthlyRentHandler.Detail detail) {
    node.put("producer", "C-09");
    var stays = node.putArray("stays");
    var revisions = new TreeMap<UUID, String>(ORDER);
    revisions.putAll(detail.residency().revisions());
    for (var stay : revisions.entrySet()) {
      var item = stays.addObject();
      item.put("stayId", stay.getKey().toString());
      item.put("revision", stay.getValue());
    }
    var segments = node.putArray("segments");
    for (var segment :
        detail.residency().facts().stream()
            .sorted(
                Comparator.comparing(ResidencySegment::from)
                    .thenComparing(ResidencySegment::stayId, ORDER))
            .toList()) {
      var item = segments.addObject();
      item.put("stayId", segment.stayId().toString());
      item.put("roomId", segment.roomId().toString());
      item.put("from", INSTANT_TEXT.format(segment.from()));
      item.put("toExclusive", INSTANT_TEXT.format(segment.toExclusive()));
      item.put("status", segment.status());
      item.put("heldPlace", segment.heldPlace());
    }
  }

  /** One RENT line in the retained v1 line-basis format. */
  private Line rentLine(
      YearMonth month,
      ReadMonthlyRentHandler.PricedNights priced,
      ReadMonthlyRentHandler.Detail d) {
    var rate = priced.rate();
    int nights = priced.segment().nights();
    int days = month.lengthOfMonth();
    var numerator = rate.monthlyRentVnd().multiply(BigInteger.valueOf(nights));
    var denominator = BigInteger.valueOf(days);
    var adjustment = priced.amount().subtract(numerator.divide(denominator));
    if (adjustment.signum() < 0
        || adjustment.compareTo(BigInteger.ONE) > 0
        || (numerator.remainder(denominator).signum() == 0 && adjustment.signum() != 0))
      throw new IllegalStateException("Rent line outside the reviewed rounding proposal");
    var calculation = NODES.objectNode();
    calculation.put(
        "periodStart", INSTANT_TEXT.format(priced.segment().from().atStartOfDay(VIETNAM)));
    calculation.put(
        "periodEnd", INSTANT_TEXT.format(priced.lastNight().plusDays(1).atStartOfDay(VIETNAM)));
    calculation.put("unit", "resident-night");
    calculation.put("quantity", Integer.toString(nights));
    calculation.put("unitRateVnd", rate.monthlyRentVnd().toString());
    calculation.put("residentBillableNights", nights);
    calculation.put("actualMonthDays", days);
    calculation.putNull("roomBillableNights");
    calculation.putNull("roomConsumption");
    calculation.putNull("roundedRoomChargeVnd");
    var exact = calculation.putObject("exactAmountVnd");
    exact.put("numerator", numerator.toString());
    exact.put("denominator", denominator.toString());
    calculation.put("roundingAdjustmentVnd", adjustment.toString());
    calculation.put("roundingRuleVersion", ROUNDING_RULE);
    var basis = NODES.objectNode();
    basis.put("version", CALCULATION_VERSION);
    basis.put("roomId", rate.roomId().toString());
    basis.put("roomTypeId", rate.roomTypeId().toString());
    basis.put("serviceMonth", month.atDay(1).toString());
    basis.put("kind", BillingIssueRecord.Kind.RENT.name());
    basis.set("calculation", calculation);

    var refs = NODES.objectNode();
    refs.put("version", REFERENCES_VERSION);
    var sources = refs.putArray("sourceReferences");
    var stayRevisions = new TreeMap<UUID, String>(ORDER);
    for (var stay : priced.stays())
      stayRevisions.put(stay, Objects.requireNonNull(d.residency().revisions().get(stay)));
    for (var stay : stayRevisions.entrySet()) reference(sources, "RESIDENCY", stay);
    var housingRows = housingRows(rate.sourceRef());
    reference(sources, "ROOM_TYPE", Map.entry(rate.roomTypeId(), rate.revision()));
    reference(sources, "RENT_PRICE", Map.entry(housingRows.rentPrice(), rate.revision()));

    var assignment = new ArrayList<String>();
    stayRevisions.forEach((stay, revision) -> assignment.add(stay + ":" + revision));
    return new Line(
        UUID.randomUUID(),
        rate.roomId(),
        rate.roomTypeId(),
        month.atDay(1),
        BillingIssueRecord.Kind.RENT,
        nights,
        days,
        BigDecimal.valueOf(nights),
        writer.writeValueAsString(basis),
        priced.amount(),
        ROUNDING_RULE,
        "residency-v1:" + MonthlyChargeBasis.digest("F15-RENT-STAYS:v1", assignment),
        writer.writeValueAsString(refs),
        rate.revision(),
        null,
        null);
  }

  private static void reference(ArrayNode sources, String kind, Map.Entry<UUID, String> source) {
    var item = sources.addObject();
    item.put("kind", kind);
    item.put("resourceId", source.getKey().toString());
    item.put("revision", source.getValue());
  }

  private record HousingRows(UUID association, UUID rentPrice) {}

  /** FC-6's source reference: {@code room_type_association:<id>;room_type_rent_price:<id>}. */
  private static HousingRows housingRows(String sourceRef) {
    var parts = new HashMap<String, UUID>();
    for (var part : sourceRef.split(";")) {
      var pair = part.split(":", 2);
      if (pair.length != 2 || parts.put(pair[0], UUID.fromString(pair[1])) != null)
        throw new IllegalStateException("Unknown housing source reference");
    }
    if (!parts.keySet().equals(Set.of("room_type_association", "room_type_rent_price")))
      throw new IllegalStateException("Unknown housing source reference");
    return new HousingRows(parts.get("room_type_association"), parts.get("room_type_rent_price"));
  }
}
