package vn.edu.hust.dmhust.modules.student.application.eligibility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Facts;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Subject;
import vn.edu.hust.dmhust.support.IdentityFixtures;

/**
 * S2-F12 T011, quickstart slice S1 scenarios 1 to 6: the facts of contract C-01 through the real
 * bean and schema. Accounts and profiles are synthetic fixtures.
 */
class StudentEligibilityFactsIT extends StudentApiIT {

  @Autowired private StudentEligibility eligibility;

  @Test
  @Tag("AC-S2-F12-009-02")
  void anActiveStudentWithAnApprovedStudyingProfileIsEligible() throws Exception {
    UUID id = fx.approved("facts-studying").accountId();

    Facts facts = eligibility.read(id);

    assertThat(facts)
        .isEqualTo(new Facts(id, Subject.STUDENT, true, true, Optional.of(Enrollment.STUDYING)));
    assertThat(facts.eligibleForAccommodation()).isTrue();
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void everyOtherEnrollmentAndABlankOneAreNotEligible() throws Exception {
    for (Enrollment enrollment :
        List.of(Enrollment.ON_LEAVE, Enrollment.GRADUATED, Enrollment.WITHDRAWN)) {
      UUID id = approvedWith(enrollment.name());

      Facts facts = eligibility.read(id);

      assertThat(facts.enrollment()).as(enrollment.name()).contains(enrollment);
      assertThat(facts.profileApproved()).isTrue();
      assertThat(facts.eligibleForAccommodation()).as(enrollment.name()).isFalse();
    }
    UUID blank = approvedWith(null);

    assertThat(eligibility.read(blank).enrollment()).isEmpty();
    assertThat(eligibility.read(blank).eligibleForAccommodation()).isFalse();
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void aProfileNotSubmittedPendingOrRejectedIsNotApproved() throws Exception {
    UUID unsubmitted = fx.unsubmitted("facts-none").accountId();
    UUID pending = fx.pending("facts-pending").accountId();
    UUID rejected = fx.rejected("facts-rejected").accountId();

    assertThat(eligibility.read(unsubmitted))
        .isEqualTo(new Facts(unsubmitted, Subject.STUDENT, true, false, Optional.empty()));
    for (UUID id : List.of(pending, rejected)) {
      Facts facts = eligibility.read(id);
      assertThat(facts.subject()).isEqualTo(Subject.STUDENT);
      assertThat(facts.profileApproved()).isFalse();
      assertThat(facts.eligibleForAccommodation()).isFalse();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void anInactiveStudentIsNotEligible() throws Exception {
    UUID id = fx.approved("facts-inactive").accountId();
    new IdentityFixtures(jdbc).deactivate(id);

    Facts facts = eligibility.read(id);

    assertThat(facts.accountActive()).isFalse();
    assertThat(facts.profileApproved()).isTrue();
    assertThat(facts.eligibleForAccommodation()).isFalse();
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void aStaffAccountAndAnUnknownIdGiveIdenticalNotAStudentFacts() {
    UUID staff = fx.staff(RoleCode.HOUSING_MANAGER).accountId();
    UUID unknown = UUID.randomUUID();

    assertThat(eligibility.read(staff))
        .isEqualTo(new Facts(staff, Subject.NOT_A_STUDENT, false, false, Optional.empty()));
    assertThat(eligibility.read(unknown))
        .isEqualTo(new Facts(unknown, Subject.NOT_A_STUDENT, false, false, Optional.empty()));
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void readAllGivesOneEntryPerDistinctIdAndRefusesMoreThanAThousand() throws Exception {
    UUID studying = fx.approved("facts-all-a").accountId();
    UUID pending = fx.pending("facts-all-b").accountId();
    UUID staff = fx.staff(RoleCode.FINANCE_STAFF).accountId();
    UUID unknown = UUID.randomUUID();

    Map<UUID, Facts> facts =
        eligibility.readAll(List.of(studying, pending, staff, unknown, studying));

    assertThat(facts).hasSize(4).containsOnlyKeys(studying, pending, staff, unknown);
    assertThat(facts.get(studying)).isEqualTo(eligibility.read(studying));
    assertThat(facts.get(pending)).isEqualTo(eligibility.read(pending));
    assertThat(facts.get(staff).subject()).isEqualTo(Subject.NOT_A_STUDENT);
    assertThat(facts.get(unknown).subject()).isEqualTo(Subject.NOT_A_STUDENT);

    List<UUID> tooMany = new ArrayList<>();
    for (int i = 0; i < 1001; i++) {
      tooMany.add(UUID.randomUUID());
    }
    assertThatThrownBy(() -> eligibility.readAll(tooMany))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void theFactsCarryNothingBeyondTheFourFactsAndTheId() {
    List<String> components =
        Arrays.stream(Facts.class.getRecordComponents()).map(RecordComponent::getName).toList();

    assertThat(components)
        .containsExactly("accountId", "subject", "accountActive", "profileApproved", "enrollment");
  }

  private UUID approvedWith(String enrollment) throws Exception {
    Map<String, Object> profile = StudentFixtures.profile("Eligibility " + enrollment);
    profile.put("enrollmentStatus", enrollment);
    return fx.approved("facts-" + enrollment, profile).accountId();
  }
}
