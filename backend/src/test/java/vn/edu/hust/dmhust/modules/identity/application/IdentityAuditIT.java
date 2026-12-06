package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.application.startup.SeedStaffAccountsHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * AC-S1-F02-009-01 (BR-AUTH-86, 96): every identity event writes exactly one audit row with the
 * right actor type, an actor account only for USER, its target, outcome and time.
 */
@AutoConfigureMockMvc
class IdentityAuditIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired SeedStaffAccountsHandler seeder;

  @Test
  @Tag("AC-S1-F02-009-01")
  @Tag("BR-AUTH-86")
  @Tag("BR-AUTH-96")
  void everyIdentityEventIsAuditedOnceWithItsActor() throws Exception {
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);

    // ACCOUNT_REGISTERED by SYSTEM
    String email = IdentityFixtures.email("audit-reg");
    MockHttpServletResponse registered =
        mvc.perform(
                post("/api/auth/register")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        json.writeValueAsString(
                            Map.of("email", email, "password", TestSessions.PASSWORD))))
            .andReturn()
            .getResponse();
    UUID student =
        UUID.fromString(
            json.readTree(registered.getContentAsString()).get("data").get("accountId").asText());
    assertOne(IdentityAuditEvents.ACCOUNT_REGISTERED, student, "SYSTEM", null, "SUCCESS");

    // LOGIN_LOCKED by SYSTEM
    for (int i = 0; i < 5; i++) {
      try {
        signIn.signIn(email, "wrong passphrase");
      } catch (DomainException expected) {
        // counted
      }
    }
    assertOne(IdentityAuditEvents.LOGIN_LOCKED, student, "SYSTEM", null, "SUCCESS");

    // PASSWORD_CHANGED by USER
    Session staff = sessions.staff("audit-change", RoleCode.FINANCE_STAFF);
    mvc.perform(
            post("/api/me/password")
                .with(csrf())
                .cookie(staff.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "currentPassword",
                            TestSessions.PASSWORD,
                            "newPassword",
                            "another long passphrase"))))
        .andReturn();
    assertOne(
        IdentityAuditEvents.PASSWORD_CHANGED,
        staff.accountId(),
        "USER",
        staff.accountId(),
        "SUCCESS");

    // PASSWORD_RESET by USER (the administrator)
    Session admin = sessions.staff("audit-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.staff("audit-target", RoleCode.MAINTENANCE_STAFF);
    mvc.perform(
            post("/api/accounts/" + target.accountId() + "/password-reset")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Synthetic test reason\"}")
                .with(csrf())
                .cookie(admin.cookie()))
        .andReturn();
    assertOne(
        IdentityAuditEvents.PASSWORD_RESET,
        target.accountId(),
        "USER",
        admin.accountId(),
        "SUCCESS");

    // PROFILE_SUBMITTED, PROFILE_REJECTED, PROFILE_APPROVED by USER
    Session applicant = sessions.student("audit-profile");
    // S2-F12 slice S8 (AC-S2-F12-009-01): Accommodation Staff review profiles.
    Session manager = sessions.staff("audit-reviewer", RoleCode.ACCOMMODATION_STAFF);
    long version = submit(applicant);
    assertOne("PROFILE_SUBMITTED", applicant.accountId(), "USER", applicant.accountId(), "SUCCESS");
    review(manager, applicant, "reject", version, "Blurry photo");
    assertOne("PROFILE_REJECTED", applicant.accountId(), "USER", manager.accountId(), "SUCCESS");
    version = submit(applicant);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE event_type = 'PROFILE_SUBMITTED'"
                    + " AND target_id = ? AND actor_account_id = ?",
                Long.class,
                applicant.accountId().toString(),
                applicant.accountId()))
        .as("one row per submission")
        .isEqualTo(2);
    review(manager, applicant, "approve", version, null);
    assertOne("PROFILE_APPROVED", applicant.accountId(), "USER", manager.accountId(), "SUCCESS");

    // SESSIONS_REVOKED by SYSTEM (refresh-token reuse)
    String reuseEmail = IdentityFixtures.email("audit-reuse");
    UUID reuseAccount = new IdentityFixtures(jdbc).student(reuseEmail, TestSessions.PASSWORD);
    SignedInResult session = signIn.signIn(reuseEmail, TestSessions.PASSWORD);
    refresh(session.refreshToken());
    refresh(session.refreshToken());
    assertOne(IdentityAuditEvents.SESSIONS_REVOKED, reuseAccount, "SYSTEM", null, "SUCCESS");

    // ACCOUNT_SEEDED by SEED
    String seeded = IdentityFixtures.email("audit-seed");
    seeder.seed(
        List.of(
            new SeedStaffAccountsHandler.Seed(
                "DMS_SEED_HOUSING_MANAGER",
                RoleCode.HOUSING_MANAGER,
                seeded,
                "Seeded Manager",
                "Seeded demo passphrase")));
    UUID seededId =
        jdbc.queryForObject(
            "SELECT id FROM user_account WHERE login_email = ?", UUID.class, seeded);
    assertOne(IdentityAuditEvents.ACCOUNT_SEEDED, seededId, "SEED", null, "SUCCESS");
  }

  @Test
  @Tag("AC-S1-F02-009-01")
  @Tag("BR-AUTH-86")
  @Tag("BR-AUTH-96")
  void bootstrapEventsAreAuditedByBootstrap() {
    String db = SharedPostgres.freshDatabase();
    Map<String, String> props = AppRunner.database(db);
    props.put("DMS_BOOTSTRAP_ADMIN_EMAIL", IdentityFixtures.email("audit-boot"));
    props.put("DMS_BOOTSTRAP_ADMIN_PASSWORD", "Initial admin passphrase 2026");
    props.put("DMS_BOOTSTRAP_ADMIN_FULL_NAME", "Admin");
    AppRunner.start(props, null).close();
    try (ConfigurableApplicationContext app = AppRunner.start(props, null)) {
      JdbcTemplate db2 = app.getBean(JdbcTemplate.class);
      for (String[] expected :
          List.of(
              new String[] {IdentityAuditEvents.BOOTSTRAP_COMPLETED, "SUCCESS"},
              new String[] {IdentityAuditEvents.BOOTSTRAP_REJECTED, "REJECTED"})) {
        List<Map<String, Object>> rows =
            db2.queryForList(
                "SELECT * FROM audit_event WHERE event_type = ? AND target_id = 'INITIAL_ADMIN'",
                expected[0]);
        assertThat(rows).as(expected[0]).hasSize(1);
        assertThat(rows.get(0))
            .containsEntry("actor_type", "BOOTSTRAP")
            .containsEntry("actor_account_id", null)
            .containsEntry("target_type", "SYSTEM_BOOTSTRAP")
            .containsEntry("outcome", expected[1]);
        assertThat(rows.get(0).get("occurred_at")).isNotNull();
      }
    }
  }

  private void assertOne(String event, UUID target, String actorType, UUID actor, String outcome) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM audit_event WHERE event_type = ? AND target_id = ?",
            event,
            target.toString());
    assertThat(rows).as(event).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("actor_type")).as(event).isEqualTo(actorType);
    assertThat(row.get("actor_account_id")).as(event).isEqualTo(actor);
    assertThat(row.get("outcome")).as(event).isEqualTo(outcome);
    assertThat(row.get("occurred_at")).as(event).isNotNull();
    assertThat(row.get("target_type")).as(event).isNotNull();
  }

  private long submit(Session student) throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                put("/api/me/student-profile")
                    .with(csrf())
                    .cookie(student.cookie())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        json.writeValueAsString(
                            Map.of(
                                "studentId",
                                "A" + UUID.randomUUID().toString().substring(0, 12),
                                "fullName",
                                "Audit Student"))))
            .andReturn()
            .getResponse();
    return json.readTree(response.getContentAsString()).get("data").get("version").asLong();
  }

  private void review(Session manager, Session student, String action, long version, String reason)
      throws Exception {
    Map<String, Object> body =
        reason == null ? Map.of("version", version) : Map.of("version", version, "reason", reason);
    mvc.perform(
            post("/api/student-profiles/" + student.accountId() + "/" + action)
                .with(csrf())
                .cookie(manager.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andReturn();
  }

  private void refresh(String token) throws Exception {
    mvc.perform(
            post("/api/auth/refresh").with(csrf()).cookie(new Cookie(AuthCookies.REFRESH, token)))
        .andReturn();
  }
}
