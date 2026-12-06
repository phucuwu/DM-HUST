package vn.edu.hust.dmhust.modules.student.application.labels;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery.AccountStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels.Label;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/** S2-F12 T024: the label rule of contract C-04, without a database. */
class ReadStudentLabelsHandlerTest {

  private final AccountStatusQuery accounts = mock(AccountStatusQuery.class);
  private final StudentProfileReadRepository profiles = mock(StudentProfileReadRepository.class);
  private final ReadStudentLabelsHandler handler = new ReadStudentLabelsHandler(accounts, profiles);

  @Test
  @Tag("AC-S2-F12-009-04")
  void pendingAndApprovedProfilesAreLabelledAndEveryOtherIdIsUnknown() {
    UUID approved = UUID.randomUUID();
    UUID pending = UUID.randomUUID();
    UUID rejected = UUID.randomUUID();
    UUID noProfile = UUID.randomUUID();
    UUID staff = UUID.randomUUID();
    UUID unknown = UUID.randomUUID();
    when(accounts.findAll(any()))
        .thenReturn(
            Map.of(
                approved, student(approved),
                pending, student(pending),
                rejected, student(rejected),
                noProfile, student(noProfile),
                staff, new AccountStatus(staff, Classification.STAFF, true)));
    when(profiles.findAll(any()))
        .thenReturn(
            List.of(
                profile(approved, ProfileStatus.APPROVED, "S1", "An Approved"),
                profile(pending, ProfileStatus.PENDING, "S2", "A Pending"),
                profile(rejected, ProfileStatus.REJECTED, "S3", "A Rejected")));

    Map<UUID, Label> labels =
        handler.of(List.of(approved, pending, rejected, noProfile, staff, unknown, approved));

    assertThat(labels)
        .containsExactly(
            Map.entry(approved, new Label.Known(approved, "S1", "An Approved")),
            Map.entry(pending, new Label.Known(pending, "S2", "A Pending")),
            Map.entry(rejected, new Label.Unknown(rejected)),
            Map.entry(noProfile, new Label.Unknown(noProfile)),
            Map.entry(staff, new Label.Unknown(staff)),
            Map.entry(unknown, new Label.Unknown(unknown)));
    verify(profiles).findAll(Set.of(approved, pending, rejected, noProfile));
  }

  @Test
  @Tag("AC-S2-F12-009-04")
  void noProfileIsReadWithoutAStudentAccount() {
    UUID staff = UUID.randomUUID();
    when(accounts.findAll(any()))
        .thenReturn(Map.of(staff, new AccountStatus(staff, Classification.STAFF, true)));

    assertThat(handler.of(List.of(staff, UUID.randomUUID())).values())
        .allMatch(label -> label instanceof Label.Unknown);
    verifyNoInteractions(profiles);
  }

  @Test
  @Tag("AC-S2-F12-009-04")
  void theInputIsCheckedBeforeAnyQuery() {
    List<UUID> tooMany = new ArrayList<>();
    for (int i = 0; i < 1001; i++) {
      tooMany.add(UUID.randomUUID());
    }

    assertThatThrownBy(() -> handler.of(tooMany)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> handler.of(null)).isInstanceOf(NullPointerException.class);
    assertThat(handler.of(List.of())).isEmpty();
    verifyNoInteractions(accounts, profiles);
  }

  private static AccountStatus student(UUID id) {
    return new AccountStatus(id, Classification.STUDENT, true);
  }

  private static ProfileRow profile(
      UUID id, ProfileStatus status, String studentId, String fullName) {
    ProfileInput fields =
        new ProfileInput(studentId, fullName, "0912345678", "ICT", null, "STUDYING", "FEMALE");
    return new ProfileRow(id, fields, status, Instant.EPOCH, null, null, null, null, 0);
  }
}
