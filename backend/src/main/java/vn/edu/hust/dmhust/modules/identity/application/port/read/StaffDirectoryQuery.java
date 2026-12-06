package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.Set;
import java.util.UUID;

/**
 * Staff directory filters (AC-S2-F12-007-02): partial full name and email (already folded), any of
 * the roles, any of the statuses; values in one column combine with OR, columns with AND. When
 * {@code within} is not {@code null}, only those account ids match (the S7 selector's building
 * filter, AC-S2-F12-008-01).
 */
public record StaffDirectoryQuery(
    String fullNameFolded,
    String emailFolded,
    Set<String> roles,
    Set<Boolean> active,
    Set<UUID> within,
    int page,
    int size) {

  public StaffDirectoryQuery {
    roles = Set.copyOf(roles);
    active = Set.copyOf(active);
    within = within == null ? null : Set.copyOf(within);
  }
}
