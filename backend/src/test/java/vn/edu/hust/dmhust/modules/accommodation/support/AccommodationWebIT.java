package vn.edu.hust.dmhust.modules.accommodation.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** HTTP integration tests of the S2-F14 student endpoints, with real signed-in accounts. */
public abstract class AccommodationWebIT extends AccommodationIT {

  /** A response: its status and parsed body. */
  public record Response(int status, JsonNode body) {

    public JsonNode data() {
      return body.get("data");
    }

    public String errorCode() {
      return body.get("error").get("code").asText();
    }

    public JsonNode error() {
      return body.get("error");
    }
  }

  @Autowired protected MockMvc mvc;
  @Autowired protected ObjectMapper json;
  @Autowired private ManageSessionHandler signIn;
  @Autowired private DmsJwtCodec codec;

  protected StudentFixtures students;

  @BeforeEach
  void webSetUp() {
    students = new StudentFixtures(mvc, json, jdbc, signIn, codec);
  }

  /** Calls with a CSRF token on unsafe methods; {@code session} null is anonymous. */
  protected Response call(HttpMethod method, String url, Session session, Object body)
      throws Exception {
    return parse(students.call(method, url, session, body));
  }

  /** An unsafe call without any CSRF token. */
  protected Response callWithoutCsrf(HttpMethod method, String url, Session session)
      throws Exception {
    var request = request(method, url);
    if (session != null) {
      request.cookie(session.cookie());
    }
    return parse(mvc.perform(request).andReturn().getResponse());
  }

  private Response parse(MockHttpServletResponse response) throws Exception {
    String content = response.getContentAsString();
    return new Response(response.getStatus(), content.isEmpty() ? null : json.readTree(content));
  }
}
