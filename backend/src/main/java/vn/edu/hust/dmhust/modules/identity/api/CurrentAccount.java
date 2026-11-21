package vn.edu.hust.dmhust.modules.identity.api;

import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;

/**
 * The signed-in account of the current request. Roles are read from {@code account_role} on every
 * request, never from token claims, so a revoked role takes effect immediately (FND-45).
 */
// TRACE: US-S1-F02-005 AC-S1-F02-005-01
public record CurrentAccount(
    UUID accountId,
    UUID sessionId,
    Classification classification,
    Set<RoleCode> roles,
    boolean mustChangePassword) {

  public CurrentAccount {
    roles = Set.copyOf(roles);
  }

  public boolean hasRole(RoleCode role) {
    return roles.contains(role);
  }
}
