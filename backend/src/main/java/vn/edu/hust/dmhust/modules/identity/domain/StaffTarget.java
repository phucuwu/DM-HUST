package vn.edu.hust.dmhust.modules.identity.domain;

import java.util.Set;

/** An account read under {@code user_account FOR UPDATE} for a role change (S2-F12 slice S6). */
public record StaffTarget(Classification classification, boolean active, Set<RoleCode> roles) {

  public StaffTarget {
    roles = Set.copyOf(roles);
  }
}
