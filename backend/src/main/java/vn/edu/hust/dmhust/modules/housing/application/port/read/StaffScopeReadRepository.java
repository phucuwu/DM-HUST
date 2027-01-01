package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Reads of Accommodation Staff building scope (S2-F12 slice S7). */
public interface StaffScopeReadRepository {

  /** Open assignments and revision in one statement; revision 0 when the account has no row. */
  StaffScopeRow scopeOf(UUID accountId);

  /**
   * Locks the account's {@code staff_scope} row {@code FOR SHARE}, when it exists, then reads the
   * scope; the caller's transaction holds the lock to its end. A scope with buildings is only ever
   * returned locked.
   *
   * @throws RuntimeException when the account has open assignments but no {@code staff_scope} row,
   *     which only data written outside the application can cause
   */
  StaffScopeRow lockedScopeOf(UUID accountId);

  /** The open assignments of these accounts, ordered by building code. */
  List<StaffAssignmentRow> assignmentsOf(Collection<UUID> accountIds);

  /** The accounts with an open assignment to any of these buildings. */
  Set<UUID> assignedTo(Collection<UUID> buildingIds);
}
