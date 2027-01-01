package vn.edu.hust.dmhust.modules.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.dmhust.support.TestSessions;

@SpringBootTest(
    properties = {
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml",
      "dms.docs.public=true"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class ReceivingInstructionsIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String PATH = "/api/finance/receiving-instructions";
  private static final String CSRF = "f16-rotation-csrf";
  private static final Instant START = Instant.parse("2026-12-30T08:00:00Z");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry properties) {
    properties.add("DB_URL", () -> URL);
    properties.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    properties.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired MutableClock clock;

  @Test
  @Tag("AC-S2-F16-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void serializesDestinationRotation() throws Exception {
    clock.set(START);
    var sessions = new TestSessions(jdbc, signIn, codec);
    var firstActor = sessions.staff("f16-bank-primary", RoleCode.FINANCE_STAFF);
    var secondActor = sessions.staff("f16-bank-secondary", RoleCode.FINANCE_STAFF);

    assertThat(data(history(firstActor, ""), 200).path("totalElements").asLong()).isZero();
    var initial = rotation("0001200", START, null, "Initial test instructions");
    var before = data(change(firstActor, initial, true), 200);
    assertThat(before.path("accountNumber").asText()).isEqualTo("0001200");
    assertThat(before.path("effectiveFrom").asText()).isEqualTo(START.toString());
    assertThat(before.path("effectiveUntil").isNull()).isTrue();
    String beforeId = before.path("id").asText();

    var first = rotation("0003400", START.plusSeconds(3600), beforeId, "First replacement");
    var second = rotation("0005600", START.plusSeconds(7200), beforeId, "Second replacement");
    var start = new CountDownLatch(1);
    List<MockHttpServletResponse> responses;
    try (var pool = Executors.newFixedThreadPool(2)) {
      var ready = new CountDownLatch(2);
      var a =
          pool.submit(() -> {
            ready.countDown();
            assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
            return change(firstActor, first, true);
          });
      var b =
          pool.submit(() -> {
            ready.countDown();
            assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
            return change(secondActor, second, true);
          });
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      start.countDown();
      responses = List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
    }
    assertThat(responses.stream().map(MockHttpServletResponse::getStatus))
        .containsExactlyInAnyOrder(200, 409);
    var winner =
        data(
            responses.stream()
                .filter(result -> result.getStatus() == 200)
                .findFirst()
                .orElseThrow(),
            200);
    assertThat(winner.path("accountId").asText()).isNotEqualTo(before.path("accountId").asText());
    assertThat(winner.path("effectiveUntil").isNull()).isTrue();

    var newest = data(history(firstActor, "?size=1"), 200);
    assertThat(newest.path("items").get(0)).isEqualTo(winner);
    assertThat(newest.path("totalElements").asLong()).isEqualTo(2);
    assertThat(newest.path("totalPages").asInt()).isEqualTo(2);
    var original =
        data(history(firstActor, "?size=1&sort=effectiveFrom,asc"), 200).path("items").get(0);
    assertThat(original.path("id").asText()).isEqualTo(beforeId);
    assertThat(original.path("effectiveUntil")).isEqualTo(winner.path("effectiveFrom"));
    assertThat(original.path("reason")).isEqualTo(before.path("reason"));
    var beyond = data(history(secondActor, "?page=25&size=1"), 200);
    assertThat(beyond.path("items").values()).isEmpty();
    assertThat(beyond.path("totalElements").asLong()).isEqualTo(2);

    assertThat(data(change(firstActor, initial, true), 200)).isEqualTo(before);
    var changedPayload = initial.deepCopy().put("reason", "Changed request ID payload");
    assertThat(change(firstActor, changedPayload, true).getStatus()).isEqualTo(409);
    assertThat(data(history(firstActor, ""), 200).path("totalElements").asLong()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F16-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void publishesAndScopesReceivingInstructionOperations() throws Exception {
    clock.set(START);
    var sessions = new TestSessions(jdbc, signIn, codec);
    var finance = sessions.staff("f16-bank-list", RoleCode.FINANCE_STAFF);
    var admin = sessions.staff("f16-bank-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    var student = sessions.student("f16-bank-student");
    var request = rotation("0001201", START, null, "Authorized staff only");

    assertThat(history(null, "").getStatus()).isEqualTo(401);
    assertThat(change(null, request, true).getStatus()).isEqualTo(401);
    for (var unauthorized : List.of(admin, student)) {
      assertThat(history(unauthorized, "").getStatus()).isEqualTo(403);
      assertThat(change(unauthorized, request, true).getStatus()).isEqualTo(403);
    }
    assertThat(change(finance, request, false).getStatus()).isEqualTo(403);
    var tooLong = rotation("1".repeat(256), START, null, "Longer than the contract allows");
    assertThat(change(finance, tooLong, true).getStatus()).isEqualTo(400);
    var longBank = rotation("0001201", START, null, "Longer than the contract allows");
    longBank.put("bank", "B".repeat(256));
    assertThat(change(finance, longBank, true).getStatus()).isEqualTo(400);
    assertThat(history(finance, "?page=-1").getStatus()).isEqualTo(400);
    assertThat(history(finance, "?size=101").getStatus()).isEqualTo(400);
    assertThat(history(finance, "?sort=bank").getStatus()).isEqualTo(400);

    var path =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    var expected =
        OpenApiContractSupport.retainPaths(json.readTree(Files.readString(path)), PATH::equals);
    var actual =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json), PATH::equals);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.parameters(actual))
        .isEqualTo(OpenApiContractSupport.parameters(expected));
    assertThat(OpenApiContractSupport.requestFields(actual))
        .isEqualTo(OpenApiContractSupport.requestFields(expected));
    assertThat(OpenApiContractSupport.requestRequiredFields(actual))
        .isEqualTo(OpenApiContractSupport.requestRequiredFields(expected));
    for (String method : List.of("GET", "POST")) {
      String operation = method + " " + PATH;
      var schema = OpenApiContractSupport.responseDataSchema(actual, operation, "200");
      var expectedSchema = OpenApiContractSupport.responseDataSchema(expected, operation, "200");
      assertThat(OpenApiContractSupport.schemaProperties(actual, schema))
          .isEqualTo(OpenApiContractSupport.schemaProperties(expected, expectedSchema));
      assertThat(OpenApiContractSupport.requiredProperties(actual, schema))
          .isEqualTo(OpenApiContractSupport.requiredProperties(expected, expectedSchema));
    }
  }

  private ObjectNode rotation(
      String accountNumber, Instant startsAt, String incumbent, String reason) {
    var body =
        json.createObjectNode()
            .put("requestId", UUID.randomUUID().toString())
            .put("bank", "Synthetic bank")
            .put("beneficiary", "Synthetic dormitory")
            .put("accountNumber", accountNumber)
            .put("effectiveFrom", startsAt.toString())
            .put("reason", reason);
    if (incumbent == null) {
      body.putNull("expectedCurrentVersionId");
    } else {
      body.put("expectedCurrentVersionId", incumbent);
    }
    return body;
  }

  private MockHttpServletResponse change(TestSessions.Session actor, ObjectNode body, boolean csrf)
      throws Exception {
    var request =
        post(PATH).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    if (actor != null) request.cookie(actor.cookie());
    if (csrf) request.cookie(new Cookie("XSRF-TOKEN", CSRF)).header("X-XSRF-TOKEN", CSRF);
    return mvc.perform(request).andReturn().getResponse();
  }

  private MockHttpServletResponse history(TestSessions.Session actor, String query)
      throws Exception {
    var request = get(PATH + query);
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private JsonNode data(MockHttpServletResponse response, int expectedStatus) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(expectedStatus);
    return json.readTree(response.getContentAsString()).path("data");
  }
}
