package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.Set;

/**
 * Staff directory filters (AC-S2-F12-007-02): partial full name and email (already folded), any of
 * the roles, any of the statuses; values in one column combine with OR, columns with AND.
 */
public record StaffDirectoryQuery(
    String fullNameFolded,
    String emailFolded,
    Set<String> roles,
    Set<Boolean> active,
    int page,
    int size) {

  public StaffDirectoryQuery {
    roles = Set.copyOf(roles);
    active = Set.copyOf(active);
  }
}
