package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.support.EnableAllOptInRoutes;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * S3-F21 US-S3-F21-002: refusals that the platform gives every operation of a kind, one dynamic
 * test per operation, driven by the published API reference ({@code docs/api/openapi.json}).
 *
 * <ul>
 *   <li>AC-S3-F21-002-02: an anonymous call to a protected operation, with a valid CSRF token so
 *       that the refusal is about authentication, is answered 401 {@code AUTH_REQUIRED}. An
 *       anonymous caller can change nothing.
 *   <li>AC-S3-F21-002-03: a signed-in call with a malformed UUID in the path, a malformed typed
 *       query parameter or a malformed JSON body is answered 400 in the error envelope, before any
 *       handler runs. Finance routes are covered by their own matrix test (see below).
 * </ul>
 */
@AutoConfigureMockMvc
@EnableAllOptInRoutes
class ApiRefusalIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;

  private record Op(String method, String path, JsonNode node) {
    String id() {
      return method + " " + path;
    }

    boolean open() {
      return node.path("x-dms-public").asBoolean(false);
    }

    String concrete() {
      return path.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
    }
  }

  private List<Op> operations() throws Exception {
    Path here = Path.of("").toAbsolutePath();
    Path root = Files.isDirectory(here.resolve("backend")) ? here : here.getParent();
    JsonNode doc = json.readTree(Files.readString(root.resolve("docs/api/openapi.json")));
    List<Op> ops = new ArrayList<>();
    for (var path : doc.path("paths").properties()) {
      for (var entry : path.getValue().properties()) {
        ops.add(new Op(entry.getKey().toUpperCase(), path.getKey(), entry.getValue()));
      }
    }
    assertThat(ops).hasSizeGreaterThanOrEqualTo(153);
    return ops;
  }

  private static boolean unsafe(String method) {
    return !Set.of("GET", "HEAD", "OPTIONS").contains(method);
  }

  @TestFactory
  @Tag("AC-S3-F21-002-02")
  Stream<DynamicTest> anAnonymousCallToAProtectedOperationIs401() throws Exception {
    return operations().stream()
        .filter(op -> !op.open())
        .map(op ->
            DynamicTest.dynamicTest(
                op.id(),
                () -> {
                  MockHttpServletRequestBuilder call =
                      request(HttpMethod.valueOf(op.method()), op.concrete()).with(csrf());
                  if (unsafe(op.method())) {
                    call.contentType(MediaType.APPLICATION_JSON).content("{}");
                  }
                  MockHttpServletResponse response = mvc.perform(call).andReturn().getResponse();
                  assertThat(response.getStatus()).as(op.id()).isEqualTo(401);
                  assertThat(
                          json.readTree(response.getContentAsString()).at("/error/code").asText())
                      .as(op.id())
                      .isEqualTo("AUTH_REQUIRED");
                }));
  }

  /** The first malformed value this operation takes: a path identifier, a typed query, a body. */
  private static MockHttpServletRequestBuilder malformed(Op op) {
    String uuidVariable = null;
    for (JsonNode p : op.node().path("parameters")) {
      if ("path".equals(p.path("in").asText()) && "uuid".equals(p.at("/schema/format").asText())) {
        uuidVariable = p.path("name").asText();
        break;
      }
    }
    if (uuidVariable != null) {
      String uri = op.path().replace("{" + uuidVariable + "}", "not-a-uuid");
      uri = uri.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
      MockHttpServletRequestBuilder call = request(HttpMethod.valueOf(op.method()), uri);
      if (op.node().at("/requestBody/content").has(MediaType.MULTIPART_FORM_DATA_VALUE)) {
        call.contentType(MediaType.MULTIPART_FORM_DATA);
      } else if (unsafe(op.method())) {
        call.contentType(MediaType.APPLICATION_JSON).content("{}");
      }
      return call;
    }
    if (op.node().has("requestBody")
        && op.node().at("/requestBody/content").has("application/json")) {
      return request(HttpMethod.valueOf(op.method()), op.path())
          .contentType(MediaType.APPLICATION_JSON)
          .content("{");
    }
    for (JsonNode p : op.node().path("parameters")) {
      if (!"query".equals(p.path("in").asText())) {
        continue;
      }
      JsonNode schema = p.path("schema");
      String bad = badValue(schema);
      if (bad != null) {
        return request(
            HttpMethod.valueOf(op.method()), op.path() + "?" + p.path("name").asText() + "=" + bad);
      }
    }
    return null;
  }

  private static String badValue(JsonNode schema) {
    String type = schema.path("type").asText();
    String format = schema.path("format").asText();
    if (schema.has("enum")) {
      return "NOT_A_VALUE";
    }
    return switch (type + "/" + format) {
      case "string/uuid" -> "not-a-uuid";
      case "string/date" -> "not-a-date";
      case "string/date-time" -> "not-a-time";
      case "integer/int32", "integer/int64", "integer/" -> "not-a-number";
      case "boolean/" -> "not-a-boolean";
      default -> null;
    };
  }

  /** A signed-in caller of the operation's audience; the input is refused before any permission. */
  private static HousingPrincipals.Principal callerFor(Op op) {
    if (op.path().startsWith("/api/me")) {
      return HousingPrincipals.STUDENT;
    }
    if (op.path().startsWith("/api/finance")) {
      return HousingPrincipals.FINANCE_STAFF;
    }
    if (op.path().startsWith("/api/buildings")
        || op.path().startsWith("/api/rooms")
        || op.path().startsWith("/api/room-types")
        || op.path().startsWith("/api/occupancy")) {
      return HousingPrincipals.HOUSING_MANAGER;
    }
    if (op.path().startsWith("/api/staff-accounts")
        || op.path().startsWith("/api/accounts")
        || op.path().startsWith("/api/correction-requests")
        || op.path().startsWith("/api/students")) {
      return HousingPrincipals.SYSTEM_ADMINISTRATOR;
    }
    return HousingPrincipals.ACCOMMODATION_STAFF;
  }

  @BeforeEach
  void accounts() {
    HousingPrincipals.ensureAccounts(jdbc);
  }

  @TestFactory
  @Tag("AC-S3-F21-002-03")
  Stream<DynamicTest> aMalformedInputIs400() throws Exception {
    List<DynamicTest> tests = new ArrayList<>();
    for (Op op : operations()) {
      if (op.path().startsWith("/api/finance/")
          && !op.path().startsWith("/api/finance/debt-report")) {
        // Finance authorizes the caller's active role from the database before it reads any input,
        // so a test principal is refused first. FinanceRouteSecurityMatrixHttpIT sends malformed
        // identifiers and queries to every Finance route with real sessions.
        continue;
      }
      MockHttpServletRequestBuilder call = malformed(op);
      if (call == null) {
        continue;
      }
      tests.add(
          DynamicTest.dynamicTest(
              op.id(),
              () -> {
                call.with(csrf()).with(callerFor(op).auth());
                MockHttpServletResponse response = mvc.perform(call).andReturn().getResponse();
                assertThat(response.getStatus()).as(op.id()).isEqualTo(400);
                JsonNode body = json.readTree(response.getContentAsString());
                assertThat(body.has("error")).as(op.id()).isTrue();
              }));
    }
    assertThat(tests).isNotEmpty();
    return tests.stream();
  }
}
