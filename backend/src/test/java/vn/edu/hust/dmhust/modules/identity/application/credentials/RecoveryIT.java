package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * Base of the S2-F12 slice S5 tests: the four public recovery endpoints, called from a source
 * address of the test's own so the per-address limit of one test never reaches another.
 */
abstract class RecoveryIT extends CredentialsIT {

  static final String NEW_PASSWORD = "a recovered passphrase 2026";

  Instant t0;
  String address;
  Session admin;

  @BeforeEach
  void recoveryFixtures() {
    t0 =
        Instant.parse("2026-12-08T02:00:00Z")
            .plus(Duration.ofDays(ThreadLocalRandom.current().nextInt(1000)));
    clock.set(t0);
    address = "10." + octet() + "." + octet() + "." + octet();
    admin = sessions.staff("recovery-admin", RoleCode.SYSTEM_ADMINISTRATOR);
  }

  MockHttpServletResponse publicPost(String path, Map<String, Object> body) throws Exception {
    return publicPostFrom(address, path, body);
  }

  MockHttpServletResponse publicPostFrom(String source, String path, Map<String, Object> body)
      throws Exception {
    return mvc.perform(
            post(path)
                .with(csrf())
                .with(request -> {
                  request.setRemoteAddr(source);
                  return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andReturn()
        .getResponse();
  }

  MockHttpServletResponse requestReplacement(String email) throws Exception {
    return publicPost("/api/auth/temporary-password/replacement-requests", Map.of("email", email));
  }

  MockHttpServletResponse confirm(String token) throws Exception {
    return publicPost("/api/auth/temporary-password/confirmations", Map.of("token", token));
  }

  MockHttpServletResponse requestReset(String email) throws Exception {
    return publicPost("/api/auth/password-reset-requests", Map.of("email", email));
  }

  MockHttpServletResponse completeReset(String token, String newPassword) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("token", token);
    body.put("newPassword", newPassword);
    return publicPost("/api/auth/password-resets", body);
  }

  /** A Student whose administrator reset left a pending temporary password; returns it. */
  String withTemporaryPassword(UUID target) throws Exception {
    MockHttpServletResponse response = action(admin, target, "password-reset", REASON);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return data(response).get("temporaryPassword").asText();
  }

  boolean signsIn(UUID account, String password) {
    try {
      signIn.signIn(emailOf(account), password);
      return true;
    } catch (DomainException refused) {
      return false;
    }
  }

  long openSessions(UUID account) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM dms_session WHERE account_id = ? AND revoked_at IS NULL",
        Long.class,
        account);
  }

  long links(UUID account, String purpose) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM account_action_link WHERE account_id = ? AND purpose = ?",
        Long.class,
        account,
        purpose);
  }

  void at(Duration sinceStart) {
    clock.set(t0.plus(sinceStart));
  }

  private static int octet() {
    return ThreadLocalRandom.current().nextInt(1, 255);
  }
}
