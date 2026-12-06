package vn.edu.hust.dmhust.modules.student.application.labels;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels.Label;
import vn.edu.hust.dmhust.support.IdentityFixtures;

/** S2-F12 T025: contract C-04 through the real bean and schema, with synthetic fixtures. */
class StudentLabelsIT extends StudentApiIT {

  @Autowired private StudentLabels labels;

  @Test
  @Tag("AC-S2-F12-009-04")
  void studentsWithAPendingOrApprovedProfileGetTheirIdAndNameAndEveryOtherIdIsUnknown()
      throws Exception {
    Map<String, Object> approvedProfile = StudentFixtures.profile("Nguyễn Văn Nhãn");
    UUID approved = fx.approved("labels-approved", approvedProfile).accountId();
    Map<String, Object> pendingProfile = StudentFixtures.profile("Trần Thị Chờ");
    UUID pending = fx.pending("labels-pending", pendingProfile).accountId();
    UUID rejected = fx.rejected("labels-rejected").accountId();
    UUID unsubmitted = fx.unsubmitted("labels-none").accountId();
    UUID staff = fx.staff(RoleCode.FINANCE_STAFF).accountId();
    UUID unknown = UUID.randomUUID();

    Map<UUID, Label> result =
        labels.of(List.of(approved, pending, rejected, unsubmitted, staff, unknown, pending));

    assertThat(result)
        .containsExactly(
            Map.entry(
                approved,
                new Label.Known(
                    approved, (String) approvedProfile.get("studentId"), "Nguyễn Văn Nhãn")),
            Map.entry(
                pending,
                new Label.Known(pending, (String) pendingProfile.get("studentId"), "Trần Thị Chờ")),
            Map.entry(rejected, new Label.Unknown(rejected)),
            Map.entry(unsubmitted, new Label.Unknown(unsubmitted)),
            Map.entry(staff, new Label.Unknown(staff)),
            Map.entry(unknown, new Label.Unknown(unknown)));
  }

  @Test
  @Tag("AC-S2-F12-009-04")
  void anInactiveStudentKeepsItsLabel() throws Exception {
    Map<String, Object> profile = StudentFixtures.profile("Lê Văn Cũ");
    UUID former = fx.approved("labels-inactive", profile).accountId();
    new IdentityFixtures(jdbc).deactivate(former);

    assertThat(labels.of(List.of(former)))
        .containsEntry(
            former, new Label.Known(former, (String) profile.get("studentId"), "Lê Văn Cũ"));
  }

  @Test
  @Tag("AC-S2-F12-009-04")
  void aLabelCarriesNoOtherProfileField() {
    assertThat(components(Label.Known.class)).containsExactly("accountId", "studentId", "fullName");
    assertThat(components(Label.Unknown.class)).containsExactly("accountId");
  }

  @Test
  @Tag("AC-S2-F12-009-04")
  void moreThanAThousandIdsAreRefused() {
    List<UUID> tooMany = new ArrayList<>();
    for (int i = 0; i < 1001; i++) {
      tooMany.add(UUID.randomUUID());
    }

    assertThatThrownBy(() -> labels.of(tooMany)).isInstanceOf(IllegalArgumentException.class);
  }

  private static List<String> components(Class<? extends Record> type) {
    return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
  }
}
