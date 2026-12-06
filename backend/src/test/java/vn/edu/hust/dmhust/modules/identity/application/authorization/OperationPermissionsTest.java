package vn.edu.hust.dmhust.modules.identity.application.authorization;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;

/** The role-to-operation map against the reconciled matrix and the BA decisions (US-S1-F02-005). */
class OperationPermissionsTest {

  private static final Set<Operation> ROOM_AND_TYPE_MUTATIONS =
      EnumSet.of(
          Operation.ROOM_CREATE,
          Operation.ROOM_UPDATE_METADATA,
          Operation.ROOM_CHANGE_STATUS,
          Operation.ROOM_TYPE_CREATE,
          Operation.ROOM_TYPE_EDIT,
          Operation.ROOM_TYPE_REVISE_CAPACITY,
          Operation.ROOM_TYPE_SCHEDULE_RENT,
          Operation.ROOM_TYPE_CHANGE_ACTIVATION,
          Operation.ROOM_SCHEDULE_TYPE_REASSIGNMENT);

  @Test
  @Tag("AC-S1-F02-005-01")
  @Tag("BR-AUTH-04")
  void aStudentHoldsNoStaffOrAdministratorOperation() {
    assertThat(OperationPermissions.of(RoleCode.STUDENT)).isEmpty();
  }

  @Test
  @Tag("AC-S1-F02-005-03")
  @Tag("AC-S1-F02-005-06")
  void aSystemAdministratorAloneInheritsNoHousingOrAccommodationPermission() {
    Set<Operation> admin = OperationPermissions.of(RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(admin).doesNotContainAnyElementsOf(ROOM_AND_TYPE_MUTATIONS);
    assertThat(admin)
        .doesNotContain(
            Operation.BUILDING_MANAGE,
            Operation.OCCUPANCY_DASHBOARD_READ,
            Operation.RENT_HISTORY_READ,
            Operation.CAPACITY_HISTORY_READ,
            Operation.STUDENT_PROFILE_REVIEW,
            Operation.ROOM_ALLOCATE);
    assertThat(admin)
        .containsExactlyInAnyOrder(
            Operation.ACCOUNT_AUDIT_READ,
            Operation.PASSWORD_RESET,
            // S1-F03 account administration (field matrix D-1a, K-3)
            Operation.STUDENT_SEARCH,
            Operation.STUDENT_PROFILE_READ,
            Operation.STUDENT_PROFILE_CORRECT,
            Operation.ACCOUNT_DEACTIVATE,
            Operation.ACCOUNT_REACTIVATE,
            Operation.CORRECTION_REQUEST_LIST,
            Operation.CORRECTION_REQUEST_DECIDE);
  }

  @Test
  @Tag("AC-S1-F02-005-04")
  void accommodationStaffAloneCannotConfigureRoomsButAHousingManagerCan() {
    Set<Operation> accommodation = OperationPermissions.of(RoleCode.ACCOMMODATION_STAFF);
    assertThat(accommodation)
        .doesNotContain(
            Operation.ROOM_CREATE, Operation.ROOM_TYPE_CREATE, Operation.ROOM_CHANGE_STATUS);
    assertThat(OperationPermissions.of(RoleCode.HOUSING_MANAGER))
        .containsAll(ROOM_AND_TYPE_MUTATIONS)
        .contains(Operation.BUILDING_MANAGE)
        .doesNotContain(Operation.ROOM_ALLOCATE, Operation.CHECK_IN_RECORD);
  }

  @Test
  @Tag("AC-S1-F02-005-05")
  @Tag("BR-AUTH-49")
  @Tag("BR-AUTH-54")
  void combinedRolesHaveTheUnion() {
    Set<Operation> both =
        OperationPermissions.union(List.of(RoleCode.HOUSING_MANAGER, RoleCode.ACCOMMODATION_STAFF));
    Set<Operation> expected = EnumSet.noneOf(Operation.class);
    expected.addAll(OperationPermissions.of(RoleCode.HOUSING_MANAGER));
    expected.addAll(OperationPermissions.of(RoleCode.ACCOMMODATION_STAFF));
    assertThat(both).isEqualTo(expected);
    assertThat(both).contains(Operation.ROOM_CREATE, Operation.ROOM_ALLOCATE);
  }

  @Test
  @Tag("AC-S1-F02-005-06")
  void theReadGrantsFollowSection42() {
    assertThat(holders(Operation.RENT_HISTORY_READ))
        .containsExactlyInAnyOrder(RoleCode.HOUSING_MANAGER, RoleCode.FINANCE_STAFF);
    assertThat(holders(Operation.CAPACITY_HISTORY_READ)).containsExactly(RoleCode.HOUSING_MANAGER);
    assertThat(holders(Operation.OCCUPANCY_DASHBOARD_READ))
        .containsExactlyInAnyOrder(RoleCode.HOUSING_MANAGER, RoleCode.ACCOMMODATION_STAFF);
    assertThat(holders(Operation.BUILDING_ROOM_DIRECTORY_READ))
        .containsExactlyInAnyOrder(
            RoleCode.HOUSING_MANAGER,
            RoleCode.ACCOMMODATION_STAFF,
            RoleCode.FINANCE_STAFF,
            RoleCode.MAINTENANCE_STAFF);
    assertThat(holders(Operation.ACCOUNT_AUDIT_READ))
        .containsExactly(RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(holders(Operation.STUDENT_PROFILE_REVIEW)).containsExactly(RoleCode.HOUSING_MANAGER);
    assertThat(holders(Operation.PASSWORD_RESET)).containsExactly(RoleCode.SYSTEM_ADMINISTRATOR);
  }

  @Test
  @Tag("AC-S1-F03-005-04")
  @Tag("AC-S1-F03-003-03")
  @Tag("BR-AUTH-04")
  void everyStaffRoleReadsAndSearchesStudentsAndNoStudentDoes() {
    List<RoleCode> staff =
        List.of(
            RoleCode.HOUSING_MANAGER,
            RoleCode.ACCOMMODATION_STAFF,
            RoleCode.FINANCE_STAFF,
            RoleCode.MAINTENANCE_STAFF,
            RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(holders(Operation.STUDENT_PROFILE_READ)).containsExactlyInAnyOrderElementsOf(staff);
    assertThat(holders(Operation.STUDENT_SEARCH)).containsExactlyInAnyOrderElementsOf(staff);
  }

  @Test
  @Tag("AC-S1-F03-004-04")
  @Tag("BR-AUTH-25")
  @Tag("BR-AUTH-36")
  void onlyASystemAdministratorCorrectsArchivesReactivatesAndDecidesRequests() {
    for (Operation operation :
        List.of(
            Operation.STUDENT_PROFILE_CORRECT,
            Operation.ACCOUNT_DEACTIVATE,
            Operation.ACCOUNT_REACTIVATE,
            Operation.CORRECTION_REQUEST_LIST,
            Operation.CORRECTION_REQUEST_DECIDE)) {
      assertThat(holders(operation))
          .as(operation.name())
          .containsExactly(RoleCode.SYSTEM_ADMINISTRATOR);
    }
  }

  @Test
  @Tag("AC-S2-F17-010-01")
  void theNotificationOperationsGoToFinanceStaffOrAccommodationStaffOnly() {
    for (Operation operation :
        List.of(
            Operation.FINANCE_AUDIT_READ,
            Operation.FINANCE_DEBT_REPORT_READ,
            Operation.FINANCE_DEBT_REPORT_EXPORT,
            Operation.FINANCE_NOTICE_FAILURE_MANAGE)) {
      assertThat(holders(operation)).as(operation.name()).containsExactly(RoleCode.FINANCE_STAFF);
    }
    for (Operation operation :
        List.of(
            Operation.ACCOMMODATION_AUDIT_READ, Operation.ACCOMMODATION_NOTICE_FAILURE_MANAGE)) {
      assertThat(holders(operation))
          .as(operation.name())
          .containsExactly(RoleCode.ACCOMMODATION_STAFF);
    }
  }

  private static List<RoleCode> holders(Operation operation) {
    return EnumSet.allOf(RoleCode.class).stream()
        .filter(role -> OperationPermissions.of(role).contains(operation))
        .toList();
  }
}
