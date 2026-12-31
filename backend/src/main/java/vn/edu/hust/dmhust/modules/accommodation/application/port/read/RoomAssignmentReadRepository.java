package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;

/** Reads room assignments in the caller transaction. */
public interface RoomAssignmentReadRepository {

  /** Whether a checked-in or current allocated assignment blocks making the room inactive. */
  boolean blocksInactive(UUID roomId, LocalDate today);

  /**
   * Whether an ALLOCATED or CHECKED_IN assignment of the student reserves an instant of {@code
   * [from, until)} (contract C-13).
   */
  boolean overlapsStay(UUID studentAccountId, Instant from, Instant until);

  /**
   * The ALLOCATED and CHECKED_IN assignments of the room that count at or after {@code from}: those
   * whose reservation ends later, and every CHECKED_IN one, which may be an overstay.
   */
  List<RoomReservation> reservationsOf(UUID roomId, Instant from);

  /**
   * The reservation intervals of these students that no new assignment may overlap: every row but a
   * CANCELLED or REVERSED one, exactly what the exclusion constraint counts. A student without one
   * is absent.
   */
  Map<UUID, List<ReservationInterval>> reservedBy(Collection<UUID> studentAccountIds);

  /**
   * The room the student holds on {@code today} (RES §1.4): the room they live in, also past the
   * expected end, else the room of an ALLOCATED assignment whose dates include {@code today}.
   */
  Optional<UUID> currentRoomOf(UUID studentAccountId, LocalDate today);

  /** The assignment when it belongs to {@code studentAccountId}; empty otherwise. */
  Optional<OwnAssignmentRow> findOwn(UUID assignmentId, UUID studentAccountId);

  /** The student's own assignment that the residency event is about, if any. */
  Optional<OwnAssignmentRow> findOwnByEvent(UUID eventId, UUID studentAccountId);

  /**
   * One page of the student's assignments. Sort keys: {@code startDate}, {@code createdAt} and
   * {@code id}; any other key is refused with {@link IllegalArgumentException}.
   */
  Page<OwnAssignmentRow> pageOwn(UUID studentAccountId, Pageable page);

  /**
   * The room of each known assignment among {@code assignmentIds}; unknown ids are absent. An empty
   * collection answers an empty map without a query.
   */
  Map<UUID, UUID> roomsOf(Collection<UUID> assignmentIds);
}
