package vn.edu.hust.dmhust.modules.housing.contract;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The effective room-type and rent history of rooms over a half-open interval (FC-6 in {@code
 * specs/014-s2-allocation-residency/contracts/dependency-contracts.md}; F15-P00-02). Finance adapts
 * it to its {@code EffectiveHousingFactsPort}: housing cannot implement that port itself without a
 * module cycle, since Finance already reads {@code housing.contract}.
 *
 * <p>The answer is read from housing's existing immutable rows, {@code room_type_association} and
 * {@code room_type_rent_price}; a later schedule never replaces an earlier rate. Housing dates are
 * business dates: every boundary is 00:00 in the business zone ({@code Asia/Ho_Chi_Minh} by
 * default). The read joins the caller's transaction, or opens a read-only one, and takes no lock.
 */
public interface EffectiveHousingHistory {

  /** Largest number of rooms in one read. */
  int MAX_ROOMS = 1000;

  /**
   * Each requested room's segments in {@code [from, toExclusive)}, sorted by room and start, with
   * coverage and revision keyed by room.
   *
   * <ul>
   *   <li>Before its first association the room did not exist: no segment, and not a gap.
   *   <li>An unknown room is {@code MISSING}. A room with no association, or a span where its type
   *       has no rent in force, is {@code INCONSISTENT}.
   *   <li>A revision is a digest of the association and rent rows that decide the interval, so any
   *       housing change inside the interval changes it and a change outside does not. An expected
   *       revision that differs marks its room {@code REVISION_MISMATCH}; the current facts are
   *       still returned. An expected room that was not requested marks every room {@code MISSING}.
   * </ul>
   *
   * @throws IllegalArgumentException when {@code toExclusive} is not after {@code from}, or more
   *     than {@link #MAX_ROOMS} rooms are requested
   */
  RoomHistory read(
      Set<UUID> roomIds, Instant from, Instant toExclusive, Map<UUID, String> expectedRevisions);

  /** Why a room's history is not complete. */
  enum Problem {
    MISSING,
    REVISION_MISMATCH,
    INCONSISTENT
  }

  /** The answer for every requested room. */
  record RoomHistory(
      List<Segment> segments, Map<UUID, Coverage> coverage, Map<UUID, String> revisions) {
    public RoomHistory {
      segments = List.copyOf(segments);
      coverage = Map.copyOf(coverage);
      revisions = Map.copyOf(revisions);
    }
  }

  /** Whether the room's facts cover the whole requested interval. */
  record Coverage(boolean complete, Set<Problem> problems) {
    public Coverage {
      problems = Set.copyOf(problems);
      if (complete != problems.isEmpty()) {
        throw new IllegalArgumentException("Inconsistent coverage");
      }
    }
  }

  /**
   * One span with a single room type and a single monthly rent in whole VND. {@code recordedAt} is
   * the later creation time of its two source rows; {@code revision} is the room's revision.
   */
  record Segment(
      UUID roomId,
      UUID roomTypeId,
      Instant from,
      Instant toExclusive,
      long monthlyRentVnd,
      Instant recordedAt,
      String revision,
      UUID associationId,
      UUID rentPriceId) {
    public Segment {
      Objects.requireNonNull(roomId, "roomId");
      Objects.requireNonNull(roomTypeId, "roomTypeId");
      Objects.requireNonNull(recordedAt, "recordedAt");
      Objects.requireNonNull(associationId, "associationId");
      Objects.requireNonNull(rentPriceId, "rentPriceId");
      if (!toExclusive.isAfter(from) || revision.isBlank() || monthlyRentVnd < 0) {
        throw new IllegalArgumentException("Invalid housing segment");
      }
    }
  }
}
