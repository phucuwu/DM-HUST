package vn.edu.hust.dmhust.modules.housing.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * T071, dependency DEP-1 (analysis H1; agreed in 08-approval-record A-3): through the real S1-F02
 * sign-in, a Housing Manager may create a building and an Accommodation Staff member may not. This
 * proves that S1-F02 supplies the roles as {@code ROLE_<code>} authorities and the account id as
 * the principal name, which {@link SpringSecurityHousingActor} relies on.
 */
@AutoConfigureMockMvc
class HousingAuthenticationContractIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired SignInHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired ObjectMapper json;

  private MockHttpServletResponse createBuilding(TestSessions.Session session) throws Exception {
    String code = "C" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    return mvc.perform(
            post("/api/buildings")
                .with(csrf())
                .cookie(session.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"code\":\"" + code + "\",\"address\":\"1 Dai Co Viet\",\"floorCount\":4}"))
        .andReturn()
        .getResponse();
  }

  @Test
  @Tag("AC-S1-F04-001-05")
  void theRealSignInGivesHousingItsRolesAndTheAccountId() throws Exception {
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);
    TestSessions.Session manager = sessions.staff("housing-dep1", RoleCode.HOUSING_MANAGER);
    TestSessions.Session staff = sessions.staff("accommodation-dep1", RoleCode.ACCOMMODATION_STAFF);

    MockHttpServletResponse created = createBuilding(manager);
    assertThat(created.getStatus()).isEqualTo(201);
    String id = json.readTree(created.getContentAsString()).get("data").get("id").asText();
    assertThat(
            jdbc.queryForObject(
                "SELECT actor_account_id FROM audit_event WHERE event_type = 'BUILDING_CREATED'"
                    + " AND target_id = ?",
                UUID.class,
                id))
        .as("the principal name is the account id")
        .isEqualTo(manager.accountId());
    assertThat(
            jdbc.queryForObject(
                "SELECT created_by FROM building WHERE id = ?::uuid", UUID.class, id))
        .isEqualTo(manager.accountId());

    assertThat(createBuilding(staff).getStatus()).isEqualTo(403);
  }
}
