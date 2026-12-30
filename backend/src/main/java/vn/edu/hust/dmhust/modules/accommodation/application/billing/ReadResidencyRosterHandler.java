package vn.edu.hust.dmhust.modules.accommodation.application.billing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyFactsReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyFactsReadRepository.StayFact;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRoster;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyRosterPort;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencySegment;

/**
 * Contract C-09's room roster (FC-5 full-room scope): every resident segment of the given rooms,
 * whoever the student is. It has no permission check of its own, joins the caller's transaction and
 * takes no lock.
 *
 * <p>Segments are built exactly as C-09 builds them ({@link ReadResidencyFactsHandler}). Coverage
 * and revisions are keyed by room. The future is not known, so the facts and the coverage end now
 * at the latest; a period that has not begun is {@code MISSING}. A room's revision is a digest of
 * the room and of every stay (id, revision) and assignment that holds or occupies it in the period:
 * any residency event on such a stay, or a stay that starts or stops touching the room, changes it.
 * A room with complete coverage and no segment had no resident in the period.
 */
@Service
public class ReadResidencyRosterHandler implements ResidencyRosterPort {

  static final String REVISION_PREFIX = "room-roster-v1:";
  private static final int MAX_ROOMS = 1_000;

  private final ResidencyFactsReadRepository stays;
  private final Clock clock;

  public ReadResidencyRosterHandler(ResidencyFactsReadRepository stays, Clock clock) {
    this.stays = stays;
    this.clock = clock;
  }

  // TRACE: US-S2-F15-005 AC-S2-F15-005-01 AC-S2-F15-005-03
  @Override
  @Transactional(readOnly = true)
  public ResidencyRoster readRoster(Set<UUID> roomIds, Instant from, Instant toExclusive) {
    if (!from.isBefore(toExclusive)) {
      throw new IllegalArgumentException("from must be before toExclusive");
    }
    if (roomIds.size() > MAX_ROOMS) {
      throw new IllegalArgumentException("Too many rooms in one roster read");
    }
    if (roomIds.isEmpty()) {
      return new ResidencyRoster(List.of(), Map.of(), Map.of());
    }
    Instant now = clock.instant();
    boolean future = !now.isAfter(from);
    Instant until = future || now.isAfter(toExclusive) ? toExclusive : now;
    Map<UUID, List<String>> members = new HashMap<>();
    roomIds.forEach(room -> members.put(room, new ArrayList<>()));
    List<ResidencySegment> segments = new ArrayList<>();
    if (!future) {
      for (StayFact fact : stays.factsIn(roomIds, from, until)) {
        List<String> room = members.get(fact.residence().roomId());
        if (room == null) {
          throw new IllegalStateException("Roster row of a room that was not asked for");
        }
        room.add(fact.stayId() + ":" + fact.revision() + ":" + fact.residence().assignmentId());
        ReadResidencyFactsHandler.addSegments(segments, fact, from, until);
      }
    }
    Map<UUID, Coverage> coverage = new HashMap<>();
    Map<UUID, String> revisions = new HashMap<>();
    for (Map.Entry<UUID, List<String>> room : members.entrySet()) {
      Set<SourceProblem> problems =
          future ? EnumSet.of(SourceProblem.MISSING) : EnumSet.noneOf(SourceProblem.class);
      coverage.put(room.getKey(), new Coverage(problems.isEmpty(), problems, from, until));
      revisions.put(room.getKey(), revision(room.getKey(), room.getValue()));
    }
    return new ResidencyRoster(segments, coverage, revisions);
  }

  private static String revision(UUID room, List<String> members) {
    StringBuilder text = new StringBuilder("C-09-ROOM-ROSTER:v1\n").append(room);
    for (String member : new TreeSet<>(members)) {
      text.append('\n').append(member);
    }
    try {
      return REVISION_PREFIX
          + HexFormat.of()
              .formatHex(
                  MessageDigest.getInstance("SHA-256")
                      .digest(text.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }
}
