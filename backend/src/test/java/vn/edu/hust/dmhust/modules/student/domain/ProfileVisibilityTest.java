package vn.edu.hust.dmhust.modules.student.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Field;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.StaffRole;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Visibility;

/** T006: the field matrix of the spec (approved D-1a) and the state visibility (approved D-1e). */
class ProfileVisibilityTest {

  private static final Set<Field> PROFILE_FIELDS =
      EnumSet.of(
          Field.STUDENT_ID,
          Field.FULL_NAME,
          Field.EMAIL,
          Field.PHONE,
          Field.FACULTY,
          Field.ACADEMIC_PROGRAM,
          Field.ENROLLMENT_STATUS,
          Field.GENDER);

  private static Visibility of(StaffRole... roles) {
    return ProfileVisibility.forStaff(List.of(roles));
  }

  @Test
  @Tag("AC-S1-F03-005-02")
  void financeAndMaintenanceSeeOnlyStudentIdFullNameAndEmail() {
    for (StaffRole role : List.of(StaffRole.FINANCE_STAFF, StaffRole.MAINTENANCE_STAFF)) {
      assertThat(of(role).fields())
          .as(role.name())
          .containsExactlyInAnyOrder(Field.STUDENT_ID, Field.FULL_NAME, Field.EMAIL);
    }
  }

  @Test
  @Tag("AC-S1-F03-005-01")
  void housingManagerAndAccommodationStaffSeeEveryProfileFieldAndTheAccountStatus() {
    Set<Field> accommodation = EnumSet.copyOf(PROFILE_FIELDS);
    accommodation.add(Field.ACCOUNT_STATUS);
    assertThat(of(StaffRole.ACCOMMODATION_STAFF).fields())
        .containsExactlyInAnyOrderElementsOf(accommodation);
    Set<Field> manager = EnumSet.copyOf(accommodation);
    manager.addAll(
        EnumSet.of(
            Field.PROFILE_STATUS,
            Field.REJECTION_REASON,
            Field.REVIEWED_AT,
            Field.REVIEWED_BY_ROLE));
    assertThat(of(StaffRole.HOUSING_MANAGER).fields()).containsExactlyInAnyOrderElementsOf(manager);
  }

  @Test
  @Tag("AC-S1-F03-005-03")
  void aSystemAdministratorSeesEverythingIncludingTheVersionInEveryState() {
    Visibility admin = of(StaffRole.SYSTEM_ADMINISTRATOR);
    assertThat(admin.fields()).containsExactlyInAnyOrder(Field.values());
    assertThat(admin.states()).containsExactlyInAnyOrder(ProfileStatus.values());
    assertThat(ProfileVisibility.seesUnsubmitted(admin)).isTrue();
    for (StaffRole other : EnumSet.complementOf(EnumSet.of(StaffRole.SYSTEM_ADMINISTRATOR))) {
      assertThat(of(other).sees(Field.VERSION)).as(other.name()).isFalse();
    }
  }

  @Test
  @Tag("AC-S1-F03-005-06")
  void onlyHousingManagersAndAdministratorsSeeProfilesBeforeApproval() {
    for (StaffRole role :
        List.of(
            StaffRole.ACCOMMODATION_STAFF, StaffRole.FINANCE_STAFF, StaffRole.MAINTENANCE_STAFF)) {
      assertThat(of(role).states()).as(role.name()).containsExactly(ProfileStatus.APPROVED);
      assertThat(ProfileVisibility.seesUnsubmitted(of(role))).isFalse();
    }
    assertThat(of(StaffRole.HOUSING_MANAGER).states())
        .containsExactlyInAnyOrder(ProfileStatus.values());
    assertThat(ProfileVisibility.seesUnsubmitted(of(StaffRole.HOUSING_MANAGER))).isTrue();
  }

  @Test
  @Tag("AC-S1-F03-005-02")
  @Tag("AC-S1-F03-005-01")
  void severalRolesSeeTheUnionAndNoRoleSeesNothing() {
    assertThat(of(StaffRole.FINANCE_STAFF, StaffRole.ACCOMMODATION_STAFF).fields())
        .containsAll(PROFILE_FIELDS)
        .contains(Field.ACCOUNT_STATUS);
    assertThat(of().isEmpty()).isTrue();
    assertThat(of().states()).isEmpty();
  }
}
