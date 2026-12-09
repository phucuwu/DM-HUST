package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** DEC BQ-27c: the administrator reset (US-S1-F02-012). */
@AutoConfigureMockMvc
class AdminPasswordResetIT extends PostgresIT {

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
  @Tag("AC-S1-F02-012-04")
  void aResetShowsATemporaryPasswordOnceEndsEverySessionAndForcesAChange() throws Exception {
    Session admin = sessions.staff("admin", RoleCode.SYSTEM_ADMINISTRATOR);
    String email = IdentityFixtures.email("reset-target");
    UUID target = new IdentityFixtures(jdbc).student(email, TestSessions.PASSWORD);
    SignedInResult first = signIn.signIn(email, TestSessions.PASSWORD);
    SignedInResult second = signIn.signIn(email, TestSessions.PASSWORD);

    MockHttpServletResponse response = reset(admin, target);

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
    String temporary =
        json.readTree(response.getContentAsString()).get("data").get("temporaryPassword").asText();
    assertThat(temporary).hasSize(16).doesNotContainAnyWhitespaces().matches("[^0O1lI]+");
    for (SignedInResult old : List.of(first, second)) {
      assertThat(
              mvc.perform(
                      get("/api/me")
                          .cookie(
                              new jakarta.servlet.http.Cookie(
                                  "access_token", codec.encode(old.accountId(), old.sessionId()))))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .isEqualTo(401);
    }
    SignedInResult next = signIn.signIn(email, temporary);
    assertThat(
            mvc.perform(
                    get("/api/me")
                        .cookie(
                            new jakarta.servlet.http.Cookie(
                                "access_token", codec.encode(next.accountId(), next.sessionId()))))
                .andReturn()
                .getResponse()
                .getContentAsString())
        .contains("PASSWORD_CHANGE_REQUIRED");
    String audit =
        jdbc.queryForObject(
            "SELECT coalesce(new_values::text, '') || coalesce(old_values::text, '')"
                + " FROM audit_event WHERE event_type = 'PASSWORD_RESET' AND target_id = ?"
                + " AND actor_account_id = ?",
            String.class,
            target.toString(),
            admin.accountId());
    assertThat(audit).doesNotContain(temporary).doesNotContain("argon2");
  }

  @Test
  @Tag("AC-S1-F02-012-05")
  void aNonAdministratorOrAnAdministratorTargetingItselfIsForbiddenAndNothingChanges()
      throws Exception {
    Session admin = sessions.staff("self-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session target = sessions.student("victim");
    String adminHash = hash(admin.accountId());
    String targetHash = hash(target.accountId());

    MockHttpServletResponse self = reset(admin, admin.accountId());
    assertThat(self.getStatus()).isEqualTo(403);
    assertThat(hash(admin.accountId())).isEqualTo(adminHash);

    for (RoleCode role :
        List.of(
            RoleCode.HOUSING_MANAGER,
            RoleCode.ACCOMMODATION_STAFF,
            RoleCode.FINANCE_STAFF,
            RoleCode.MAINTENANCE_STAFF)) {
      Session other = sessions.staff("not-admin", role);
      assertThat(reset(other, target.accountId()).getStatus()).as(role.name()).isEqualTo(403);
    }
    assertThat(hash(target.accountId())).isEqualTo(targetHash);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE event_type = 'PASSWORD_RESET'"
                    + " AND target_id IN (?, ?)",
                Long.class,
                admin.accountId().toString(),
                target.accountId().toString()))
        .isZero();
  }

  private MockHttpServletResponse reset(Session as, UUID target) throws Exception {
    return mvc.perform(
            post("/api/accounts/" + target + "/password-reset")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Synthetic test reason\"}")
                .with(csrf())
                .cookie(as.cookie()))
        .andReturn()
        .getResponse();
  }

  private String hash(UUID account) {
    return jdbc.queryForObject(
        "SELECT password_hash FROM user_account WHERE id = ?", String.class, account);
  }
}
