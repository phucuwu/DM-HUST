package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Reads room assignments in the caller transaction. */
public interface RoomAssignmentReadRepository {

  /** Whether a checked-in or current allocated assignment blocks making the room inactive. */
  boolean blocksInactive(UUID roomId, LocalDate today);

  /** The assignment when it belongs to {@code studentAccountId}; empty otherwise. */
  Optional<OwnAssignmentRow> findOwn(UUID assignmentId, UUID studentAccountId);

  /**
   * One page of the student's assignments. Sort keys: {@code startDate}, {@code createdAt} and
   * {@code id}; any other key is refused with {@link IllegalArgumentException}.
   */
  Page<OwnAssignmentRow> pageOwn(UUID studentAccountId, Pageable page);
}
