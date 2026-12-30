package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Room-scoped residency read (C-09 room roster, FC-5 full-room scope): every resident segment of
 * the given rooms in a half-open period, whoever the student is, including students that a billing
 * run did not select. Declared by Finance, implemented by accommodation.
 *
 * <p>Segments have the same shape and meaning as C-09's ({@link ResidencyFactsPort}): {@code
 * CheckedIn} from the arrival to the recorded checkout, {@code Allocated} with {@code heldPlace}
 * for the bed held before that arrival; reversed moves are left out, an assignment without an
 * arrival belongs to no stay and is left out. Coverage and revisions are keyed by <b>room</b>; a
 * room revision changes whenever a stay that holds or occupies the room in the period changes, or a
 * stay starts or stops touching the room in it. {@link ResidencyFactsPort} keeps its own stay-keyed
 * revisions.
 *
 * <p>A pure read: the producer joins the caller's transaction and takes no lock, so a caller in the
 * Finance tier may call it after its guards. A caller that did not guard every resident of a room
 * pins the room revision and reads it again before writing (FC-2, record 31).
 */
public interface ResidencyRosterPort {
  ResidencyRoster readRoster(Set<UUID> roomIds, Instant from, Instant toExclusive);
}
