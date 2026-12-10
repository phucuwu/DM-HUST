package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** A student submits and edits their own profile (US-S1-F02-013) against the real schema. */
@AutoConfigureMockMvc
class ProfileSubmissionIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;

  private TestSessions sessions;

  @BeforeEach
  void sessions() {
    sessions = new TestSessions(jdbc, signIn, codec);
  }

  @Test
  @Tag("AC-S1-F02-013-02")
  void aSubmissionWithTheRequiredFieldsIsPendingWithItsTimeAndAudited() throws Exception {
    Session student = sessions.student("submit");
    String id = uniqueStudentId();
    Map<String, Object> body = profile(id, "Nguyễn Văn An");
    body.put("phone", "0912345678");
    body.put("faculty", "SoICT");
    body.put("academicProgram", "Computer Science");
    body.put("enrollmentStatus", "STUDYING");
    body.put("gender", "MALE");

    MockHttpServletResponse response = submit(student, body);

    assertThat(response.getStatus()).isEqualTo(200);
    JsonNode data = json.readTree(response.getContentAsString()).get("data");
    assertThat(data.get("status").asText()).isEqualTo("PENDING");
    assertThat(data.get("studentId").asText()).isEqualTo(id);
    assertThat(data.get("submittedAt").asText()).isNotBlank();
    assertThat(data.get("version").asLong()).isZero();
    assertThat(data.get("email").asText()).contains("@example.test");
    Map<String, Object> row =
        jdbc.queryForMap("SELECT * FROM student WHERE account_id = ?", student.accountId());
    assertThat(row.get("profile_status")).isEqualTo("PENDING");
    assertThat(row.get("full_name_search")).isEqualTo("nguyen van an");
    assertThat(row.get("submitted_at")).isNotNull();
    assertThat(audits("PROFILE_SUBMITTED", student.accountId())).isEqualTo(1);

    MockHttpServletResponse own =
        mvc.perform(get("/api/me/student-profile").cookie(student.cookie()))
            .andReturn()
            .getResponse();
    assertThat(json.readTree(own.getContentAsString()).get("data").get("studentId").asText())
        .isEqualTo(id);
  }

  @Test
  @Tag("AC-S1-F02-013-02")
  void beforeSubmissionTheOwnProfileIs404() throws Exception {
    Session student = sessions.student("unsubmitted");
    assertThat(
            mvc.perform(get("/api/me/student-profile").cookie(student.cookie()))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(404);
  }

  @Test
  @Tag("AC-S1-F02-013-03")
  @Tag("BR-AUTH-142")
  void aStudentIdHeldByAPendingOrApprovedProfileIsTakenButNotByARejectedOne() throws Exception {
    Session holder = sessions.student("holder");
    String id = uniqueStudentId();
    assertThat(submit(holder, profile(id, "Holder")).getStatus()).isEqualTo(200);

    Session other = sessions.student("other");
    MockHttpServletResponse taken = submit(other, profile(id, "Other"));
    assertThat(taken.getStatus()).isEqualTo(409);
    assertThat(taken.getContentAsString()).contains("\"code\":\"STUDENT_ID_TAKEN\"");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM student WHERE account_id = ?", Long.class, other.accountId()))
        .as("nothing changed")
        .isZero();

    jdbc.update(
        "UPDATE student SET profile_status = 'APPROVED', reviewed_at = now(), reviewed_by = ?,"
            + " reviewed_by_role = 'HOUSING_MANAGER'"
            + " WHERE account_id = ?",
        holder.accountId(),
        holder.accountId());
    assertThat(submit(other, profile(id, "Other")).getStatus()).as("APPROVED").isEqualTo(409);

    String rejectedId = uniqueStudentId();
    Session rejected = sessions.student("rejected");
    submit(rejected, profile(rejectedId, "Rejected"));
    jdbc.update(
        "UPDATE student SET profile_status = 'REJECTED', reviewed_at = now(), reviewed_by = ?,"
            + " reviewed_by_role = 'HOUSING_MANAGER', rejection_reason = 'wrong' WHERE account_id = ?",
        holder.accountId(),
        rejected.accountId());
    assertThat(submit(other, profile(rejectedId, "Other")).getStatus())
        .as("a REJECTED profile does not reserve its ID")
        .isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F02-013-04")
  void eachInvalidFieldIsNamed() throws Exception {
    Session student = sessions.student("invalid");
    Map<String, String> cases = new LinkedHashMap<>();
    cases.put("studentId", "{\"fullName\":\"A\"}");
    cases.put("fullName", "{\"studentId\":\"" + uniqueStudentId() + "\"}");
    cases.put("studentId ", "{\"studentId\":\"" + "1".repeat(21) + "\",\"fullName\":\"A\"}");
    cases.put("fullName ", "{\"studentId\":\"1\",\"fullName\":\"" + "a".repeat(201) + "\"}");
    cases.put(
        "enrollmentStatus",
        "{\"studentId\":\"1\",\"fullName\":\"A\",\"enrollmentStatus\":\"EXPELLED\"}");
    cases.put("gender", "{\"studentId\":\"1\",\"fullName\":\"A\",\"gender\":\"X\"}");
    cases.put(
        "phone", "{\"studentId\":\"1\",\"fullName\":\"A\",\"phone\":\"" + "9".repeat(21) + "\"}");
    cases.put("status", "{\"studentId\":\"1\",\"fullName\":\"A\",\"status\":\"APPROVED\"}");
    for (Map.Entry<String, String> c : cases.entrySet()) {
      MockHttpServletResponse response = submitRaw(student, c.getValue());
      assertThat(response.getStatus()).as(c.getKey()).isEqualTo(400);
      assertThat(response.getContentAsString())
          .contains("\"code\":\"VALIDATION_FAILED\"")
          .contains("\"field\":\"" + c.getKey().strip() + "\"");
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM student WHERE account_id = ?",
                Long.class,
                student.accountId()))
        .isZero();
  }

  @Test
  @Tag("AC-S1-F02-013-08")
  @Tag("BR-AUTH-158")
  @Tag("BR-AUTH-159")
  void afterApprovalOnlyThePhoneMayChangeAndTheStudentIdNever() throws Exception {
    Session student = sessions.student("approved");
    Session manager = sessions.staff("manager", RoleCode.HOUSING_MANAGER);
    String id = uniqueStudentId();
    Map<String, Object> body = profile(id, "Trần Thị Bình");
    body.put("phone", "0900000000");
    submit(student, body);
    jdbc.update(
        "UPDATE student SET profile_status = 'APPROVED', reviewed_at = now(), reviewed_by = ?,"
            + " reviewed_by_role = 'HOUSING_MANAGER'"
            + " WHERE account_id = ?",
        manager.accountId(),
        student.accountId());

    for (String field : List.of("studentId", "fullName", "faculty", "gender")) {
      Map<String, Object> changed = new LinkedHashMap<>(body);
      changed.put(
          field,
          "studentId".equals(field)
              ? uniqueStudentId()
              : "gender".equals(field) ? "FEMALE" : "Changed");
      MockHttpServletResponse response = submit(student, changed);
      assertThat(response.getStatus()).as(field).isEqualTo(403);
    }
    Map<String, Object> phoneOnly = new LinkedHashMap<>(body);
    phoneOnly.put("phone", "0911111111");
    MockHttpServletResponse saved = submit(student, phoneOnly);
    assertThat(saved.getStatus()).isEqualTo(200);
    JsonNode data = json.readTree(saved.getContentAsString()).get("data");
    assertThat(data.get("status").asText()).isEqualTo("APPROVED");
    assertThat(data.get("phone").asText()).isEqualTo("0911111111");
    assertThat(
            jdbc.queryForObject(
                "SELECT student_id FROM student WHERE account_id = ?",
                String.class,
                student.accountId()))
        .isEqualTo(id);
  }

  @Test
  @Tag("AC-S1-F02-013-07")
  void aStaffAccountHasNoStudentProfileToSubmit() throws Exception {
    Session manager = sessions.staff("staff-submit", RoleCode.HOUSING_MANAGER);
    assertThat(submit(manager, profile(uniqueStudentId(), "Staff")).getStatus()).isEqualTo(403);
  }

  // helpers ---------------------------------------------------------------------------------------

  static String uniqueStudentId() {
    return "S" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
  }

  static Map<String, Object> profile(String studentId, String fullName) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("studentId", studentId);
    body.put("fullName", fullName);
    return body;
  }

  private MockHttpServletResponse submit(Session session, Map<String, Object> body)
      throws Exception {
    return submitRaw(session, json.writeValueAsString(body));
  }

  private MockHttpServletResponse submitRaw(Session session, String body) throws Exception {
    return mvc.perform(
            put("/api/me/student-profile")
                .with(csrf())
                .cookie(session.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andReturn()
        .getResponse();
  }

  private long audits(String event, UUID target) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = ? AND target_id = ?",
        Long.class,
        event,
        target.toString());
  }
}
