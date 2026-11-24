package vn.edu.hust.dmhust.modules.identity.contract;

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

  /**
   * For modules that see identity only through its API (research B6): {@code roleCode} is a {@code
   * RoleCode} name such as {@code HOUSING_MANAGER}.
   */
  public boolean hasRole(String roleCode) {
    return roles.stream().anyMatch(r -> r.name().equals(roleCode));
  }

  /** Whether the account is classified Student (not Staff). */
  public boolean isStudent() {
    return classification == Classification.STUDENT;
  }
}
