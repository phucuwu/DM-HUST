package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S1-F03 T019: a System Administrator's correction of an approved profile (US-S1-F03-002). */
class CorrectProfileIT extends StudentApiIT {

  private MockHttpServletResponse correct(UUID account, Map<String, Object> body) throws Exception {
    return patch("/api/admin/students/" + account, fx.administrator(), body);
  }

  private Map<String, Object> body(UUID account, Object... pairs) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", fx.version(account));
    for (int i = 0; i < pairs.length; i += 2) {
      body.put((String) pairs[i], pairs[i + 1]);
    }
    return body;
  }

  @Test
  @Tag("AC-S1-F03-002-03")
  void anAdministratorCorrectsNameFacultyProgramAndEnrollmentWithOneFieldLevelAudit()
      throws Exception {
    Session student = fx.approved("correct-me");
    UUID id = student.accountId();
    Map<String, Object> before = studentRow(id);

    MockHttpServletResponse response =
        correct(
            id,
            body(
                id,
                "fullName",
                "Trần Thị Bình",
                "faculty",
                "School of Mathematics",
                "academicProgram",
                "Applied Mathematics",
                "enrollmentStatus",
                "ON_LEAVE"));

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    JsonNode view = data(response);
    assertThat(view.get("fullName").asText()).isEqualTo("Trần Thị Bình");
    assertThat(view.get("version").asLong()).isEqualTo((Long) before.get("version") + 1);
    Map<String, Object> after = studentRow(id);
    assertThat(after.get("student_id")).isEqualTo(before.get("student_id"));
    assertThat(after.get("profile_status")).isEqualTo("APPROVED");
    assertThat(after.get("full_name_search")).isEqualTo("tran thi binh");
    assertThat(after.get("enrollment_status")).isEqualTo("ON_LEAVE");
    assertThat(audits("PROFILE_CORRECTED", id)).isEqualTo(1);
    Map<String, Object> audit =
        jdbc.queryForMap(
            "SELECT actor_account_id, old_values::text AS old, new_values::text AS new"
                + " FROM audit_event WHERE event_type = 'PROFILE_CORRECTED' AND target_id = ?",
            id.toString());
    assertThat(audit.get("actor_account_id")).isEqualTo(fx.administrator().accountId());
    JsonNode old = json.readTree((String) audit.get("old"));
    JsonNode now = json.readTree((String) audit.get("new"));
    assertThat(old.get("fullName").asText()).isEqualTo("Student correct-me");
    assertThat(now.get("fullName").asText()).isEqualTo("Trần Thị Bình");
    assertThat(now.get("faculty").asText()).isEqualTo("School of Mathematics");
    assertThat(now.get("actorRole").asText()).isEqualTo("SYSTEM_ADMINISTRATOR");
    assertThat(now.has("studentId")).isFalse();
  }

  @Test
  @Tag("AC-S1-F03-002-05")
  void theGenderTakesAnAllowedValueOnly() throws Exception {
    Session student = fx.approved("gender");
    UUID id = student.accountId();
    assertThat(correct(id, body(id, "gender", "OTHER")).getStatus()).isEqualTo(200);
    assertThat(studentRow(id).get("gender")).isEqualTo("OTHER");
    assertThat(audits("PROFILE_CORRECTED", id)).isEqualTo(1);

    MockHttpServletResponse unknown = correct(id, body(id, "gender", "UNKNOWN"));
    assertThat(unknown.getStatus()).isEqualTo(400);
    assertThat(unknown.getContentAsString()).contains("\"field\":\"gender\"");
    assertThat(studentRow(id).get("gender")).isEqualTo("OTHER");
  }

  @Test
  @Tag("AC-S1-F03-002-04")
  @Tag("BR-AUTH-154")
  @Tag("BR-AUTH-155")
  @Tag("BR-AUTH-158")
  @Tag("BR-AUTH-159")
  void aStudentIdInTheCorrectionRefusesTheWholeRequest() throws Exception {
    Session student = fx.approved("student-id");
    UUID id = student.accountId();
    Map<String, Object> before = studentRow(id);

    MockHttpServletResponse response =
        correct(id, body(id, "studentId", "SNEW0001", "fullName", "Another Name"));

    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(code(response)).isEqualTo("VALIDATION_FAILED");
    assertThat(response.getContentAsString()).contains("\"field\":\"studentId\"");
    assertThat(studentRow(id)).isEqualTo(before);
    assertThat(audits("PROFILE_CORRECTED", id)).isZero();
  }

  @Test
  @Tag("AC-S1-F03-002-09")
  void aPhoneInTheCorrectionIsRefusedAndNothingChanges() throws Exception {
    Session student = fx.approved("phone");
    UUID id = student.accountId();
    Map<String, Object> before = studentRow(id);

    MockHttpServletResponse response = correct(id, body(id, "phone", "0999999999"));

    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(response.getContentAsString()).contains("\"field\":\"phone\"");
    assertThat(studentRow(id)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S1-F03-002-08")
  void aProfileNotApprovedCannotBeCorrected() throws Exception {
    Session pending = fx.pending("pending");
    Session rejected = fx.rejected("rejected");
    Session unsubmitted = fx.unsubmitted("unsubmitted");
    for (Session student : new Session[] {pending, rejected}) {
      UUID id = student.accountId();
      Map<String, Object> before = studentRow(id);
      MockHttpServletResponse response = correct(id, body(id, "fullName", "Changed"));
      assertThat(response.getStatus()).isEqualTo(409);
      assertThat(code(response)).isEqualTo("PROFILE_STATE_CONFLICT");
      assertThat(studentRow(id)).isEqualTo(before);
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", 0);
    body.put("fullName", "Changed");
    MockHttpServletResponse none = correct(unsubmitted.accountId(), body);
    assertThat(none.getStatus()).isEqualTo(409);
    assertThat(code(none)).isEqualTo("PROFILE_STATE_CONFLICT");
  }

  @Test
  @Tag("AC-S1-F03-002-03")
  void aCorrectionThatChangesNothingIsAcceptedWithoutAnAuditRow() throws Exception {
    Session student = fx.approved("no-op");
    UUID id = student.accountId();
    long version = fx.version(id);

    MockHttpServletResponse response =
        correct(id, body(id, "fullName", "Student no-op", "faculty", "School of ICT"));

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(fx.version(id)).isEqualTo(version);
    assertThat(audits("PROFILE_CORRECTED", id)).isZero();
  }
}
