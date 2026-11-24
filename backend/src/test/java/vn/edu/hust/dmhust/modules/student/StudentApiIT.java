package vn.edu.hust.dmhust.modules.student;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** Base of the S1-F03 integration tests: the real schema and security chain, and the fixtures. */
@AutoConfigureMockMvc
public abstract class StudentApiIT extends PostgresIT {

  @Autowired protected MockMvc mvc;
  @Autowired protected ObjectMapper json;
  @Autowired protected JdbcTemplate jdbc;
  @Autowired protected SignInHandler signIn;
  @Autowired protected DmsJwtCodec codec;

  protected StudentFixtures fx;

  @BeforeEach
  void studentFixtures() {
    fx = new StudentFixtures(mvc, json, jdbc, signIn, codec);
  }

  protected MockHttpServletResponse get(String url, Session session) throws Exception {
    return fx.call(HttpMethod.GET, url, session, null);
  }

  protected MockHttpServletResponse post(String url, Session session, Object body)
      throws Exception {
    return fx.call(HttpMethod.POST, url, session, body);
  }

  protected MockHttpServletResponse put(String url, Session session, Object body) throws Exception {
    return fx.call(HttpMethod.PUT, url, session, body);
  }

  protected MockHttpServletResponse patch(String url, Session session, Object body)
      throws Exception {
    return fx.call(HttpMethod.PATCH, url, session, body);
  }

  protected JsonNode data(MockHttpServletResponse response) throws Exception {
    return fx.data(response);
  }

  protected String code(MockHttpServletResponse response) throws Exception {
    JsonNode error = fx.error(response);
    return error == null || error.isNull() ? null : error.get("code").asText();
  }

  protected long audits(String event, UUID target) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = ? AND target_id = ?",
        Long.class,
        event,
        target.toString());
  }

  protected Map<String, Object> studentRow(UUID account) {
    return jdbc.queryForMap("SELECT * FROM student WHERE account_id = ?", account);
  }

  protected String emailOf(UUID account) {
    return jdbc.queryForObject(
        "SELECT login_email FROM account_directory WHERE account_id = ?", String.class, account);
  }
}
