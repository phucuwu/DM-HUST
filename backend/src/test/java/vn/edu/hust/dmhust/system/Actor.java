package vn.edu.hust.dmhust.system;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockPart;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * One person at a browser: a cookie jar over MockMvc and the production security filter chain.
 *
 * <p>Sign-in goes through {@code GET /api/auth/csrf} and {@code POST /api/auth/login}; the {@code
 * access_token}, {@code refresh_token} and {@code XSRF-TOKEN} cookies the server sets are kept and
 * sent back as a browser would (by cookie path), and every unsafe request carries the {@code
 * X-XSRF-TOKEN} header copied from the {@code XSRF-TOKEN} cookie (SD-05). No {@code csrf()} post
 * processor, no test authentication and no token minted outside the application is used.
 */
public final class Actor {

  private static final Set<String> SAFE = Set.of("GET", "HEAD", "OPTIONS");

  /** A response: status, raw body and the parsed envelope (null when empty or not JSON). */
  public record Reply(int status, String raw, JsonNode body) {

    public JsonNode data() {
      return body == null ? null : body.get("data");
    }

    public String errorCode() {
      return body == null || body.get("error") == null
          ? null
          : body.get("error").get("code").asText();
    }

    public UUID id(String field) {
      return UUID.fromString(data().get(field).asText());
    }

    @Override
    public String toString() {
      return status + " " + raw;
    }
  }

  private final MockMvc mvc;
  private final ObjectMapper json;
  private final String name;
  private final String email;
  private final String password;
  private final Map<String, Cookie> jar = new ConcurrentHashMap<>();
  private volatile UUID accountId;

  public Actor(MockMvc mvc, ObjectMapper json, String name, String email, String password) {
    this.mvc = mvc;
    this.json = json;
    this.name = name;
    this.email = email;
    this.password = password;
  }

  public String name() {
    return name;
  }

  public String email() {
    return email;
  }

  public UUID accountId() {
    return accountId;
  }

  void accountId(UUID id) {
    this.accountId = id;
  }

  /** Forgets every cookie, as a closed browser. */
  public void forget() {
    jar.clear();
  }

  /** Signs in through the public routes; returns the login reply. */
  public Reply signIn() {
    jar.clear();
    Reply login =
        post("/api/auth/login", Map.of("email", email, "password", password)); // fetches CSRF first
    if (login.status() == 200) {
      accountId = UUID.fromString(login.data().get("accountId").asText());
    }
    return login;
  }

  public Reply get(String path) {
    return send(HttpMethod.GET, path, null);
  }

  public Reply post(String path, Object body) {
    return send(HttpMethod.POST, path, body);
  }

  public Reply put(String path, Object body) {
    return send(HttpMethod.PUT, path, body);
  }

  public Reply patch(String path, Object body) {
    return send(HttpMethod.PATCH, path, body);
  }

  /** A JSON request; {@code body} is a JSON string or an object Jackson writes. */
  public Reply send(HttpMethod method, String path, Object body) {
    MockHttpServletRequestBuilder request = MockMvcRequestBuilders.request(method, path);
    if (body != null) {
      request
          .contentType(MediaType.APPLICATION_JSON)
          .content(body instanceof String s ? s : json.writeValueAsString(body));
    }
    return perform(request, method.name(), path);
  }

  /** A multipart POST with one file and text parts. */
  public Reply upload(String path, MockMultipartFile file, Map<String, String> texts) {
    MockMultipartHttpServletRequestBuilder request = MockMvcRequestBuilders.multipart(path);
    request.file(file);
    texts.forEach(request::param);
    return perform(request, "POST", path);
  }

  /** A POST whose body is the file itself, as the Finance evidence route takes it. */
  public Reply postRaw(String path, MediaType type, byte[] content) {
    return perform(
        MockMvcRequestBuilders.post(path).contentType(type).content(content), "POST", path);
  }

  /** A multipart form sent as a browser does: every field, and one PDF file, is a part. */
  public Reply submitForm(String path, String fileField, byte[] pdf, Map<String, String> fields) {
    MockMultipartHttpServletRequestBuilder request = MockMvcRequestBuilders.multipart(path);
    MockPart file = new MockPart(fileField, fileField + ".pdf", pdf);
    file.getHeaders().setContentType(MediaType.APPLICATION_PDF);
    request.part(file);
    fields.forEach(
        (name, value) -> request.part(new MockPart(name, value.getBytes(StandardCharsets.UTF_8))));
    return perform(request, "POST", path);
  }

  private Reply perform(
      AbstractMockHttpServletRequestBuilder<?> request, String method, String path) {
    if (!SAFE.contains(method)) {
      if (!jar.containsKey("XSRF-TOKEN")) {
        Reply csrf = get("/api/auth/csrf");
        if (csrf.status() != 204 || !jar.containsKey("XSRF-TOKEN")) {
          throw new IllegalStateException(name + ": no XSRF-TOKEN cookie: " + csrf);
        }
      }
      request.header("X-XSRF-TOKEN", jar.get("XSRF-TOKEN").getValue());
    }
    for (Cookie cookie : jar.values()) {
      String cookiePath = cookie.getPath();
      if (cookiePath == null || path.startsWith(cookiePath)) {
        request.cookie(new Cookie(cookie.getName(), cookie.getValue()));
      }
    }
    try {
      MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
      for (Cookie set : response.getCookies()) {
        if (set.getMaxAge() == 0 || set.getValue() == null || set.getValue().isEmpty()) {
          jar.remove(set.getName());
        } else {
          jar.put(set.getName(), set);
        }
      }
      String raw = response.getContentAsString(StandardCharsets.UTF_8);
      JsonNode parsed = null;
      if (!raw.isEmpty() && raw.trim().startsWith("{")) {
        parsed = json.readTree(raw);
      }
      return new Reply(response.getStatus(), raw, parsed);
    } catch (Exception e) {
      throw new IllegalStateException(name + ": " + method + " " + path, e);
    }
  }
}
