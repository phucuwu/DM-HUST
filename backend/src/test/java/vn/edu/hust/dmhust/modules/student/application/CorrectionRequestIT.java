package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S1-F03 T041, T043, T044: student correction requests and their decision (US-S1-F03-008). */
class CorrectionRequestIT extends StudentApiIT {

  static final String OWN = "/api/me/student-profile/correction-requests";
  static final String QUEUE = "/api/correction-requests";

  static Map<String, Object> request(Map<String, Object> changes, String reason) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("changes", changes);
    if (reason != null) {
      body.put("reason", reason);
    }
    return body;
  }

  static Map<String, Object> changes(Object... pairs) {
    Map<String, Object> changes = new LinkedHashMap<>();
    for (int i = 0; i < pairs.length; i += 2) {
      changes.put((String) pairs[i], pairs[i + 1]);
    }
    return changes;
  }

  private UUID submitted(Session student, Map<String, Object> changes) throws Exception {
    MockHttpServletResponse response = post(OWN, student, request(changes, "My name is wrong"));
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    return UUID.fromString(data(response).get("requestId").asText());
  }

  private long requests(UUID account) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM profile_correction_request WHERE account_id = ?",
        Long.class,
        account);
  }

  @Test
  @Tag("AC-S1-F03-008-01")
  void anApprovedStudentFilesAnOpenRequestAndTheProfileIsUnchanged() throws Exception {
    Session student = fx.approved("ask");
    Map<String, Object> profile = studentRow(student.accountId());
    String email = IdentityFixtures.email("requested");

    MockHttpServletResponse response =
        post(OWN, student, request(changes("fullName", "Lê Thị Hoa", "email", email), "Typo"));

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    JsonNode created = data(response);
    assertThat(created.get("status").asText()).isEqualTo("OPEN");
    assertThat(created.at("/changes/fullName").asText()).isEqualTo("Lê Thị Hoa");
    assertThat(created.get("reason").asText()).isEqualTo("Typo");
    assertThat(created.has("studentId")).as("own view").isFalse();
    assertThat(studentRow(student.accountId())).isEqualTo(profile);
    assertThat(emailOf(student.accountId())).isNotEqualTo(email);
    String audit =
        jdbc.queryForObject(
            "SELECT new_values::text FROM audit_event WHERE event_type = 'CORRECTION_REQUESTED'"
                + " AND target_id = ?",
            String.class,
            student.accountId().toString());
    assertThat(json.readTree(audit).get("actorRole").asText()).isEqualTo("STUDENT");
  }

  @Test
  @Tag("AC-S1-F03-008-02")
  @Tag("BR-AUTH-160")
  void anInvalidRequestNamesEachProblemAndStoresNothing() throws Exception {
    Session student = fx.approved("invalid-ask");
    List<Map<String, Object>> bodies = new ArrayList<>();
    bodies.add(request(changes("studentId", "S999"), "reason"));
    bodies.add(request(changes("phone", "0911111111"), "reason"));
    bodies.add(request(changes(), "reason"));
    bodies.add(request(changes("fullName", "Ok Name"), null));
    bodies.add(request(changes("email", "not-an-email"), "reason"));
    bodies.add(request(changes("fullName", "x".repeat(201)), "reason"));
    bodies.add(request(changes("gender", "UNKNOWN"), "reason"));
    List<String> fields =
        List.of(
            "changes.studentId",
            "changes.phone",
            "changes",
            "reason",
            "changes.email",
            "changes.fullName",
            "changes.gender");
    for (int i = 0; i < bodies.size(); i++) {
      MockHttpServletResponse response = post(OWN, student, bodies.get(i));
      assertThat(response.getStatus()).as(fields.get(i)).isEqualTo(400);
      assertThat(response.getContentAsString()).contains("\"field\":\"" + fields.get(i) + "\"");
    }
    assertThat(requests(student.accountId())).isZero();
    assertThat(audits("CORRECTION_REQUESTED", student.accountId())).isZero();
  }

  @Test
  @Tag("AC-S1-F03-008-04")
  void aStudentWhoseProfileIsNotApprovedIsForbidden() throws Exception {
    for (Session student :
        List.of(
            fx.unsubmitted("ask-none"), fx.pending("ask-pending"), fx.rejected("ask-rejected"))) {
      MockHttpServletResponse response =
          post(OWN, student, request(changes("fullName", "New Name"), "reason"));
      assertThat(response.getStatus()).isEqualTo(403);
      assertThat(code(response)).isEqualTo("PROFILE_NOT_APPROVED");
    }
  }

  @Test
  @Tag("AC-S1-F03-008-05")
  void theAdministratorQueueListsOpenRequestsOldestFirstAndOtherRolesAreForbidden()
      throws Exception {
    jdbc.update(
        "UPDATE profile_correction_request SET status = 'REJECTED', decided_at = now(),"
            + " decided_by = ?, decision_reason = 'cleanup' WHERE status = 'OPEN'",
        fx.administrator().accountId());
    List<UUID> order = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      order.add(submitted(fx.approved("queue-" + i), changes("faculty", "Faculty " + i)));
    }
    jdbc.update(
        "UPDATE profile_correction_request SET submitted_at = now() + interval '1 day'"
            + " WHERE id IN (?, ?)",
        order.get(1),
        order.get(2));
    order.subList(1, 3).sort(java.util.Comparator.comparing(UUID::toString));
    JsonNode page = data(get(QUEUE + "?status=OPEN&size=2", fx.administrator()));
    assertThat(page.get("totalElements").asLong()).isEqualTo(3);
    assertThat(page.get("items").get(0).get("requestId").asText())
        .isEqualTo(order.get(0).toString());
    assertThat(page.get("items").get(1).get("requestId").asText())
        .isEqualTo(order.get(1).toString());
    assertThat(page.get("items").get(0).get("fullName").asText()).isEqualTo("Student queue-0");
    JsonNode last = data(get(QUEUE + "?status=OPEN&size=2&page=1", fx.administrator()));
    assertThat(last.get("totalElements").asLong()).isEqualTo(3);
    assertThat(last.get("items").size()).isEqualTo(1);
    assertThat(last.at("/items/0/requestId").asText()).isEqualTo(order.get(2).toString());
    JsonNode beyond = data(get(QUEUE + "?status=OPEN&size=2&page=2", fx.administrator()));
    assertThat(beyond.get("items").size()).isZero();
    assertThat(beyond.get("totalElements").asLong()).isEqualTo(3);
    for (Session other :
        List.of(
            fx.manager(),
            fx.staff(RoleCode.ACCOMMODATION_STAFF),
            fx.staff(RoleCode.FINANCE_STAFF),
            fx.staff(RoleCode.MAINTENANCE_STAFF),
            fx.approved("queue-student"))) {
      assertThat(get(QUEUE + "?status=OPEN", other).getStatus()).isEqualTo(403);
    }
  }

  @Test
  @Tag("AC-S1-F03-008-06")
  void anApprovalAppliesTheValuesAndAuditsTheDecisionAndTheChange() throws Exception {
    Session student = fx.approved("approve-ask");
    String email = IdentityFixtures.email("approved-request");
    UUID request = submitted(student, changes("fullName", "Phạm Minh", "email", email));

    MockHttpServletResponse response =
        post(QUEUE + "/" + request + "/approve", fx.administrator(), null);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    assertThat(data(response).get("status").asText()).isEqualTo("APPROVED");
    assertThat(studentRow(student.accountId()).get("full_name")).isEqualTo("Phạm Minh");
    assertThat(emailOf(student.accountId())).isEqualTo(email);
    assertThat(audits("CORRECTION_REQUEST_APPROVED", student.accountId())).isEqualTo(1);
    assertThat(audits("PROFILE_CORRECTED", student.accountId())).isEqualTo(1);
    JsonNode own = data(get(OWN, student)).get("items").get(0);
    assertThat(own.get("status").asText()).isEqualTo("APPROVED");
    assertThat(data(get("/api/me/student-profile", student)).get("fullName").asText())
        .isEqualTo("Phạm Minh");
    assertThat(data(get("/api/me", student)).get("fullName").asText())
        .as("the pages greet the student by this name (AC-S1-F06-004-01)")
        .isEqualTo("Phạm Minh");
  }

  @Test
  @Tag("AC-S1-F03-008-07")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-144")
  @Tag("BR-AUTH-146")
  void anApprovalWhoseEmailIsNowTakenAppliesNothingAndLeavesTheRequestOpen() throws Exception {
    Session student = fx.approved("taken-ask");
    Session other = fx.approved("taken-other");
    String email = IdentityFixtures.email("contested");
    UUID request = submitted(student, changes("fullName", "Should Not Apply", "email", email));
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", fx.version(other.accountId()));
    body.put("email", email.toUpperCase());
    assertThat(patch("/api/students/" + other.accountId(), fx.administrator(), body).getStatus())
        .isEqualTo(200);
    Map<String, Object> profile = studentRow(student.accountId());

    MockHttpServletResponse response =
        post(QUEUE + "/" + request + "/approve", fx.administrator(), null);

    assertThat(response.getStatus()).isEqualTo(409);
    assertThat(code(response)).isEqualTo("EMAIL_ALREADY_USED");
    assertThat(studentRow(student.accountId())).isEqualTo(profile);
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM profile_correction_request WHERE id = ?",
                String.class,
                request))
        .isEqualTo("OPEN");
    assertThat(audits("CORRECTION_REQUEST_APPROVED", student.accountId())).isZero();
  }

  @Test
  @Tag("AC-S1-F03-008-08")
  void aRejectionNeedsAReasonWhichTheStudentSeesAndThenMayAskAgain() throws Exception {
    Session student = fx.approved("reject-ask");
    UUID request = submitted(student, changes("faculty", "Wrong"));

    MockHttpServletResponse noReason =
        post(QUEUE + "/" + request + "/reject", fx.administrator(), Map.of());
    assertThat(noReason.getStatus()).isEqualTo(400);
    assertThat(noReason.getContentAsString()).contains("\"field\":\"reason\"");

    MockHttpServletResponse rejected =
        post(
            QUEUE + "/" + request + "/reject",
            fx.administrator(),
            Map.of("reason", "The faculty is correct"));
    assertThat(rejected.getStatus()).isEqualTo(200);
    assertThat(data(rejected).get("status").asText()).isEqualTo("REJECTED");
    JsonNode own = data(get(OWN, student)).get("items").get(0);
    assertThat(own.get("decisionReason").asText()).isEqualTo("The faculty is correct");
    submitted(student, changes("faculty", "Asked again"));
  }

  @Test
  @Tag("AC-S1-F03-008-09")
  @Tag("BR-AUTH-04")
  void aStudentSeesOnlyTheirOwnRequestsAndOtherStaffCannotDecide() throws Exception {
    Session a = fx.approved("own-requests-a");
    Session b = fx.approved("own-requests-b");
    UUID aRequest = submitted(a, changes("faculty", "A"));
    UUID bRequest = submitted(b, changes("faculty", "B"));

    JsonNode own = data(get(OWN, a));
    assertThat(own.get("totalElements").asLong()).isEqualTo(1);
    assertThat(own.get("items").get(0).get("requestId").asText()).isEqualTo(aRequest.toString());
    assertThat(get(OWN + "?requestId=" + bRequest, a).getStatus()).isEqualTo(400);
    assertThat(get(OWN + "/" + bRequest, a).getStatus()).isIn(403, 404, 405);
    for (Session staff :
        List.of(
            fx.manager(),
            fx.staff(RoleCode.ACCOMMODATION_STAFF),
            fx.staff(RoleCode.FINANCE_STAFF),
            fx.staff(RoleCode.MAINTENANCE_STAFF))) {
      assertThat(post(QUEUE + "/" + bRequest + "/approve", staff, null).getStatus()).isEqualTo(403);
      assertThat(
              post(QUEUE + "/" + bRequest + "/reject", staff, Map.of("reason", "no")).getStatus())
          .isEqualTo(403);
    }
    assertThat(post(QUEUE + "/" + bRequest + "/approve", a, null).getStatus()).isEqualTo(403);
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM profile_correction_request WHERE id = ?",
                String.class,
                bRequest))
        .isEqualTo("OPEN");
  }
}
