package vn.edu.hust.dmhust.modules.housing.application.room;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RentHistoryRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomRentHistoryReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeHistoryRow;
import vn.edu.hust.dmhust.modules.housing.contract.EffectiveHousingHistory;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * FC-6: the effective room-type and rent history of rooms, over housing's existing immutable rows.
 * No permission check of its own (a trusted module read), joins the caller's transaction and takes
 * no lock. See {@link EffectiveHousingHistory} for the rules.
 */
@Service
public class ReadRoomRentHistoryHandler implements EffectiveHousingHistory {

  /** Prefix of every revision; a new digest layout gets a new prefix. */
  static final String REVISION_PREFIX = "housing-v1:";

  private final RoomRentHistoryReadRepository history;
  private final BusinessCalendar calendar;

  public ReadRoomRentHistoryHandler(
      RoomRentHistoryReadRepository history, BusinessCalendar calendar) {
    this.history = history;
    this.calendar = calendar;
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14
  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-03 BR-RT-15 BR-RT-16
  @Override
  @Transactional(readOnly = true)
  public RoomHistory read(
      Set<UUID> roomIds, Instant from, Instant toExclusive, Map<UUID, String> expectedRevisions) {
    if (!from.isBefore(toExclusive)) {
      throw new IllegalArgumentException("from must be before toExclusive");
    }
    if (roomIds.size() > MAX_ROOMS) {
      throw new IllegalArgumentException("Too many rooms in one housing history read");
    }
    if (roomIds.isEmpty()) {
      return new RoomHistory(List.of(), Map.of(), Map.of());
    }
    Set<UUID> rooms = history.existingRooms(roomIds);
    Map<UUID, List<RoomTypeHistoryRow>> associations = new HashMap<>();
    Set<UUID> types = new HashSet<>();
    for (RoomTypeHistoryRow row : history.associations(rooms)) {
      associations.computeIfAbsent(row.roomId(), id -> new ArrayList<>()).add(row);
      types.add(row.roomTypeId());
    }
    Map<UUID, List<RentHistoryRow>> rents = new HashMap<>();
    for (RentHistoryRow row : history.rentPrices(types)) {
      rents.computeIfAbsent(row.roomTypeId(), id -> new ArrayList<>()).add(row);
    }
    associations
        .values()
        .forEach(l -> l.sort(Comparator.comparing(RoomTypeHistoryRow::effectiveFrom)));
    rents.values().forEach(l -> l.sort(Comparator.comparing(RentHistoryRow::effectiveFrom)));

    List<Segment> segments = new ArrayList<>();
    Map<UUID, Set<Problem>> problems = new LinkedHashMap<>();
    Map<UUID, String> revisions = new HashMap<>();
    for (UUID room : roomIds.stream().sorted().toList()) {
      Set<Problem> found = EnumSet.noneOf(Problem.class);
      problems.put(room, found);
      StringBuilder basis = new StringBuilder("room:").append(room);
      List<Draft> drafts = new ArrayList<>();
      if (!rooms.contains(room)) {
        found.add(Problem.MISSING);
      } else {
        List<RoomTypeHistoryRow> rows = associations.getOrDefault(room, List.of());
        if (rows.isEmpty()) {
          found.add(Problem.INCONSISTENT);
        }
        trace(rows, rents, from, toExclusive, basis, drafts, found);
      }
      String revision = digest(basis);
      revisions.put(room, revision);
      String expected = expectedRevisions.get(room);
      if (expected != null && !expected.equals(revision)) {
        found.add(Problem.REVISION_MISMATCH);
      }
      for (Draft d : drafts) {
        segments.add(
            new Segment(
                room,
                d.association().roomTypeId(),
                d.from(),
                d.to(),
                d.rent().monthlyRent(),
                later(d.association().recordedAt(), d.rent().recordedAt()),
                revision,
                d.association().id(),
                d.rent().id()));
      }
    }
    if (!roomIds.containsAll(expectedRevisions.keySet())) {
      // Nothing says which requested room it was meant for, so no room is reported complete.
      problems.values().forEach(p -> p.add(Problem.MISSING));
    }
    Map<UUID, Coverage> coverage = new HashMap<>();
    problems.forEach((room, p) -> coverage.put(room, new Coverage(p.isEmpty(), p)));
    return new RoomHistory(segments, coverage, revisions);
  }

  /**
   * Splits {@code [from, to)} by association, then by the rent in force for its type. Before the
   * first association the room did not exist, which is not a gap.
   */
  private void trace(
      List<RoomTypeHistoryRow> rows,
      Map<UUID, List<RentHistoryRow>> rents,
      Instant from,
      Instant to,
      StringBuilder basis,
      List<Draft> drafts,
      Set<Problem> found) {
    for (int i = 0; i < rows.size(); i++) {
      RoomTypeHistoryRow association = rows.get(i);
      Instant start = max(start(association.effectiveFrom()), from);
      Instant end = i + 1 < rows.size() ? min(start(rows.get(i + 1).effectiveFrom()), to) : to;
      if (!start.isBefore(end)) {
        continue;
      }
      basis
          .append("|a:")
          .append(association.id())
          .append(':')
          .append(association.roomTypeId())
          .append(':')
          .append(association.effectiveFrom());
      List<RentHistoryRow> prices = rents.getOrDefault(association.roomTypeId(), List.of());
      Instant cursor = start;
      for (int j = 0; j < prices.size(); j++) {
        RentHistoryRow rent = prices.get(j);
        Instant lo = max(start(rent.effectiveFrom()), start);
        Instant hi =
            j + 1 < prices.size() ? min(start(prices.get(j + 1).effectiveFrom()), end) : end;
        if (!lo.isBefore(hi)) {
          continue;
        }
        if (lo.isAfter(cursor)) {
          found.add(Problem.INCONSISTENT); // The type had no rent in force before this one.
        }
        basis
            .append("|r:")
            .append(rent.id())
            .append(':')
            .append(rent.monthlyRent())
            .append(':')
            .append(rent.effectiveFrom());
        drafts.add(new Draft(association, rent, lo, hi));
        cursor = hi;
      }
      if (cursor.isBefore(end)) {
        found.add(Problem.INCONSISTENT);
      }
    }
  }

  private Instant start(LocalDate date) {
    return date.atStartOfDay(calendar.zone()).toInstant();
  }

  private static Instant max(Instant a, Instant b) {
    return a.isAfter(b) ? a : b;
  }

  private static Instant min(Instant a, Instant b) {
    return a.isBefore(b) ? a : b;
  }

  private static Instant later(Instant a, Instant b) {
    return max(a, b);
  }

  private static String digest(CharSequence basis) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256")
              .digest(basis.toString().getBytes(StandardCharsets.UTF_8));
      return REVISION_PREFIX + HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }

  private record Draft(
      RoomTypeHistoryRow association, RentHistoryRow rent, Instant from, Instant to) {}
}
