package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Building assignments of Accommodation Staff (S2-F12 slice S7). Every change first takes {@link
 * #lockScope}; assignments are never deleted, only ended.
 */
public interface StaffScopeWriteRepository {

  /** End reason when an Accommodation Staff member removes the building. */
  String REMOVED = "REMOVED";

  /** End reason when the account loses the Accommodation Staff role (AC-S2-F12-008-07). */
  String ROLE_REMOVED = "ROLE_REMOVED";

  /**
   * Creates the account's {@code staff_scope} row if missing and locks it {@code FOR UPDATE} until
   * the transaction ends; returns its current revision.
   */
  long lockScope(UUID accountId);

  /** The buildings of the account's open assignments; call under {@link #lockScope}. */
  Set<UUID> openBuildings(UUID accountId);

  /**
   * The ids among {@code buildingIds} of buildings that exist; deleted buildings count only when
   * {@code includeDeleted} (a deleted building can still be removed from a staff member).
   */
  Set<UUID> existingBuildings(Collection<UUID> buildingIds, boolean includeDeleted);

  /** Opens one assignment per building. */
  void assign(UUID accountId, Collection<UUID> buildingIds, UUID actor, Instant at);

  /** Ends the open assignments of those buildings; returns how many ended. */
  int end(UUID accountId, Collection<UUID> buildingIds, UUID actor, Instant at, String reason);

  /** Ends every open assignment of the account; returns how many ended. */
  int endAll(UUID accountId, UUID actor, Instant at, String reason);

  /** Advances the scope revision; returns the new value. Call under {@link #lockScope}. */
  long advance(UUID accountId);
}
