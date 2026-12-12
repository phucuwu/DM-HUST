package vn.edu.hust.dmhust.modules.student;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S1-F03 T016: Student accounts in each profile state (not submitted, PENDING, APPROVED, REJECTED)
 * and staff accounts per role. Accounts are signed in through {@link TestSessions}; profiles are
 * submitted and reviewed through the S1-F02 operations, never by writing the profile tables.
 */
public final class StudentFixtures {

  private final MockMvc mvc;
  private final ObjectMapper json;
  private final TestSessions sessions;
  private Session manager;
  private Session reviewer;
  private Session administrator;

  public StudentFixtures(
      MockMvc mvc,
      ObjectMapper json,
      JdbcTemplate jdbc,
      ManageSessionHandler signIn,
      DmsJwtCodec codec) {
    this.mvc = mvc;
    this.json = json;
    this.sessions = new TestSessions(jdbc, signIn, codec);
  }

  public static String uniqueStudentId() {
    return "S" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
  }

  /** A full profile body with a fresh Student ID. */
  public static Map<String, Object> profile(String fullName) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("studentId", uniqueStudentId());
    body.put("fullName", fullName);
    body.put("phone", "0912345678");
    body.put("faculty", "School of ICT");
    body.put("academicProgram", "Computer Science");
    body.put("enrollmentStatus", "STUDYING");
    body.put("gender", "FEMALE");
    return body;
  }

  public Session staff(RoleCode... roles) {
    return sessions.staff("staff", roles);
  }

  /**
   * An Accommodation Staff member shared by this fixture set, to review profiles (S2-F12 slice S8,
   * AC-S2-F12-009-01; Housing Manager reviewed them in Sprint 1).
   */
  public Session reviewer() {
    if (reviewer == null) {
      reviewer = staff(RoleCode.ACCOMMODATION_STAFF);
    }
    return reviewer;
  }

  /** A Housing Manager shared by this fixture set, for the Housing Manager's reads. */
  public Session manager() {
    if (manager == null) {
      manager = staff(RoleCode.HOUSING_MANAGER);
    }
    return manager;
  }

  /** A System Administrator shared by this fixture set. */
  public Session administrator() {
    if (administrator == null) {
      administrator = staff(RoleCode.SYSTEM_ADMINISTRATOR);
    }
    return administrator;
  }

  /** A registered Student without a profile. */
  public Session unsubmitted(String prefix) {
    return sessions.student(prefix);
  }

  public Session pending(String prefix) throws Exception {
    return pending(prefix, profile("Student " + prefix));
  }

  public Session pending(String prefix, Map<String, Object> profile) throws Exception {
    Session student = sessions.student(prefix);
    MockHttpServletResponse response =
        call(HttpMethod.PUT, "/api/me/student-profile", student, profile);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return student;
  }

  public Session approved(String prefix) throws Exception {
    return approved(prefix, profile("Student " + prefix));
  }

  public Session approved(String prefix, Map<String, Object> profile) throws Exception {
    Session student = pending(prefix, profile);
    review(student.accountId(), "approve", null);
    return student;
  }

  public Session rejected(String prefix) throws Exception {
    Session student = pending(prefix);
    review(student.accountId(), "reject", "Photo missing");
    return student;
  }

  /** The reviewer approves or rejects the PENDING profile of {@code account}. */
  public void review(UUID account, String action, String reason) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", version(account));
    if (reason != null) {
      body.put("reason", reason);
    }
    MockHttpServletResponse response =
        call(HttpMethod.POST, "/api/student-profiles/" + account + "/" + action, reviewer(), body);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
  }

  /** The profile version as a System Administrator reads it. */
  public long version(UUID account) throws Exception {
    MockHttpServletResponse response =
        call(HttpMethod.GET, "/api/students/" + account, administrator(), null);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return data(response).get("version").asLong();
  }

  /** Calls {@code url} as {@code session} (null: anonymous) with a CSRF token and a JSON body. */
  public MockHttpServletResponse call(HttpMethod method, String url, Session session, Object body)
      throws Exception {
    // A GET needs no CSRF token; csrf() would add a _csrf query parameter, which the own-data
    // operations rightly refuse.
    MockHttpServletRequestBuilder request = request(method, url);
    if (method != HttpMethod.GET) {
      request.with(csrf());
    }
    if (session != null) {
      request.cookie(session.cookie());
    }
    if (body != null) {
      request
          .contentType(MediaType.APPLICATION_JSON)
          .content(body instanceof String text ? text : json.writeValueAsString(body));
    }
    return mvc.perform(request).andReturn().getResponse();
  }

  public JsonNode data(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).get("data");
  }

  public JsonNode error(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).get("error");
  }
}
