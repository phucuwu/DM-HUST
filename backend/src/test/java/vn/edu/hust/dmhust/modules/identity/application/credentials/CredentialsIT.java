package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * Base of the S2-F12 slice S4 integration tests: a movable clock, the recording mail double,
 * MockMvc and synthetic sessions. Every subclass shares this one test context.
 */
@AutoConfigureMockMvc
@Import({MutableClockConfig.class, RecordingCredentialMail.Config.class})
abstract class CredentialsIT extends PostgresIT {

  static final String REASON = "Synthetic test reason";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired MutableClock clock;
  @Autowired RecordingCredentialMail mail;

  TestSessions sessions;

  @BeforeEach
  void credentialFixtures() {
    sessions = new TestSessions(jdbc, signIn, codec);
    mail.reset(null);
  }

  MockHttpServletResponse action(Session as, UUID target, String action, Object reason)
      throws Exception {
    MockHttpServletRequestBuilder request =
        post("/api/accounts/" + target + "/" + action).with(csrf()).cookie(as.cookie());
    if (reason != null) {
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("reason", reason);
      request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }
    return mvc.perform(request).andReturn().getResponse();
  }

  JsonNode data(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).get("data");
  }

  JsonNode error(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).get("error");
  }

  String emailOf(UUID account) {
    return jdbc.queryForObject(
        "SELECT login_email FROM user_account WHERE id = ?", String.class, account);
  }

  String hashOf(UUID account) {
    return jdbc.queryForObject(
        "SELECT password_hash FROM user_account WHERE id = ?", String.class, account);
  }
}
