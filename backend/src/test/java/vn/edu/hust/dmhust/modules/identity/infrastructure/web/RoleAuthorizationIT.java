package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.modules.identity.application.SignIn;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * T076: the role matrix of US-S1-F02-005 over HTTP, against the real S1-F03 and S1-F04 endpoints,
 * with real DMS sessions (sign-in, roles read from {@code account_role}, then the module's own
 * check). Each refused call uses a valid request, so a 403 is the permission check and not a
 * validation error. The occupancy dashboard and the rent and capacity history reads of
 * AC-S1-F02-005-06 are S1-F05 endpoints, which do not exist yet.
 */
@AutoConfigureMockMvc
class RoleAuthorizationIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired SignIn signIn;
  @Autowired DmsJwtCodec codec;

  private TestSessions sessions;
  private Session manager;
  private UUID building;
  private UUID roomType;
  private UUID room;

  @BeforeEach
  void housing() throws Exception {
    sessions = new TestSessions(jdbc, signIn, codec);
    manager = sessions.staff("rbac-manager", RoleCode.HOUSING_MANAGER);
    building = created(call(HttpMethod.POST, "/api/buildings", buildingBody(), manager));
    roomType = created(call(HttpMethod.POST, "/api/room-types", roomTypeBody(), manager));
    room = created(call(HttpMethod.POST, "/api/rooms", roomBody(), manager));
  }

  @Test
  @Tag("AC-S1-F02-005-01")
  @Tag("BR-AUTH-04")
  void aStudentApprovedOrNotGetsNoStaffOrAdministratorOperation() throws Exception {
    Session pending = sessions.student("rbac-pending");
    Session approved = approvedStudent("rbac-approved");
    Session other = approvedStudent("rbac-other");
    List<Call> staffOperations =
        List.of(
            new Call(HttpMethod.POST, "/api/buildings", buildingBody()),
            new Call(HttpMethod.POST, "/api/room-types", roomTypeBody()),
            new Call(HttpMethod.POST, "/api/rooms", roomBody()),
            new Call(
                HttpMethod.POST,
                "/api/rooms/" + room + "/status",
                "{\"status\":\"UNDER_MAINTENANCE\"}"),
            new Call(HttpMethod.GET, "/api/students", null),
            new Call(HttpMethod.GET, "/api/students/" + other.accountId(), null),
            new Call(HttpMethod.GET, "/api/student-profiles?status=PENDING", null),
            new Call(HttpMethod.GET, "/api/admin/correction-requests", null),
            new Call(
                HttpMethod.PATCH,
                "/api/admin/students/" + other.accountId(),
                "{\"version\":0,\"fullName\":\"Changed By Student\"}"),
            new Call(
                HttpMethod.POST, "/api/admin/accounts/" + other.accountId() + "/deactivate", null),
            new Call(
                HttpMethod.POST,
                "/api/admin/accounts/" + other.accountId() + "/password-reset",
                null));
    for (Call op : staffOperations) {
      MockHttpServletResponse asPending = call(op.method(), op.path(), op.body(), pending);
      assertThat(asPending.getStatus()).as("pending student: " + op).isEqualTo(403);
      assertThat(code(asPending)).isIn("PROFILE_NOT_APPROVED", "FORBIDDEN");

      MockHttpServletResponse asApproved = call(op.method(), op.path(), op.body(), approved);
      assertThat(asApproved.getStatus()).as("approved student: " + op).isEqualTo(403);
      assertThat(code(asApproved)).as("approved student: " + op).isEqualTo("FORBIDDEN");
    }
    assertThat(isActive(other.accountId())).isTrue();
  }

  @Test
  @Tag("AC-S1-F02-005-02")
  @Tag("BR-AUTH-04")
  void aStudentNeverSeesAnotherStudentsProfileNorLearnsWhetherItExists() throws Exception {
    Session a = approvedStudent("rbac-a");
    Session b = approvedStudent("rbac-b");
    String bStudentId = studentId(b.accountId());
    String bEmail =
        jdbc.queryForObject(
            "SELECT login_email FROM user_account WHERE id = ?", String.class, b.accountId());

    MockHttpServletResponse existing =
        call(HttpMethod.GET, "/api/students/" + b.accountId(), null, a);
    MockHttpServletResponse missing =
        call(HttpMethod.GET, "/api/students/" + UUID.randomUUID(), null, a);

    assertThat(existing.getStatus()).isEqualTo(403);
    assertThat(existing.getContentAsString())
        .doesNotContain(bStudentId)
        .doesNotContain(bEmail)
        .doesNotContain(b.accountId().toString());
    assertThat(missing.getStatus()).as("same answer: existence not revealed").isEqualTo(403);
    assertThat(missing.getContentAsByteArray()).isEqualTo(existing.getContentAsByteArray());

    JsonNode own =
        json.readTree(call(HttpMethod.GET, "/api/me/student-profile", null, a).getContentAsString())
            .get("data");
    assertThat(own.get("studentId").asText()).isEqualTo(studentId(a.accountId()));
  }

  @Test
  @Tag("AC-S1-F02-005-03")
  @Tag("AC-S1-F02-005-06")
  void aSystemAdministratorAloneMayNotChangeRoomsRoomTypesOrBuildings() throws Exception {
    Session admin = sessions.staff("rbac-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    List<Call> housingMutations =
        List.of(
            new Call(HttpMethod.POST, "/api/room-types", roomTypeBody()),
            new Call(
                HttpMethod.PATCH, "/api/room-types/" + roomType, "{\"version\":0,\"name\":\"Zz\"}"),
            new Call(HttpMethod.POST, "/api/room-types/" + roomType + "/deactivate", null),
            new Call(HttpMethod.POST, "/api/rooms", roomBody()),
            new Call(
                HttpMethod.PATCH, "/api/rooms/" + room, "{\"version\":0,\"roomNumber\":\"Z1\"}"),
            new Call(
                HttpMethod.POST,
                "/api/rooms/" + room + "/status",
                "{\"status\":\"UNDER_MAINTENANCE\"}"),
            new Call(HttpMethod.POST, "/api/buildings", buildingBody()),
            new Call(
                HttpMethod.PATCH, "/api/buildings/" + building, "{\"version\":0,\"floorCount\":9}"),
            new Call(HttpMethod.POST, "/api/buildings/" + building + "/deactivate", null),
            new Call(HttpMethod.DELETE, "/api/buildings/" + building, null));
    String before = housingSnapshot();
    for (Call op : housingMutations) {
      MockHttpServletResponse response = call(op.method(), op.path(), op.body(), admin);
      assertThat(response.getStatus()).as(op.toString()).isEqualTo(403);
      assertThat(code(response)).isEqualTo("FORBIDDEN");
    }
    assertThat(housingSnapshot()).as("nothing changed").isEqualTo(before);
  }

  @Test
  @Tag("AC-S1-F02-005-04")
  void accommodationStaffAloneMayNotConfigureRoomsButAHousingManagerMay() throws Exception {
    Session accommodation = sessions.staff("rbac-accommodation", RoleCode.ACCOMMODATION_STAFF);
    for (Call op :
        List.of(
            new Call(HttpMethod.POST, "/api/rooms", roomBody()),
            new Call(HttpMethod.POST, "/api/room-types", roomTypeBody()),
            new Call(
                HttpMethod.POST,
                "/api/rooms/" + room + "/status",
                "{\"status\":\"UNDER_MAINTENANCE\"}"))) {
      MockHttpServletResponse refused = call(op.method(), op.path(), op.body(), accommodation);
      assertThat(refused.getStatus()).as(op.toString()).isEqualTo(403);
      assertThat(code(refused)).isEqualTo("FORBIDDEN");
    }
    assertThat(call(HttpMethod.POST, "/api/rooms", roomBody(), manager).getStatus()).isEqualTo(201);
    assertThat(call(HttpMethod.POST, "/api/room-types", roomTypeBody(), manager).getStatus())
        .isEqualTo(201);
    assertThat(
            call(
                    HttpMethod.POST,
                    "/api/rooms/" + room + "/status",
                    "{\"status\":\"UNDER_MAINTENANCE\"}",
                    manager)
                .getStatus())
        .isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F02-005-05")
  @Tag("BR-AUTH-49")
  @Tag("BR-AUTH-54")
  void anAccountHoldingBothRolesMayDoTheOperationsOfEither() throws Exception {
    Session both =
        sessions.staff("rbac-both", RoleCode.HOUSING_MANAGER, RoleCode.ACCOMMODATION_STAFF);
    Session accommodation = sessions.staff("rbac-as-only", RoleCode.ACCOMMODATION_STAFF);

    assertThat(call(HttpMethod.POST, "/api/buildings", buildingBody(), both).getStatus())
        .as("a Housing Manager operation")
        .isEqualTo(201);
    assertThat(call(HttpMethod.POST, "/api/room-types", roomTypeBody(), both).getStatus())
        .isEqualTo(201);
    MockHttpServletResponse search = call(HttpMethod.GET, "/api/students", null, both);
    assertThat(search.getStatus())
        .as("an operation Accommodation Staff holds (student search)")
        .isEqualTo(200);
    assertThat(call(HttpMethod.GET, "/api/students", null, accommodation).getStatus())
        .isEqualTo(200);
  }

  // helpers ---------------------------------------------------------------------------------------

  private record Call(HttpMethod method, String path, String body) {
    @Override
    public String toString() {
      return method + " " + path;
    }
  }

  private MockHttpServletResponse call(HttpMethod method, String path, String body, Session as)
      throws Exception {
    MockHttpServletRequestBuilder request = request(method, path).cookie(as.cookie());
    if (method != HttpMethod.GET) {
      request.with(csrf());
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return mvc.perform(request).andReturn().getResponse();
  }

  private UUID created(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    return UUID.fromString(
        json.readTree(response.getContentAsString()).get("data").get("id").asText());
  }

  private String code(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).path("error").path("code").asText();
  }

  private Session approvedStudent(String prefix) throws Exception {
    Session student = sessions.student(prefix);
    String id = "R" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    MockHttpServletResponse submitted =
        call(
            HttpMethod.PUT,
            "/api/me/student-profile",
            "{\"studentId\":\"" + id + "\",\"fullName\":\"Role Test\"}",
            student);
    assertThat(submitted.getStatus()).isEqualTo(200);
    jdbc.update(
        "UPDATE student SET profile_status = 'APPROVED', reviewed_at = now(), reviewed_by = ?"
            + " WHERE account_id = ?",
        manager.accountId(),
        student.accountId());
    return student;
  }

  private String studentId(UUID account) {
    return jdbc.queryForObject(
        "SELECT student_id FROM student WHERE account_id = ?", String.class, account);
  }

  private boolean isActive(UUID account) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT is_active FROM user_account WHERE id = ?", Boolean.class, account));
  }

  private String housingSnapshot() {
    return jdbc.queryForObject(
        "SELECT (SELECT count(*) FROM building) || '/' || (SELECT coalesce(sum(version), 0) FROM"
            + " building) || '/' || (SELECT count(*) FROM room_type) || '/' || (SELECT"
            + " coalesce(sum(version), 0) FROM room_type) || '/' || (SELECT count(*) FROM room)"
            + " || '/' || (SELECT coalesce(sum(version), 0) FROM room)",
        String.class);
  }

  private String buildingBody() {
    return "{\"code\":\"Z"
        + UUID.randomUUID().toString().substring(0, 8)
        + "\",\"address\":\"1 Dai Co Viet\",\"floorCount\":3}";
  }

  private String roomTypeBody() {
    return "{\"name\":\"Type " + UUID.randomUUID() + "\",\"bedCapacity\":2,\"monthlyRent\":1}";
  }

  private String roomBody() {
    return "{\"buildingId\":\""
        + building
        + "\",\"floor\":\"1\",\"roomNumber\":\"R"
        + UUID.randomUUID().toString().substring(0, 6)
        + "\",\"roomTypeId\":\""
        + roomType
        + "\"}";
  }
}
