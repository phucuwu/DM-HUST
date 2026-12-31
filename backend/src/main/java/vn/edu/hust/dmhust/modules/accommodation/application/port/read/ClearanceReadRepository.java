package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;

/** Reads clearances and their review items in the caller's transaction, without locks. */
public interface ClearanceReadRepository {

  Optional<ClearanceRow> find(UUID clearanceId);

  /** One page of the clearances of these rooms; a null status does not filter. */
  Page<ClearanceRow> page(Set<UUID> roomIds, Clearance.Status status, Pageable page);

  Optional<ClearanceReviewItemRow> findItem(UUID reviewItemId);

  /** One page of the unresolved items of these rooms whose clearance is still FINAL. */
  Page<ClearanceReviewItemRow> openItems(Set<UUID> roomIds, Pageable page);

  /** When the stay's first bed was held, or its arrival when that was earlier. */
  Instant startOf(UUID stayId);

  /** The student's stays with a clearance that is not VOID, in ascending id. */
  List<UUID> staysWithClearanceOf(UUID studentAccountId);

  /** Which of these students have a stay with a clearance that is not VOID. */
  Set<UUID> studentsWithClearance(Set<UUID> studentAccountIds);

  /**
   * Students with a PENDING clearance never evaluated, or last evaluated before {@code before}; the
   * longest waiting first. The list ends at {@code limit}, or later when more clearances were never
   * evaluated.
   */
  List<UUID> studentsToEvaluate(Instant before, int limit);

  /** The room of each known clearance; unknown ids are absent. */
  Map<UUID, UUID> roomsOf(Collection<UUID> clearanceIds);
}
