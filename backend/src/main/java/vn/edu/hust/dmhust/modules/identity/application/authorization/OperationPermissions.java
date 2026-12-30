package vn.edu.hust.dmhust.modules.identity.application.authorization;

import static vn.edu.hust.dmhust.modules.identity.contract.Operation.*;

import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;

/**
 * The role-to-operation map (US-S1-F02-005). Sources: {@code
 * backend/docs/ba/access-control-matrix.md} (reconciled operation grants), {@code
 * 01-ba-decisions.md} Q-08 and §4.2 to §4.3, DEC BQ-29b and BQ-27c, and the S1-F03 field matrix and
 * profile processes (specs/003-student-accounts, approved D-1a, K-3). An account's permissions are
 * the union of its roles' (BR-AUTH-49, 54). System Administrator inherits no housing or
 * accommodation permission, and Student holds no staff or administrator operation (BR-AUTH-04).
 */
// TRACE: US-S1-F02-005 AC-S1-F02-005-01 AC-S1-F02-005-03 AC-S1-F02-005-04
// TRACE: US-S1-F02-005 AC-S1-F02-005-05 BR-AUTH-04 BR-AUTH-49
// TRACE: US-S1-F03-004 AC-S1-F03-004-04 AC-S1-F03-005-04 AC-S1-F03-003-03 BR-AUTH-25 BR-AUTH-36
// TRACE: US-S2-F12-009 AC-S2-F12-009-01 US-S2-F12-012 AC-S2-F12-012-01 BR-AUTH-195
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
            STUDENT_PROFILE_READ));
    GRANTS.put(
        RoleCode.ACCOMMODATION_STAFF,
        EnumSet.of(
            ACCOMMODATION_APPLICATION_REVIEW,
            ROOM_ALLOCATE,
            CHECK_IN_RECORD,
            CHECK_OUT_RECORD,
            ACCOMMODATION_INTAKE_MANAGE,
            ACCOMMODATION_APPEAL_REVIEW,
            ROOM_TRANSFER,
            ASSIGNMENT_CANCELLATION_DECIDE,
            ASSIGNMENT_CANCEL,
            RESIDENCY_CORRECT,
            NO_SHOW_LIST_READ,
            CLEARANCE_READ,
            CLEARANCE_REVIEW_RESOLVE,
            ASSIGNMENT_READ,
            STAFF_BUILDING_ASSIGN,
            BUILDING_ROOM_DIRECTORY_READ,
            ROOM_TYPE_DETAILS_READ,
            CURRENT_RENT_READ,
            ROOM_RENT_HISTORY_READ,
            ROOM_CAPACITY_HISTORY_READ,
            OCCUPANCY_DASHBOARD_READ,
            STUDENT_SEARCH,
            STUDENT_PROFILE_READ,
            // S2-F12 slice S8 (AC-S2-F12-009-01; [DEC12] L-1): profile review moved here from
            // Housing Manager.
            STUDENT_PROFILE_REVIEW,
            ACCOMMODATION_AUDIT_READ,
            ACCOMMODATION_NOTICE_FAILURE_MANAGE));
    GRANTS.put(
        RoleCode.FINANCE_STAFF,
        EnumSet.of(
            BUILDING_ROOM_DIRECTORY_READ,
            ROOM_TYPE_DETAILS_READ,
            CURRENT_RENT_READ,
            RENT_HISTORY_READ,
            STUDENT_SEARCH,
            STUDENT_PROFILE_READ,
            FINANCE_METER_READ,
            FINANCE_METER_MANAGE,
            FINANCE_READING_READ,
            FINANCE_READING_MANAGE,
            FINANCE_READING_ACCEPT,
            FINANCE_TARIFF_READ,
            FINANCE_TARIFF_MANAGE,
            FINANCE_BILLING_READ,
            FINANCE_BILLING_PREPARE,
            FINANCE_BILLING_ISSUE,
            FINANCE_CHARGE_ADJUST,
            FINANCE_INVOICE_READ,
            FINANCE_PAYMENT_REVIEW,
            FINANCE_PAYMENT_CORRECT,
            FINANCE_PAYMENT_INSTRUCTIONS,
            FINANCE_EVIDENCE_READ,
            FINANCE_EVIDENCE_MANAGE,
            FINANCE_AUDIT_READ,
            FINANCE_DEBT_REPORT_READ,
            FINANCE_DEBT_REPORT_EXPORT,
            FINANCE_NOTICE_FAILURE_MANAGE));
    GRANTS.put(
        RoleCode.MAINTENANCE_STAFF,
        EnumSet.of(BUILDING_ROOM_DIRECTORY_READ, STUDENT_SEARCH, STUDENT_PROFILE_READ));
    GRANTS.put(
        RoleCode.SYSTEM_ADMINISTRATOR,
        EnumSet.of(
            ACCOUNT_AUDIT_READ,
            PASSWORD_RESET,
            STUDENT_SEARCH,
            STUDENT_PROFILE_READ,
            STUDENT_PROFILE_CORRECT,
            ACCOUNT_DEACTIVATE,
            ACCOUNT_REACTIVATE,
            CORRECTION_REQUEST_LIST,
            CORRECTION_REQUEST_DECIDE,
            STAFF_ACCOUNT_CREATE,
            STAFF_ROLE_CHANGE,
            STAFF_DIRECTORY_READ));
    GRANTS.put(RoleCode.STUDENT, EnumSet.of(STUDENT_PAYMENT_OWN_READ, STUDENT_PAYMENT_OWN_CLAIM));
  }

  // TRACE: US-S1-F02-005 AC-S1-F02-005-01 AC-S1-F02-005-03 AC-S1-F02-005-04
  // TRACE: US-S1-F02-005 AC-S1-F02-005-05 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F12-012 AC-S2-F12-012-01 BR-AUTH-30 BR-AUTH-41 BR-AUTH-49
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
