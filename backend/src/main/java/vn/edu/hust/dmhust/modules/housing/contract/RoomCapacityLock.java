package vn.edu.hust.dmhust.modules.housing.contract;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Locks rooms and reads the facts a reservation needs: contract C-06 of S2-F14 ({@code
 * specs/014-s2-allocation-residency/contracts/dependency-contracts.md}; written by D in housing
 * under 03-approval-record-s2-f14 L-13, design accepted in 05-approval-record-s2-f14 L-17).
 *
 * <p>Housing answers from its own tables and never calls back into the caller. Unknown rooms are
 * absent from the answer. Housing dates are business dates; every segment starts at 00:00 business
 * time.
 */
public interface RoomCapacityLock {

  /**
   * Locks, inside the caller's transaction (MANDATORY), the rooms' buildings {@code FOR SHARE},
   * then every room type they are associated with during {@code [from, until)} {@code FOR SHARE},
   * then the rooms {@code FOR NO KEY UPDATE}, each tier in ascending id, and reads the facts
   * afterwards. No status, type or reservation change of these rooms commits before the caller's
   * transaction ends.
   *
   * <p>A row that only references a room, such as an invoice line, does not wait for this lock. A
   * writer whose row depends on the room's status, type or free beds must therefore take this lock
   * itself; the foreign key alone does not make it wait.
   *
   * @throws org.springframework.dao.PessimisticLockingFailureException when a lock wait times out,
   *     or a room got another type while its lock was awaited; the caller's transaction must end
   * @throws IllegalArgumentException when {@code until} is not after {@code from}
   */
  RoomCapacityFacts lock(Set<UUID> roomIds, Instant from, Instant until);

  /**
   * The same facts without any lock: for lists, or for a wider interval of rooms the caller has
   * already locked. Joins the caller's transaction, or opens a read-only one.
   *
   * @throws IllegalArgumentException when {@code until} is not after {@code from}
   */
  RoomCapacityFacts read(Set<UUID> roomIds, Instant from, Instant until);

  /** The facts of each known room. */
  record RoomCapacityFacts(Map<UUID, RoomFacts> rooms) {
    public RoomCapacityFacts {
      rooms = Map.copyOf(rooms);
    }
  }

  /**
   * One room over the requested interval.
   *
   * @param status {@code AVAILABLE}, {@code UNDER_MAINTENANCE} or {@code INACTIVE}, now
   * @param types the room's type over the interval, in time order; no segment before the room's
   *     first type
   * @param capacity the bed capacity over the interval, in time order, with the same gaps
   */
  record RoomFacts(
      UUID roomId,
      UUID buildingId,
      String status,
      List<TypeSegment> types,
      List<CapacitySegment> capacity) {
    public RoomFacts {
      Objects.requireNonNull(roomId, "roomId");
      types = List.copyOf(types);
      capacity = List.copyOf(capacity);
    }
  }

  /** A type during {@code [from, until)}; {@code status} is the type's status now. */
  record TypeSegment(UUID roomTypeId, String status, Instant from, Instant until) {}

  /** A bed capacity during {@code [from, until)}. */
  record CapacitySegment(int beds, Instant from, Instant until) {}
}
