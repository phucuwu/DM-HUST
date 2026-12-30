package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;

/** Writes {@code clearance_review_item} in the caller's transaction. Rows are never deleted. */
public interface ClearanceReviewItemWriteRepository {

  void create(ClearanceReviewItem item);

  /** The row, locked {@code FOR UPDATE} until the transaction ends; empty when absent. */
  Optional<ClearanceReviewItem> lockById(UUID id);

  /** Whether the clearance has an unresolved item, or already has one for this finance event. */
  boolean hasOpenOrFrom(UUID clearanceId, UUID financeEventId);

  /** Stores the new state of an existing row. */
  void update(ClearanceReviewItem item);
}
