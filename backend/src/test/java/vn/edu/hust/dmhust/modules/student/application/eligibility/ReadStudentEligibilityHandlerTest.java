package vn.edu.hust.dmhust.modules.student.application.eligibility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery.AccountStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Facts;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Subject;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/** S2-F12 T010: the facts mapping of contract C-01, sections 3.1 and 3.4, without a database. */
class ReadStudentEligibilityHandlerTest {

  private final AccountStatusQuery accounts = mock(AccountStatusQuery.class);
  private final StudentProfileReadRepository profiles = mock(StudentProfileReadRepository.class);
  private final ReadStudentEligibilityHandler handler =
      new ReadStudentEligibilityHandler(accounts, profiles);

  @Test
  @Tag("AC-S2-F12-009-02")
  void anUnknownAccountAndAStaffAccountGiveTheSameNotAStudentFacts() {
    UUID unknown = UUID.randomUUID();
    UUID staff = UUID.randomUUID();
    when(accounts.find(unknown)).thenReturn(Optional.empty());
    when(accounts.find(staff)).thenReturn(Optional.of(status(staff, Classification.STAFF, true)));

    assertThat(handler.read(unknown)).isEqualTo(notAStudent(unknown));
    assertThat(handler.read(staff)).isEqualTo(notAStudent(staff));
    verifyNoInteractions(profiles);
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void aStudentWithoutAProfileIsNotApprovedAndHasNoEnrollment() {
    UUID id = student(true);
    when(profiles.find(id)).thenReturn(Optional.empty());

    Facts facts = handler.read(id);

    assertThat(facts).isEqualTo(new Facts(id, Subject.STUDENT, true, false, Optional.empty()));
    assertThat(facts.eligibleForAccommodation()).isFalse();
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void aPendingOrRejectedProfileIsNotApproved() {
    for (ProfileStatus status : List.of(ProfileStatus.PENDING, ProfileStatus.REJECTED)) {
      UUID id = student(true);
      when(profiles.find(id)).thenReturn(Optional.of(profile(id, status, "STUDYING")));

      Facts facts = handler.read(id);

      assertThat(facts.profileApproved()).as(status.name()).isFalse();
      assertThat(facts.enrollment()).contains(Enrollment.STUDYING);
      assertThat(facts.eligibleForAccommodation()).isFalse();
    }
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void onlyAnApprovedStudyingProfileOfAnActiveStudentIsEligible() {
    UUID id = student(true);
    when(profiles.find(id))
        .thenReturn(Optional.of(profile(id, ProfileStatus.APPROVED, "STUDYING")));

    Facts facts = handler.read(id);

    assertThat(facts)
        .isEqualTo(new Facts(id, Subject.STUDENT, true, true, Optional.of(Enrollment.STUDYING)));
    assertThat(facts.eligibleForAccommodation()).isTrue();
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void everyOtherEnrollmentAndABlankOneAreNotEligible() {
    Map<String, Optional<Enrollment>> cases =
        Map.of(
            "ON_LEAVE", Optional.of(Enrollment.ON_LEAVE),
            "GRADUATED", Optional.of(Enrollment.GRADUATED),
            "WITHDRAWN", Optional.of(Enrollment.WITHDRAWN));
    for (Map.Entry<String, Optional<Enrollment>> entry : cases.entrySet()) {
      UUID id = student(true);
      when(profiles.find(id))
          .thenReturn(Optional.of(profile(id, ProfileStatus.APPROVED, entry.getKey())));

      Facts facts = handler.read(id);

      assertThat(facts.enrollment()).as(entry.getKey()).isEqualTo(entry.getValue());
      assertThat(facts.eligibleForAccommodation()).as(entry.getKey()).isFalse();
    }
    UUID blank = student(true);
    when(profiles.find(blank))
        .thenReturn(Optional.of(profile(blank, ProfileStatus.APPROVED, null)));

    assertThat(handler.read(blank).enrollment()).isEmpty();
    assertThat(handler.read(blank).eligibleForAccommodation()).isFalse();
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void anInactiveAccountIsNotEligibleWhateverItsProfile() {
    UUID id = student(false);
    when(profiles.find(id))
        .thenReturn(Optional.of(profile(id, ProfileStatus.APPROVED, "STUDYING")));

    Facts facts = handler.read(id);

    assertThat(facts.accountActive()).isFalse();
    assertThat(facts.profileApproved()).isTrue();
    assertThat(facts.eligibleForAccommodation()).isFalse();
  }

  @Test
  @Tag("AC-S2-F12-009-02")
  void readAllGivesOneEntryPerDistinctIdAndCapsTheInput() {
    UUID studying = UUID.randomUUID();
    UUID staff = UUID.randomUUID();
    UUID unknown = UUID.randomUUID();
    when(accounts.findAll(any()))
        .thenReturn(
            Map.of(
                studying, status(studying, Classification.STUDENT, true),
                staff, status(staff, Classification.STAFF, true)));
    when(profiles.findAll(any()))
        .thenReturn(List.of(profile(studying, ProfileStatus.APPROVED, "STUDYING")));

    Map<UUID, Facts> facts = handler.readAll(List.of(studying, staff, unknown, studying));

    assertThat(facts).containsOnlyKeys(studying, staff, unknown);
    assertThat(facts.get(studying).eligibleForAccommodation()).isTrue();
    assertThat(facts.get(staff)).isEqualTo(notAStudent(staff));
    assertThat(facts.get(unknown)).isEqualTo(notAStudent(unknown));
    verify(profiles).findAll(Set.of(studying));

    List<UUID> tooMany = new ArrayList<>();
    for (int i = 0; i < 1001; i++) {
      tooMany.add(UUID.randomUUID());
    }
    assertThatThrownBy(() -> handler.readAll(tooMany)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> handler.read(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  @Tag("AC-S2-F12-009-03")
  void theLockedReadsTakeTheAccountTierBeforeTheStudentTier() {
    UUID one = UUID.randomUUID();
    when(accounts.lockForShare(one))
        .thenReturn(Optional.of(status(one, Classification.STUDENT, true)));
    when(profiles.findForShare(one))
        .thenReturn(Optional.of(profile(one, ProfileStatus.APPROVED, "STUDYING")));

    assertThat(handler.readLocked(one).eligibleForAccommodation()).isTrue();
    InOrder single = inOrder(accounts, profiles);
    single.verify(accounts).lockForShare(one);
    single.verify(profiles).findForShare(one);

    UUID other = UUID.randomUUID();
    UUID staff = UUID.randomUUID();
    when(accounts.lockAllForShare(any()))
        .thenReturn(
            Map.of(
                one, status(one, Classification.STUDENT, true),
                other, status(other, Classification.STUDENT, true),
                staff, status(staff, Classification.STAFF, true)));
    when(profiles.findAllForShare(any()))
        .thenReturn(List.of(profile(one, ProfileStatus.APPROVED, "STUDYING")));

    Map<UUID, Facts> facts = handler.readAllLocked(List.of(staff, other, one));

    assertThat(facts).containsOnlyKeys(staff, other, one);
    InOrder all = inOrder(accounts, profiles);
    all.verify(accounts).lockAllForShare(Set.of(staff, other, one));
    all.verify(profiles).findAllForShare(Set.of(other, one));
    verify(profiles, never()).findForShare(other);
  }

  private UUID student(boolean active) {
    UUID id = UUID.randomUUID();
    when(accounts.find(id)).thenReturn(Optional.of(status(id, Classification.STUDENT, active)));
    return id;
  }

  private static AccountStatus status(UUID id, Classification classification, boolean active) {
    return new AccountStatus(id, classification, active);
  }

  private static Facts notAStudent(UUID id) {
    return new Facts(id, Subject.NOT_A_STUDENT, false, false, Optional.empty());
  }

  private static ProfileRow profile(UUID id, ProfileStatus status, String enrollment) {
    ProfileInput fields =
        new ProfileInput("S20260001", "Synthetic Student", null, null, null, enrollment, "FEMALE");
    return new ProfileRow(id, fields, status, Instant.EPOCH, null, null, null, null, 0);
  }
}
