package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.api.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S1-F03 T024: each staff role reads exactly the fields and states the matrix allows. */
class StaffProfileReadIT extends StudentApiIT {

  @Autowired AccountLifecycle lifecycle;

  private static List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private JsonNode read(UUID target, Session as) throws Exception {
    MockHttpServletResponse response = get("/api/students/" + target, as);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return data(response);
  }

  @Test
  @Tag("AC-S1-F03-005-01")
  void housingManagersAndAccommodationStaffReadEveryMatrixFieldOfAnApprovedStudent()
      throws Exception {
    Session student = fx.approved("hm-read");
    JsonNode accommodation = read(student.accountId(), fx.staff(RoleCode.ACCOMMODATION_STAFF));
    assertThat(keys(accommodation))
        .containsExactly(
            "accountId",
            "studentId",
            "fullName",
            "email",
            "phone",
            "faculty",
            "academicProgram",
            "enrollmentStatus",
            "gender",
            "accountStatus");
    assertThat(accommodation.get("accountStatus").asText()).isEqualTo("ACTIVE");
    assertThat(accommodation.get("phone").asText()).isEqualTo("0912345678");

    JsonNode manager = read(student.accountId(), fx.manager());
    assertThat(keys(manager))
        .contains(
            "profileStatus", "rejectionReason", "reviewedAt", "reviewedByRole", "accountStatus")
        .doesNotContain("version");
    assertThat(manager.get("profileStatus").asText()).isEqualTo("APPROVED");
    assertThat(manager.get("reviewedByRole").asText()).isEqualTo("HOUSING_MANAGER");
    assertThat(manager.toString()).doesNotContain(fx.manager().accountId().toString());
  }

  @Test
  @Tag("AC-S1-F03-005-02")
  void financeAndMaintenanceReceiveOnlyStudentIdFullNameAndEmail() throws Exception {
    Session student = fx.approved("finance-read");
    for (RoleCode role : List.of(RoleCode.FINANCE_STAFF, RoleCode.MAINTENANCE_STAFF)) {
      JsonNode view = read(student.accountId(), fx.staff(role));
      assertThat(keys(view))
          .as(role.name())
          .containsExactly("accountId", "studentId", "fullName", "email");
    }
  }

  @Test
  @Tag("AC-S1-F03-005-03")
  @Tag("BR-AUTH-71")
  void anAdministratorReadsActiveAndInactiveStudentsInEveryState() throws Exception {
    Session admin = fx.administrator();
    Session approved = fx.approved("admin-approved");
    Session pending = fx.pending("admin-pending");
    Session rejected = fx.rejected("admin-rejected");
    lifecycle.deactivate(admin.accountId(), approved.accountId(), "Deactivated in a test");

    JsonNode inactive = read(approved.accountId(), admin);
    assertThat(inactive.get("accountStatus").asText()).isEqualTo("INACTIVE");
    assertThat(inactive.get("profileStatus").asText()).isEqualTo("APPROVED");
    assertThat(inactive.has("version")).isTrue();
    assertThat(read(pending.accountId(), admin).get("profileStatus").asText()).isEqualTo("PENDING");
    JsonNode rejectedView = read(rejected.accountId(), admin);
    assertThat(rejectedView.get("profileStatus").asText()).isEqualTo("REJECTED");
    assertThat(rejectedView.get("rejectionReason").asText()).isEqualTo("Photo missing");
  }

  @Test
  @Tag("AC-S1-F03-005-05")
  void anUnknownIdAndAStaffAccountGiveTheSameNotFound() throws Exception {
    Session reader = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    MockHttpServletResponse unknown = get("/api/students/" + UUID.randomUUID(), reader);
    MockHttpServletResponse staff = get("/api/students/" + fx.manager().accountId(), reader);
    assertThat(unknown.getStatus()).isEqualTo(404);
    assertThat(code(unknown)).isEqualTo("NOT_FOUND");
    assertThat(staff.getStatus()).isEqualTo(404);
    assertThat(staff.getContentAsString()).isEqualTo(unknown.getContentAsString());
  }

  @Test
  @Tag("AC-S1-F03-005-06")
  void profilesBeforeApprovalAreNotFoundForAccommodationFinanceAndMaintenance() throws Exception {
    Session pending = fx.pending("hidden-pending");
    Session rejected = fx.rejected("hidden-rejected");
    Session unsubmitted = fx.unsubmitted("hidden-unsubmitted");
    String notFound = get("/api/students/" + UUID.randomUUID(), fx.manager()).getContentAsString();
    for (RoleCode role :
        List.of(RoleCode.ACCOMMODATION_STAFF, RoleCode.FINANCE_STAFF, RoleCode.MAINTENANCE_STAFF)) {
      Session reader = fx.staff(role);
      for (Session target : List.of(pending, rejected, unsubmitted)) {
        MockHttpServletResponse response = get("/api/students/" + target.accountId(), reader);
        assertThat(response.getStatus()).as(role + " " + target.accountId()).isEqualTo(404);
        assertThat(response.getContentAsString()).isEqualTo(notFound);
      }
    }
    for (Session target : List.of(pending, rejected, unsubmitted)) {
      assertThat(get("/api/students/" + target.accountId(), fx.manager()).getStatus())
          .isEqualTo(200);
    }
    JsonNode none = read(unsubmitted.accountId(), fx.administrator());
    assertThat(keys(none)).containsExactly("accountId", "email", "accountStatus");
  }
}
