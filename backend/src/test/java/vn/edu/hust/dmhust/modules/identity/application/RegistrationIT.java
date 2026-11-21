package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.support.PostgresIT;

/** Self-registration against the real schema (US-S1-F02-010; T032). */
@AutoConfigureMockMvc
class RegistrationIT extends PostgresIT {

  private static final String PASSWORD = "a long passphrase";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;

  @Test
  @Tag("AC-S1-F02-010-02")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-144")
  @Tag("BR-AUTH-145")
  @Tag("BR-AUTH-146")
  void anEmailDifferingOnlyInCaseAndSpacesFromAnInactiveAccountIsRefusedAndNothingChanges()
      throws Exception {
    String local = "dup" + UUID.randomUUID().toString().substring(0, 8);
    UUID existing = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, password_hash, is_active,"
            + " deactivated_at, created_at, updated_at, version)"
            + " VALUES (?, ?, 'STUDENT', '{argon2}x', false, now(), now(), now(), 0)",
        existing,
        local + "@x.com");
    Map<String, Object> before =
        jdbc.queryForMap("SELECT * FROM user_account WHERE id = ?", existing);
    long accountsBefore = count("SELECT count(*) FROM user_account");
    long auditsBefore = count("SELECT count(*) FROM audit_event");

    MockHttpServletResponse response =
        register(" " + local.toUpperCase() + "@X.COM ", PASSWORD).getResponse();

    assertThat(response.getStatus()).isEqualTo(409);
    assertThat(response.getContentAsString()).contains("\"code\":\"EMAIL_ALREADY_USED\"");
    assertThat(count("SELECT count(*) FROM user_account")).isEqualTo(accountsBefore);
    assertThat(count("SELECT count(*) FROM audit_event")).isEqualTo(auditsBefore);
    assertThat(jdbc.queryForMap("SELECT * FROM user_account WHERE id = ?", existing))
        .isEqualTo(before);
  }

  @Test
  @Tag("AC-S1-F02-010-01")
  @Tag("BR-AUTH-58")
  @Tag("BR-AUTH-61")
  @Tag("BR-AUTH-93")
  @Tag("BR-AUTH-96")
  void aNewAccountIsAnActiveStudentWithOnlyTheStudentRoleAndAnArgon2Hash() throws Exception {
    String email = "fresh-" + UUID.randomUUID() + "@example.com";
    MockHttpServletResponse response = register("  " + email + " ", PASSWORD).getResponse();
    assertThat(response.getStatus()).isEqualTo(201);
    UUID id = accountId(response);

    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM user_account WHERE id = ?", id);
    assertThat(row.get("login_email")).as("trimmed").isEqualTo(email);
    assertThat(row.get("classification")).isEqualTo("STUDENT");
    assertThat(row.get("is_active")).isEqualTo(true);
    assertThat(row.get("must_change_password")).isEqualTo(false);
    assertThat(row.get("full_name")).isNull();
    assertThat((String) row.get("password_hash")).startsWith("{argon2}").doesNotContain(PASSWORD);
    assertThat(
            jdbc.queryForList(
                "SELECT role_code FROM account_role WHERE account_id = ?", String.class, id))
        .containsExactly("STUDENT");
    assertThat(count("SELECT count(*) FROM student WHERE account_id = '" + id + "'"))
        .as("the profile is not submitted")
        .isZero();
    assertThat(count("SELECT count(*) FROM dms_session WHERE account_id = '" + id + "'"))
        .as("no session is opened")
        .isZero();
  }

  @Test
  @Tag("AC-S1-F02-010-01")
  @Tag("BR-AUTH-58")
  @Tag("BR-AUTH-61")
  @Tag("BR-AUTH-93")
  @Tag("BR-AUTH-96")
  void aRegistrationWritesOneAccountRegisteredAuditRowBySystemWithoutSecrets() throws Exception {
    String email = "audited-" + UUID.randomUUID() + "@example.com";
    UUID id = accountId(register(email, PASSWORD).getResponse());

    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT event_type, actor_type, actor_account_id, target_type, outcome,"
                + " old_values::text AS old_values, new_values::text AS new_values"
                + " FROM audit_event WHERE target_id = ?",
            id.toString());
    assertThat(rows).hasSize(1);
    Map<String, Object> audit = rows.get(0);
    assertThat(audit.get("event_type")).isEqualTo("ACCOUNT_REGISTERED");
    assertThat(audit.get("actor_type")).isEqualTo("SYSTEM");
    assertThat(audit.get("actor_account_id")).isNull();
    assertThat(audit.get("target_type")).isEqualTo("USER_ACCOUNT");
    assertThat(audit.get("outcome")).isEqualTo("SUCCESS");
    String values = audit.get("new_values") + " " + audit.get("old_values");
    assertThat(values).contains("STUDENT").doesNotContain(PASSWORD).doesNotContain("argon2");
  }

  // helpers ---------------------------------------------------------------------------------------

  private org.springframework.test.web.servlet.MvcResult register(String email, String password)
      throws Exception {
    return mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password))))
        .andReturn();
  }

  private UUID accountId(MockHttpServletResponse response) throws Exception {
    JsonNode body = json.readTree(response.getContentAsString());
    return UUID.fromString(body.get("data").get("accountId").asText());
  }

  private long count(String sql) {
    Long n = jdbc.queryForObject(sql, Long.class);
    return n == null ? 0 : n;
  }
}
