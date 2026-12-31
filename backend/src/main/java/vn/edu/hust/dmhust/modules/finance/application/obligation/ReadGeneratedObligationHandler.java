package vn.edu.hust.dmhust.modules.finance.application.obligation;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationRow;
import vn.edu.hust.dmhust.modules.finance.contract.ConflictKind;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.GeneratedObligationGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationChange;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationCheck;
import vn.edu.hust.dmhust.modules.finance.contract.ObligationConflict;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * C's implementation of {@link GeneratedObligationGuard} (record 29), called by housing. Maps the
 * effective instants to Vietnam business months (G-6) and answers from one lock-free snapshot of
 * Finance's immutable attribution in the caller's transaction. Writes nothing.
 *
 * <p>A NO_CHARGE result whose retained basis names no line at all (an empty calculation, or a basis
 * without lines) is attributed through the residency facts of its student in its month ({@link
 * ResidencyFactsPort}, C-09): it can only rest on the rooms the student held or lived in. For a
 * room-type scope those rooms' types in the month come from {@link EffectiveHousingFactsPort}
 * (FC-6). It stays a fail-closed conflict, without room or type, only when that attribution cannot
 * be decided: residency or housing coverage incomplete for the month. A basis with a line it cannot
 * read is not attributed and stays fail-closed. A month that starts at or after now has no
 * residency facts yet, so no result of it can rest on a room.
 */
public final class ReadGeneratedObligationHandler implements GeneratedObligationGuard {
  /** Record 29 G-6; the calendar of {@code BillingCalendarPolicy} and of the line checks. */
  public static final ZoneId BUSINESS_ZONE = BusinessCalendar.defaultZone();

  /** Largest id set per residency or housing read (EffectiveHousingHistory.MAX_ROOMS). */
  static final int BATCH = 1000;

  private final GeneratedObligationReadRepository obligations;
  private final ResidencyFactsPort residency;
  private final EffectiveHousingFactsPort housing;
  private final Clock clock;

  public ReadGeneratedObligationHandler(
      GeneratedObligationReadRepository obligations,
      ResidencyFactsPort residency,
      EffectiveHousingFactsPort housing,
      Clock clock) {
    this.obligations = Objects.requireNonNull(obligations);
    this.residency = Objects.requireNonNull(residency);
    this.housing = Objects.requireNonNull(housing);
    this.clock = Objects.requireNonNull(clock);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-03 BR-RT-15 BR-RT-16 BR-RT-32 BR-RM-55
  @Override
  public ObligationCheck checkChange(ObligationChange change) {
    Objects.requireNonNull(change);
    if (!TransactionSynchronizationManager.isActualTransactionActive())
      throw new IllegalStateException("The obligation guard joins the caller's transaction");
    var snapshot =
        obligations.read(
            change.roomIds(),
            change.roomTypeIds(),
            change.studentIds(),
            firstTouchedMonth(change.effectiveFrom()),
            change.effectiveToExclusive().map(ReadGeneratedObligationHandler::firstUntouchedMonth));
    var attributed = attribute(change, snapshot.rows());
    var conflicts = new ArrayList<ObligationConflict>();
    for (var row : snapshot.rows()) {
      var replacement = attributed.get(row);
      if (replacement == null) conflicts.add(conflict(row));
      else replacement.forEach(r -> conflicts.add(conflict(r)));
    }
    return new ObligationCheck(conflicts.isEmpty(), conflicts, snapshot.committedRevision());
  }

  /**
   * The rows of NO_CHARGE results without retained rooms that a room or room-type scope found, each
   * mapped to its residency attribution: an empty list when its rooms are out of scope, the
   * matching room (and type) rows when in scope. A row absent from the map stays as it is,
   * fail-closed when it has no room.
   */
  private Map<GeneratedObligationRow, List<GeneratedObligationRow>> attribute(
      ObligationChange change, List<GeneratedObligationRow> rows) {
    var byMonth = new TreeMap<LocalDate, List<GeneratedObligationRow>>();
    for (var row : rows)
      // Only a basis that names no line at all; an unreadable line stays fail-closed.
      if ("NO_CHARGE".equals(row.source())
          && GeneratedObligationRow.NO_ROOMS.equals(row.gap())
          && !change.studentIds().contains(row.studentId()))
        byMonth.computeIfAbsent(row.billingMonth(), m -> new ArrayList<>()).add(row);
    var out = new HashMap<GeneratedObligationRow, List<GeneratedObligationRow>>();
    Instant now = clock.instant();
    byMonth.forEach((month, unknown) -> {
      Instant from = month.atStartOfDay(BUSINESS_ZONE).toInstant();
      Instant to = month.plusMonths(1).atStartOfDay(BUSINESS_ZONE).toInstant();
      if (!from.isBefore(now)) {
        unknown.forEach(r -> out.put(r, List.of()));
        return;
      }
      var students = new TreeSet<UUID>();
      unknown.forEach(r -> students.add(r.studentId()));
      var roomsOf = new HashMap<UUID, Set<UUID>>();
      var decided = new HashSet<UUID>();
      for (var batch : batches(students)) {
        var facts = residency.readFacts(batch, from, to, Map.of());
        facts
            .facts()
            .forEach(
                s -> roomsOf.computeIfAbsent(s.studentId(), k -> new TreeSet<>()).add(s.roomId()));
        for (UUID student : batch)
          if (covers(facts.coverage().get(student), from)) decided.add(student);
      }
      Map<UUID, Set<UUID>> typesOf = Map.of();
      Set<UUID> typeKnown = Set.of();
      if (!change.roomTypeIds().isEmpty()) {
        var rooms = new TreeSet<UUID>();
        decided.forEach(st -> rooms.addAll(roomsOf.getOrDefault(st, Set.of())));
        var types = new HashMap<UUID, Set<UUID>>();
        var known = new HashSet<UUID>();
        for (var batch : batches(rooms)) {
          var history = housing.readFacts(batch, from, to, Map.of());
          history
              .segments()
              .forEach(seg ->
                  types.computeIfAbsent(seg.roomId(), k -> new TreeSet<>()).add(seg.roomTypeId()));
          for (UUID room : batch) {
            var c = history.coverage().get(room);
            if (c != null && c.complete()) known.add(room);
          }
        }
        typesOf = types;
        typeKnown = known;
      }
      for (var row : unknown) {
        if (!decided.contains(row.studentId())) continue; // residency incomplete: fail closed
        var rooms = roomsOf.getOrDefault(row.studentId(), Set.of());
        if (!change.roomTypeIds().isEmpty() && !typeKnown.containsAll(rooms)) continue;
        var hits = new LinkedHashMap<String, GeneratedObligationRow>();
        for (UUID room : rooms) {
          if (change.roomIds().contains(room)) hits.putIfAbsent(room + ":", with(row, room, null));
          for (UUID type : typesOf.getOrDefault(room, Set.of()))
            if (change.roomTypeIds().contains(type))
              hits.putIfAbsent(room + ":" + type, with(row, room, type));
        }
        out.put(row, List.copyOf(hits.values()));
      }
    });
    return out;
  }

  /**
   * Ascending batches of at most {@link #BATCH} ids: the FC-6 reader takes at most 1000 rooms, and
   * the residency read binds one parameter per student.
   */
  static List<Set<UUID>> batches(Set<UUID> ids) {
    var out = new ArrayList<Set<UUID>>();
    var current = new TreeSet<UUID>();
    for (UUID id : new TreeSet<>(ids)) {
      current.add(id);
      if (current.size() == BATCH) {
        out.add(current);
        current = new TreeSet<>();
      }
    }
    if (!current.isEmpty()) out.add(current);
    return out;
  }

  /** Complete residency facts from the month's start (they end at now at the latest). */
  private static boolean covers(Coverage coverage, Instant from) {
    return coverage != null && coverage.complete() && !coverage.from().isAfter(from);
  }

  private static GeneratedObligationRow with(GeneratedObligationRow row, UUID room, UUID type) {
    return new GeneratedObligationRow(
        row.source(),
        row.invoiceId(),
        row.monthResultId(),
        row.studentId(),
        row.billingMonth(),
        row.basisRevision(),
        room,
        type,
        null);
  }

  /** The Vietnam month containing {@code at}: a change effective in its last second touches it. */
  static LocalDate firstTouchedMonth(Instant at) {
    return at.atZone(BUSINESS_ZONE).toLocalDate().withDayOfMonth(1);
  }

  /** The first Vietnam month wholly at or after {@code toExclusive}. */
  static LocalDate firstUntouchedMonth(Instant toExclusive) {
    var local = toExclusive.atZone(BUSINESS_ZONE);
    var month = local.toLocalDate().withDayOfMonth(1);
    boolean monthStart =
        local.getDayOfMonth() == 1 && local.toLocalTime().equals(LocalTime.MIDNIGHT);
    return monthStart ? month : month.plusMonths(1);
  }

  private static ObligationConflict conflict(GeneratedObligationRow row) {
    ConflictKind kind =
        switch (row.source()) {
          case "ISSUED" -> ConflictKind.ISSUED_INVOICE;
          case "NO_CHARGE" -> ConflictKind.NO_CHARGE_RESULT;
          default -> throw new IllegalStateException("Unknown generated-obligation source");
        };
    return new ObligationConflict(
        kind,
        Optional.ofNullable(row.invoiceId()),
        row.monthResultId(),
        row.studentId(),
        row.billingMonth(),
        row.basisRevision().toString(),
        Optional.ofNullable(row.roomId()),
        Optional.ofNullable(row.roomTypeId()));
  }
}
