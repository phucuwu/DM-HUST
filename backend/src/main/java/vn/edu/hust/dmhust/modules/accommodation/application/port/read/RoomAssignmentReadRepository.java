package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Reads room assignments in the caller transaction. */
public interface RoomAssignmentReadRepository {

  /** Whether a checked-in or current allocated assignment blocks making the room inactive. */
  boolean blocksInactive(UUID roomId, LocalDate today);

  /**
   * Whether an ALLOCATED or CHECKED_IN assignment of the student shares a day with {@code [start,
   * endInclusive]} (contract C-13).
   */
  boolean overlapsStay(UUID studentAccountId, LocalDate start, LocalDate endInclusive);

  /** The assignment when it belongs to {@code studentAccountId}; empty otherwise. */
  Optional<OwnAssignmentRow> findOwn(UUID assignmentId, UUID studentAccountId);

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
