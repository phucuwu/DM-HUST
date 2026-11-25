package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * Verifies that authorization runs before request-body deserialization/validation and that Jackson
 * rejects undeclared fields with {@code UNKNOWN_FIELD}.
 */
class StudentAuthorizationBeforeValidationIT extends StudentApiIT {

  @Test
  void nonStudentGets403BeforeBodyValidationAndOwnProfileGetIs403() throws Exception {
    Session manager = fx.staff(RoleCode.HOUSING_MANAGER);

    MockHttpServletResponse getOwn = get("/api/me/student-profile", manager);
    assertThat(getOwn.getStatus()).isEqualTo(403);
    assertThat(code(getOwn)).isEqualTo("FORBIDDEN");

    MockHttpServletResponse putOwn =
        put("/api/me/student-profile", manager, Map.of("unknownField", "x"));
    assertThat(putOwn.getStatus()).isEqualTo(403);
    assertThat(code(putOwn)).isEqualTo("FORBIDDEN");

    MockHttpServletResponse submitCorrection =
        post("/api/me/student-profile/correction-requests", manager, Map.of("unknownField", "x"));
    assertThat(submitCorrection.getStatus()).isEqualTo(403);
    assertThat(code(submitCorrection)).isEqualTo("FORBIDDEN");
  }

  @Test
  void unauthorizedStaffGets403BeforeBodyValidationOnReviewAndCorrectionEndpoints()
      throws Exception {
    Session admin = fx.administrator();
    Session manager = fx.staff(RoleCode.HOUSING_MANAGER);
    UUID target = UUID.randomUUID();

    MockHttpServletResponse approve =
        post("/api/student-profiles/" + target + "/approve", admin, Map.of("unknownField", 1));
    assertThat(approve.getStatus()).isEqualTo(403);
    assertThat(code(approve)).isEqualTo("FORBIDDEN");

    MockHttpServletResponse reject =
        post("/api/student-profiles/" + target + "/reject", admin, Map.of("unknownField", 1));
    assertThat(reject.getStatus()).isEqualTo(403);
    assertThat(code(reject)).isEqualTo("FORBIDDEN");

    MockHttpServletResponse rejectCorrection =
        post(
            "/api/admin/correction-requests/" + target + "/reject",
            manager,
            Map.of("unknownField", 1));
    assertThat(rejectCorrection.getStatus()).isEqualTo(403);
    assertThat(code(rejectCorrection)).isEqualTo("FORBIDDEN");

    MockHttpServletResponse listCorrections =
        get("/api/admin/correction-requests?status=CLOSED", manager);
    assertThat(listCorrections.getStatus()).isEqualTo(403);
    assertThat(code(listCorrections)).isEqualTo("FORBIDDEN");
  }

  @Test
  void authorizedCallerGets400UnknownFieldForUndeclaredBodyFields() throws Exception {
    Session student = fx.approved("unknown-field-student");
    Session manager = fx.staff(RoleCode.HOUSING_MANAGER);
    Session admin = fx.administrator();

    MockHttpServletResponse putOwn =
        put(
            "/api/me/student-profile",
            student,
            Map.of("studentId", "S1", "fullName", "A", "extra", "x"));
    assertUnknownField(putOwn, "extra");

    MockHttpServletResponse approve =
        post(
            "/api/student-profiles/" + student.accountId() + "/approve",
            manager,
            Map.of("version", 0, "extra", "x"));
    assertUnknownField(approve, "extra");

    MockHttpServletResponse submitCorrection =
        post(
            "/api/me/student-profile/correction-requests",
            student,
            Map.of("changes", Map.of("fullName", "B"), "reason", "fix", "extra", "x"));
    assertUnknownField(submitCorrection, "extra");

    MockHttpServletResponse rejectCorrection =
        post(
            "/api/admin/correction-requests/" + UUID.randomUUID() + "/reject",
            admin,
            Map.of("reason", "no", "extra", "x"));
    assertUnknownField(rejectCorrection, "extra");
  }

  private void assertUnknownField(MockHttpServletResponse response, String field) throws Exception {
    assertThat(response.getStatus()).isEqualTo(400);
    JsonNode error = fx.error(response);
    assertThat(error.get("code").asText()).isEqualTo("VALIDATION_FAILED");
    assertThat(error.get("details").get(0).get("field").asText()).isEqualTo(field);
    assertThat(error.get("details").get(0).get("code").asText()).isEqualTo("UNKNOWN_FIELD");
  }
}
