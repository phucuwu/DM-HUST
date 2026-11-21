package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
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
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * AC-S1-F02-011-06: the password exists only as an Argon2id hash in {@code user_account}, and no
 * response of {@code register}, {@code login} or {@code getMe} carries the password, the hash or a
 * field named for either.
 */
@AutoConfigureMockMvc
class PasswordStorageIT extends PostgresIT {

  private static final String PASSWORD = "Mật khẩu dài của tôi 2026";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;

  @Test
  @Tag("AC-S1-F02-011-06")
  void thePasswordIsStoredOnlyAsAnArgon2HashAndNoResponseCarriesIt() throws Exception {
    String email = IdentityFixtures.email("storage");
    MockHttpServletResponse registered =
        mvc.perform(json(post("/api/auth/register"), Map.of("email", email, "password", PASSWORD)))
            .andReturn()
            .getResponse();
    assertThat(registered.getStatus()).isEqualTo(201);
    UUID id =
        UUID.fromString(
            json.readTree(registered.getContentAsString()).get("data").get("accountId").asText());

    String hash =
        jdbc.queryForObject(
            "SELECT password_hash FROM user_account WHERE id = ?", String.class, id);
    assertThat(hash).startsWith("{argon2}$argon2id$").doesNotContain(PASSWORD);
    String hashBody = hash.substring(hash.lastIndexOf('$') + 1);

    MockHttpServletResponse login =
        mvc.perform(json(post("/api/auth/login"), Map.of("email", email, "password", PASSWORD)))
            .andReturn()
            .getResponse();
    assertThat(login.getStatus()).isEqualTo(200);
    Cookie access = login.getCookie(AuthCookies.ACCESS);
    assertThat(access).isNotNull();

    MockHttpServletResponse me =
        mvc.perform(get("/api/me").cookie(new Cookie(AuthCookies.ACCESS, access.getValue())))
            .andReturn()
            .getResponse();
    assertThat(me.getStatus()).isEqualTo(200);

    for (MockHttpServletResponse response : List.of(registered, login, me)) {
      String body = response.getContentAsString();
      assertThat(body).doesNotContain(PASSWORD).doesNotContain(hashBody).doesNotContain("argon2");
      List<String> fields = new ArrayList<>();
      collectFieldNames(json.readTree(body), fields);
      assertThat(fields).doesNotContain("password", "passwordHash", "password_hash", "hash");
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE target_id = ?"
                    + " AND (coalesce(new_values::text, '') LIKE '%argon2%'"
                    + " OR coalesce(old_values::text, '') LIKE '%argon2%')",
                Long.class, id.toString()))
        .as("no hash in the audit trail")
        .isZero();
  }

  private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
      org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
      Map<String, String> body)
      throws Exception {
    return request
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(body));
  }

  private static void collectFieldNames(JsonNode node, List<String> out) {
    if (node.isObject()) {
      node.properties()
          .forEach(e -> {
            out.add(e.getKey());
            collectFieldNames(e.getValue(), out);
          });
    } else if (node.isArray()) {
      node.forEach(child -> collectFieldNames(child, out));
    }
  }
}
