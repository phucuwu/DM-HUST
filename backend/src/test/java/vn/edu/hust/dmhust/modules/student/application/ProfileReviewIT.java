package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionIT.profile;
import static vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionIT.uniqueStudentId;

import java.util.ArrayList;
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

/** The Housing Manager's review (US-S1-F02-013) against the real schema and security chain. */
@AutoConfigureMockMvc
class ProfileReviewIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;

  private TestSessions sessions;
  private Session manager;

  @BeforeEach
  void aManager() {
    sessions = new TestSessions(jdbc, signIn, codec);
    // S2-F12 slice S8 (AC-S2-F12-009-01): Accommodation Staff review profiles since Sprint 2.
    manager = sessions.staff("reviewer", RoleCode.ACCOMMODATION_STAFF);
  }

  @Test
  @Tag("AC-S1-F02-013-05")
  @Tag("AC-S2-F12-009-01")
  @Tag("BR-AUTH-195")
  void anApprovalTakesEffectOnTheStudentsNextRequestWithoutSigningInAgain() throws Exception {
    Session student = sessions.student("approve-me");
    long version = submitted(student);
    assertThat(status(get("/api/student-profiles?status=PENDING"), student))
        .as("still gated")
        .isEqualTo(403);
    assertThat(body(get("/api/student-profiles?status=PENDING"), student))
        .contains("PROFILE_NOT_APPROVED");

    MockHttpServletResponse approved = review(student.accountId(), "approve", version, null);

    assertThat(approved.getStatus()).isEqualTo(200);
    assertThat(json.readTree(approved.getContentAsString()).get("data").get("status").asText())
        .isEqualTo("APPROVED");
    Map<String, Object> row =
        jdbc.queryForMap("SELECT * FROM student WHERE account_id = ?", student.accountId());
    assertThat(row.get("reviewed_by")).isEqualTo(manager.accountId());
    assertThat(row.get("reviewed_by_role")).isEqualTo("ACCOMMODATION_STAFF");
    assertThat(row.get("reviewed_at")).isNotNull();
    assertThat(audits("PROFILE_APPROVED", student.accountId())).isEqualTo(1);
    assertThat(body(get("/api/student-profiles?status=PENDING"), student))
        .as("no longer gated: an ordinary 403 for a non-reviewer")
        .doesNotContain("PROFILE_NOT_APPROVED")
        .contains("\"code\":\"FORBIDDEN\"");
    assertThat(body(get("/api/me"), student)).contains("\"profileStatus\":\"APPROVED\"");
  }

  @Test
  @Tag("AC-S2-F12-009-01")
  void aHousingManagerNoLongerReviewsAndASprintOneReviewKeepsItsRole() throws Exception {
    Session student = sessions.student("sprint-one-review");
    long version = submitted(student);
    Session housingManager = sessions.staff("former-reviewer", RoleCode.HOUSING_MANAGER);

    assertThat(status(get("/api/student-profiles?status=PENDING"), housingManager)).isEqualTo(403);
    assertThat(reviewAs(housingManager, student.accountId(), "approve", version, null).getStatus())
        .isEqualTo(403);
    assertThat(
            jdbc.queryForObject(
                "SELECT profile_status FROM student WHERE account_id = ?",
                String.class,
                student.accountId()))
        .isEqualTo("PENDING");

    // A profile a Housing Manager approved in Sprint 1 (changeset student-006 backfilled the role)
    // keeps that role; a new review records Accommodation Staff.
    jdbc.update(
        "UPDATE student SET profile_status = 'APPROVED', reviewed_at = now(), reviewed_by = ?,"
            + " reviewed_by_role = 'HOUSING_MANAGER' WHERE account_id = ?",
        housingManager.accountId(),
        student.accountId());
    Session admin = sessions.staff("role-reader", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(body(get("/api/students/" + student.accountId()), admin))
        .contains("\"reviewedByRole\":\"HOUSING_MANAGER\"");
  }

  @Test
  @Tag("AC-S1-F02-013-06")
  @Tag("AC-S2-F12-009-01")
  void aRejectionNeedsAReasonAndTheStudentMayResubmitAgainAndAgain() throws Exception {
    Session student = sessions.student("reject-me");
    String id = uniqueStudentId();
    long version = submitted(student, id);

    MockHttpServletResponse noReason = review(student.accountId(), "reject", version, null);
    assertThat(noReason.getStatus()).isEqualTo(400);
    assertThat(noReason.getContentAsString()).contains("\"field\":\"reason\"");
    assertThat(review(student.accountId(), "reject", version, "  ").getStatus()).isEqualTo(400);

    for (int attempt = 1; attempt <= 3; attempt++) {
      String reason = "Photo missing, attempt " + attempt;
      MockHttpServletResponse rejected = review(student.accountId(), "reject", version, reason);
      assertThat(rejected.getStatus()).as("attempt %d", attempt).isEqualTo(200);
      JsonNode own = json.readTree(body(get("/api/me/student-profile"), student)).get("data");
      assertThat(own.get("status").asText()).isEqualTo("REJECTED");
      assertThat(own.get("rejectionReason").asText()).isEqualTo(reason);

      MockHttpServletResponse resubmitted =
          mvc.perform(
                  put("/api/me/student-profile")
                      .with(csrf())
                      .cookie(student.cookie())
                      .contentType(MediaType.APPLICATION_JSON)
                      .content(json.writeValueAsString(profile(id, "Lê Văn C " + attempt))))
              .andReturn()
              .getResponse();
      JsonNode data = json.readTree(resubmitted.getContentAsString()).get("data");
      assertThat(data.get("status").asText()).isEqualTo("PENDING");
      assertThat(data.get("rejectionReason").isNull()).isTrue();
      version = data.get("version").asLong();
    }
    assertThat(audits("PROFILE_REJECTED", student.accountId())).isEqualTo(3);
  }

  @Test
  @Tag("AC-S1-F02-013-07")
  @Tag("AC-S2-F12-009-01")
  @Tag("AC-S2-F12-012-01")
  void everyOtherRoleIsForbiddenToReviewOrList() throws Exception {
    Session student = sessions.student("target");
    long version = submitted(student);
    List<Session> others = new ArrayList<>();
    for (RoleCode role :
        List.of(
            RoleCode.SYSTEM_ADMINISTRATOR,
            RoleCode.HOUSING_MANAGER,
            RoleCode.FINANCE_STAFF,
            RoleCode.MAINTENANCE_STAFF)) {
      others.add(sessions.staff("other-" + role, role));
    }
    Session approvedStudent = sessions.student("approved-student");
    submitted(approvedStudent);
    jdbc.update(
        "UPDATE student SET profile_status = 'APPROVED', reviewed_at = now(), reviewed_by = ?, reviewed_by_role = 'ACCOMMODATION_STAFF'"
            + " WHERE account_id = ?",
        manager.accountId(),
        approvedStudent.accountId());
    others.add(approvedStudent);

    for (Session other : others) {
      assertThat(status(get("/api/student-profiles?status=PENDING"), other)).isEqualTo(403);
      assertThat(reviewAs(other, student.accountId(), "approve", version, null).getStatus())
          .isEqualTo(403);
      assertThat(reviewAs(other, student.accountId(), "reject", version, "no").getStatus())
          .isEqualTo(403);
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT profile_status FROM student WHERE account_id = ?",
                String.class,
                student.accountId()))
        .isEqualTo("PENDING");
  }

  @Test
  @Tag("AC-S1-F02-013-11")
  @Tag("AC-S2-F12-009-01")
  void theListHasOnlyPendingProfilesOldestFirstInPagesOfTwentyByDefault() throws Exception {
    jdbc.update(
        "UPDATE student SET profile_status = 'REJECTED', reviewed_at = now(),"
            + " reviewed_by = ?, reviewed_by_role = 'ACCOMMODATION_STAFF', rejection_reason = 'cleanup' WHERE profile_status = 'PENDING'",
        manager.accountId());
    List<UUID> order = new ArrayList<>();
    for (int i = 0; i < 23; i++) {
      Session student = sessions.student("queue");
      submitted(student);
      jdbc.update(
          "UPDATE student SET submitted_at = now() - make_interval(mins => ?) WHERE account_id = ?",
          100 - i,
          student.accountId());
      order.add(student.accountId());
    }
    Session approved = sessions.student("not-pending");
    submitted(approved);
    jdbc.update(
        "UPDATE student SET profile_status = 'APPROVED', reviewed_at = now(), reviewed_by = ?, reviewed_by_role = 'ACCOMMODATION_STAFF'"
            + " WHERE account_id = ?",
        manager.accountId(),
        approved.accountId());

    JsonNode first =
        json.readTree(body(get("/api/student-profiles?status=PENDING"), manager)).get("data");
    assertThat(first.get("size").asInt()).isEqualTo(20);
    assertThat(first.get("totalElements").asLong()).isEqualTo(23);
    assertThat(first.get("items")).hasSize(20);
    List<String> ids = new ArrayList<>();
    first.get("items").forEach(item -> ids.add(item.get("accountId").asText()));
    JsonNode second =
        json.readTree(body(get("/api/student-profiles?status=PENDING&page=1"), manager))
            .get("data");
    second.get("items").forEach(item -> ids.add(item.get("accountId").asText()));
    assertThat(ids).containsExactlyElementsOf(order.stream().map(UUID::toString).toList());
    first
        .get("items")
        .forEach(item -> assertThat(item.get("status").asText()).isEqualTo("PENDING"));

    assertThat(status(get("/api/student-profiles?status=PENDING&size=101"), manager))
        .isEqualTo(400);
    assertThat(status(get("/api/student-profiles?status=PENDING&size=100"), manager))
        .isEqualTo(200);
    assertThat(status(get("/api/student-profiles?status=APPROVED"), manager)).isEqualTo(400);
  }

  // helpers ---------------------------------------------------------------------------------------

  private long submitted(Session student) throws Exception {
    return submitted(student, uniqueStudentId());
  }

  private long submitted(Session student, String studentId) throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                put("/api/me/student-profile")
                    .with(csrf())
                    .cookie(student.cookie())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(profile(studentId, "Student " + studentId))))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    return json.readTree(response.getContentAsString()).get("data").get("version").asLong();
  }

  /**
   * AC-S2-F12-012-02 and contract change C-11: a review is audited with its actor, the previous and
   * new status, and a rejection's reason in the audit reason column, not only in the values.
   */
  @Test
  @Tag("AC-S2-F12-012-02")
  void aReviewIsAuditedWithItsActorStatusesAndTheRejectionReason() throws Exception {
    Session student = sessions.student("audit-review");
    long version = submitted(student, uniqueStudentId());

    assertThat(review(student.accountId(), "reject", version, "Ảnh thẻ bị mờ").getStatus())
        .isEqualTo(200);

    Map<String, Object> rejected =
        jdbc.queryForMap(
            "SELECT actor_account_id, outcome, reason, old_values::text AS old,"
                + " new_values::text AS new FROM audit_event"
                + " WHERE event_type = 'PROFILE_REJECTED' AND target_id = ?",
            student.accountId().toString());
    assertThat(rejected.get("actor_account_id")).isEqualTo(manager.accountId());
    assertThat(rejected.get("outcome")).isEqualTo("SUCCESS");
    assertThat(rejected.get("reason")).isEqualTo("Ảnh thẻ bị mờ");
    assertThat((String) rejected.get("old")).contains("PENDING");
    assertThat((String) rejected.get("new")).contains("REJECTED");
  }

  private MockHttpServletResponse review(UUID account, String action, long version, String reason)
      throws Exception {
    return reviewAs(manager, account, action, version, reason);
  }

  private MockHttpServletResponse reviewAs(
      Session as, UUID account, String action, long version, String reason) throws Exception {
    Map<String, Object> body =
        reason == null ? Map.of("version", version) : Map.of("version", version, "reason", reason);
    return mvc.perform(
            post("/api/student-profiles/" + account + "/" + action)
                .with(csrf())
                .cookie(as.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andReturn()
        .getResponse();
  }

  private int status(
      org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
      Session session)
      throws Exception {
    return mvc.perform(request.cookie(session.cookie())).andReturn().getResponse().getStatus();
  }

  private String body(
      org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
      Session session)
      throws Exception {
    return mvc.perform(request.cookie(session.cookie()))
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  private long audits(String event, UUID target) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = ? AND target_id = ?",
        Long.class,
        event,
        target.toString());
  }
}
