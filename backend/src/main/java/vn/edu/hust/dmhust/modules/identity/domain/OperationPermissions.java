package vn.edu.hust.dmhust.modules.identity.domain;

import static vn.edu.hust.dmhust.modules.identity.api.Operation.*;

import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import vn.edu.hust.dmhust.modules.identity.api.Operation;

/**
 * The role-to-operation map (US-S1-F02-005). Sources: {@code
 * backend/docs/ba/access-control-matrix.md} (reconciled operation grants), {@code
 * 01-ba-decisions.md} Q-08 and §4.2 to §4.3, DEC BQ-29b and BQ-27c. An account's permissions are
 * the union of its roles' (BR-AUTH-49, 54). System Administrator inherits no housing or
 * accommodation permission, and Student holds no staff or administrator operation (BR-AUTH-04).
 */
// TRACE: US-S1-F02-005 AC-S1-F02-005-01 AC-S1-F02-005-03 AC-S1-F02-005-04
// TRACE: US-S1-F02-005 AC-S1-F02-005-05 BR-AUTH-04 BR-AUTH-49
public final class OperationPermissions {

  private static final Map<RoleCode, Set<Operation>> GRANTS = new EnumMap<>(RoleCode.class);

  static {
    GRANTS.put(
        RoleCode.HOUSING_MANAGER,
        EnumSet.of(
            ROOM_CREATE,
            ROOM_UPDATE_METADATA,
            ROOM_CHANGE_STATUS,
            ROOM_TYPE_CREATE,
            ROOM_TYPE_EDIT,
            ROOM_TYPE_REVISE_CAPACITY,
            ROOM_TYPE_SCHEDULE_RENT,
            ROOM_TYPE_CHANGE_ACTIVATION,
            ROOM_SCHEDULE_TYPE_REASSIGNMENT,
            BUILDING_MANAGE,
            BUILDING_ROOM_DIRECTORY_READ,
            ROOM_TYPE_DETAILS_READ,
            CURRENT_RENT_READ,
            RENT_HISTORY_READ,
            CAPACITY_HISTORY_READ,
            ROOM_RENT_HISTORY_READ,
            ROOM_CAPACITY_HISTORY_READ,
            OCCUPANCY_DASHBOARD_READ,
            ROOM_AUDIT_READ,
            STUDENT_SEARCH,
            STUDENT_PROFILE_REVIEW));
    GRANTS.put(
        RoleCode.ACCOMMODATION_STAFF,
        EnumSet.of(
            ACCOMMODATION_APPLICATION_REVIEW,
            ROOM_ALLOCATE,
            CHECK_IN_RECORD,
            CHECK_OUT_RECORD,
            BUILDING_ROOM_DIRECTORY_READ,
            ROOM_TYPE_DETAILS_READ,
            CURRENT_RENT_READ,
            ROOM_RENT_HISTORY_READ,
            ROOM_CAPACITY_HISTORY_READ,
            OCCUPANCY_DASHBOARD_READ,
            STUDENT_SEARCH));
    GRANTS.put(
        RoleCode.FINANCE_STAFF,
        EnumSet.of(
            BUILDING_ROOM_DIRECTORY_READ,
            ROOM_TYPE_DETAILS_READ,
            CURRENT_RENT_READ,
            RENT_HISTORY_READ,
            STUDENT_SEARCH));
    GRANTS.put(
        RoleCode.MAINTENANCE_STAFF, EnumSet.of(BUILDING_ROOM_DIRECTORY_READ, STUDENT_SEARCH));
    GRANTS.put(RoleCode.SYSTEM_ADMINISTRATOR, EnumSet.of(ACCOUNT_AUDIT_READ, PASSWORD_RESET));
    GRANTS.put(RoleCode.STUDENT, EnumSet.noneOf(Operation.class));
  }

  // TRACE: US-S1-F02-005 AC-S1-F02-005-01 AC-S1-F02-005-03 AC-S1-F02-005-04
  // TRACE: US-S1-F02-005 AC-S1-F02-005-05 BR-AUTH-04 BR-AUTH-49
  private OperationPermissions() {}

  /** The operations of one role alone. */
  public static Set<Operation> of(RoleCode role) {
    return Set.copyOf(GRANTS.get(role));
  }

  /** The union over {@code roles}. */
  public static Set<Operation> union(Collection<RoleCode> roles) {
    Set<Operation> all = EnumSet.noneOf(Operation.class);
    for (RoleCode role : roles) {
      all.addAll(GRANTS.get(role));
    }
    return all;
  }

  // TRACE: US-S1-F02-005 AC-S1-F02-005-04 AC-S1-F02-005-05 AC-S1-F02-005-06
  public static boolean allows(Collection<RoleCode> roles, Operation operation) {
    return union(roles).contains(operation);
  }
}
