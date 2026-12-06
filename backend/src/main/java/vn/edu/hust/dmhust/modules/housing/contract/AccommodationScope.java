package vn.edu.hust.dmhust.modules.housing.contract;

import java.util.Set;
import java.util.UUID;

/**
 * The buildings an Accommodation Staff member works in (S2-F12 contract C-03; AC-S2-F12-008-04).
 * Callers read it once per request, so a change applies on the member's next request without
 * signing them out. An account without the Accommodation Staff role has an empty scope: removing
 * the role ends its assignments (AC-S2-F12-008-07).
 */
public interface AccommodationScope {

  /**
   * The open building assignments and the scope revision, read in one statement. The revision grows
   * with every change of the account's buildings; it is 0 before the first change.
   */
  record Scope(Set<UUID> buildings, long revision) {

    public Scope {
      buildings = Set.copyOf(buildings);
    }

    public boolean includes(UUID buildingId) {
      return buildings.contains(buildingId);
    }
  }

  /** Committed scope of {@code accountId}; takes no lock. */
  Scope of(UUID accountId);

  /**
   * The scope under a {@code staff_scope FOR SHARE} lock held to the end of the caller's
   * transaction (MANDATORY), so no building change or role removal for the account commits in
   * between. A write that depends on scope rechecks it with this call (07 X-3). Takes the lock at
   * tier {@code staff_building_assignment}: after {@code user_account} and {@code student}, before
   * {@code building}.
   */
  Scope lockedOf(UUID accountId);
}
