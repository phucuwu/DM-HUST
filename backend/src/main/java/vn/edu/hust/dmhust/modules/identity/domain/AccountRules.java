package vn.edu.hust.dmhust.modules.identity.domain;

import java.util.Collection;

/**
 * Account invariants that every creation path checks before writing (US-S1-F02-006; ERD1 §12). The
 * database enforces the same through the composite classification keys of {@code account_role} and
 * {@code student}; these checks reject earlier, and with a reason, instead of relying on a
 * constraint error.
 */
// TRACE: US-S1-F02-006 AC-S1-F02-006-01 AC-S1-F02-006-03 AC-S1-F02-006-05
// TRACE: US-S1-F02-006 BR-AUTH-43 BR-AUTH-53 BR-AUTH-55 BR-AUTH-58 BR-AUTH-59
public final class AccountRules {

  /** A broken account invariant; never silently ignored. */
  public static final class Violation extends RuntimeException {
    Violation(String message) {
      super(message);
    }
  }

  private AccountRules() {}

  /** A Student holds only the Student role; Staff hold only staff roles (BR-AUTH-53, 55). */
  public static void requireCompatible(Classification classification, RoleCode role) {
    if (role.classification() != classification) {
      throw new Violation(
          "The role " + role + " cannot be held by a " + classification + " account");
    }
  }

  /** An account is created with at least one role, all compatible (BR-AUTH-43, 56). */
  public static void requireRolesForCreation(
      Classification classification, Collection<RoleCode> roles) {
    if (roles == null || roles.isEmpty()) {
      throw new Violation("An account must be created with at least one role");
    }
    for (RoleCode role : roles) {
      requireCompatible(classification, role);
    }
  }

  /** The classification never changes (BR-AUTH-58, 59): a change is an error, not a no-op. */
  public static void requireUnchanged(Classification current, Classification requested) {
    if (requested != null && requested != current) {
      throw new Violation("The classification of an account cannot be changed");
    }
  }
}
