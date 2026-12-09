package vn.edu.hust.dmhust.modules.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.startup.BootstrapAdministratorHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * AC-S1-F02-009-02: with sentinel secrets everywhere, every S1-F02 flow runs with application
 * logging at DEBUG (more than {@code local} and {@code default}, which keep the defaults), and no
 * sentinel appears in any log line, audit row or response body, except the temporary password in
 * the one reset response to the administrator.
 */
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(
    properties = {
      "DMS_JWT_SIGNING_KEY=" + SecretLeakIT.SIGNING_KEY,
      "DMS_RATE_LIMIT_KEY=" + SecretLeakIT.SIGNING_KEY,
      "logging.level.vn.edu.hust=DEBUG"
    })
class SecretLeakIT extends PostgresIT {

  /** Base64 of "Sentinel-JWT-Signing-Key-0123456". */
  static final String SIGNING_KEY = "U2VudGluZWwtSldULVNpZ25pbmctS2V5LTAxMjM0NTY=";

  private static final String PASSWORD_1 = "Sentinel-Pass-One-7f3a91";
  private static final String PASSWORD_2 = "Sentinel-Pass-Two-4b8c22";
  private static final String PASSWORD_3 = "Sentinel-Pass-Three-9d1e57";
  private static final String BOOTSTRAP_PASSWORD = "Sentinel-Bootstrap-6a2f80";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired BootstrapAdministratorHandler bootstrap;

  private final List<String> bodies = new ArrayList<>();
  private final List<String> secrets = new ArrayList<>();

  @Test
  @Tag("AC-S1-F02-009-02")
  void noSecretReachesALogAnAuditRowOrAResponse(CapturedOutput output) throws Exception {
    secrets.addAll(
        List.of(
            SIGNING_KEY,
            "Sentinel-JWT-Signing-Key",
            PASSWORD_1,
            PASSWORD_2,
            PASSWORD_3,
            BOOTSTRAP_PASSWORD));

    // Registration, sign-in, getMe, a wrong password, then lockout.
    String email = IdentityFixtures.email("leak");
    UUID account =
        UUID.fromString(
            data(perform(
                    json(
                        post("/api/auth/register"),
                        Map.of("email", email, "password", PASSWORD_1))))
                .get("accountId")
                .asText());
    secrets.add(hash(account));
    MockHttpServletResponse login =
        perform(json(post("/api/auth/login"), Map.of("email", email, "password", PASSWORD_1)));
    Cookie access = cookie(login, AuthCookies.ACCESS);
    Cookie refresh = cookie(login, AuthCookies.REFRESH);
    perform(get("/api/me").cookie(access));
    perform(json(post("/api/auth/login"), Map.of("email", email, "password", PASSWORD_2)));

    // Profile submission, password change, refresh, logout.
    perform(
        json(
                put("/api/me/student-profile"),
                Map.of(
                    "studentId",
                    "L" + UUID.randomUUID().toString().substring(0, 10),
                    "fullName",
                    "Leak Test"))
            .cookie(access));
    perform(
        json(
                post("/api/me/password"),
                Map.of("currentPassword", PASSWORD_1, "newPassword", PASSWORD_2))
            .cookie(access));
    secrets.add(hash(account));
    MockHttpServletResponse refreshed =
        perform(post("/api/auth/refresh").with(csrf()).cookie(refresh));
    Cookie access2 = cookie(refreshed, AuthCookies.ACCESS);
    Cookie refresh2 = cookie(refreshed, AuthCookies.REFRESH);
    perform(post("/api/auth/refresh").with(csrf()).cookie(refresh)); // reuse: revokes
    perform(post("/api/auth/logout").with(csrf()).cookie(access2));

    // Administrator reset; the temporary password may appear in that one response only.
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);
    TestSessions.Session admin = sessions.staff("leak-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    MockHttpServletResponse reset =
        mvc.perform(
                post("/api/accounts/" + account + "/password-reset")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .content("{\"reason\":\"Synthetic test reason\"}")
                    .with(csrf())
                    .cookie(admin.cookie()))
            .andReturn()
            .getResponse();
    String temporary =
        json.readTree(reset.getContentAsString()).get("data").get("temporaryPassword").asText();
    assertThat(reset.getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
    secrets.add(temporary);
    secrets.add(hash(account));
    MockHttpServletResponse forced =
        perform(json(post("/api/auth/login"), Map.of("email", email, "password", temporary)));
    Cookie access3 = cookie(forced, AuthCookies.ACCESS);
    perform(
        json(
                post("/api/me/password"),
                Map.of("currentPassword", temporary, "newPassword", PASSWORD_3))
            .cookie(access3));
    secrets.add(hash(account));
    for (int i = 0; i < 6; i++) {
      try {
        signIn.signIn(email, "Sentinel-Wrong-" + i);
      } catch (DomainException expected) {
        // lockout path
      }
    }

    // Bootstrap with a weak and then a valid sentinel password (logged paths).
    bootstrap.run(
        new BootstrapAdministratorHandler.Settings(
            IdentityFixtures.email("leak-boot"), "short", "Admin"));
    bootstrap.run(
        new BootstrapAdministratorHandler.Settings(
            IdentityFixtures.email("leak-boot"), BOOTSTRAP_PASSWORD, "Admin"));

    for (Cookie token : List.of(access, refresh, access2, refresh2, access3)) {
      secrets.add(token.getValue());
    }
    String logs = output.getAll();
    assertThat(logs)
        .as("the capture sees the application's own log lines")
        .contains("DMS_BOOTSTRAP_ADMIN_PASSWORD breaks the password policy");
    String audit =
        String.join(
            "\n",
            jdbc.queryForList(
                "SELECT coalesce(old_values::text, '') || ' ' || coalesce(new_values::text, '')"
                    + " || ' ' || coalesce(reason, '') FROM audit_event",
                String.class));
    for (String secret : secrets) {
      assertThat(logs).as("logs contain a secret").doesNotContain(secret);
      assertThat(audit).as("audit contains a secret").doesNotContain(secret);
      for (String body : bodies) {
        assertThat(body).as("a response body contains a secret").doesNotContain(secret);
      }
    }
    assertThat(bodies).isNotEmpty();
  }

  private MockHttpServletRequestBuilder json(
      MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
    return request
        .with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(body));
  }

  private MockHttpServletResponse perform(MockHttpServletRequestBuilder request) throws Exception {
    MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
    bodies.add(response.getContentAsString());
    return response;
  }

  private tools.jackson.databind.JsonNode data(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).get("data");
  }

  private static Cookie cookie(MockHttpServletResponse response, String name) {
    Cookie cookie = response.getCookie(name);
    assertThat(cookie).as(name).isNotNull();
    return new Cookie(name, cookie.getValue());
  }

  private String hash(UUID account) {
    String hash =
        jdbc.queryForObject(
            "SELECT password_hash FROM user_account WHERE id = ?", String.class, account);
    return hash.substring(hash.lastIndexOf('$') + 1);
  }
}
