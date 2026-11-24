package vn.edu.hust.dmhust.modules.student.application;

import java.util.EnumSet;
import java.util.Set;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.StaffRole;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Visibility;

/** The caller's staff roles, read through identity's API by name, and what they see. */
public final class StaffAccess {

  private StaffAccess() {}

  public static Set<StaffRole> rolesOf(CurrentAccount account) {
    Set<StaffRole> roles = EnumSet.noneOf(StaffRole.class);
    if (account.isStudent()) {
      return roles;
    }
    for (StaffRole role : StaffRole.values()) {
      if (account.hasRole(role.name())) {
        roles.add(role);
      }
    }
    return roles;
  }

  public static Visibility visibilityOf(CurrentAccount account) {
    return ProfileVisibility.forStaff(rolesOf(account));
  }
}
