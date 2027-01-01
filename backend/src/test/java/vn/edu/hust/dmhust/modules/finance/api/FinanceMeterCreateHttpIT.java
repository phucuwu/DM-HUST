package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.Cookie;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/** Real HTTP creation and PostgreSQL transaction/uniqueness; no success adapters. */
@SpringBootTest(
    properties = {
      "dms.finance.meter-read-api.enabled=true",
      "dms.docs.public=true",
      "DMS_CORS_ALLOWED_ORIGINS=https://trusted.example.test",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceMeterCreateHttpIT {
  @Test
  @Tag("AC-S2-F15-002-01")
  void zeroConfiguredLimitsFailWithoutAnEffectAndTheSameRequestCanRetryWithARealLimit()
      throws Exception {
    var request = UUID.randomUUID();
    var original = body(request, "E-zero");
    for (var zero : List.of("0", "0.0", "0.000000")) {
      var invalid = create(finance, original.replace("999999999999.999999", zero), true);
      assertThat(invalid.getStatus()).as(invalid.getContentAsString()).isEqualTo(400);
      assertThat(json.readTree(invalid.getContentAsString()).get("error").get("code").asText())
          .isEqualTo("VALIDATION_FAILED");
      assertThat(count("finance_request")).isZero();
      assertThat(count("finance_meter")).isZero();
    }
    var positive = data(create(finance, original.replace("999999999999.999999", "0.000001"), true));
    assertThat(positive.get("registerLimit").asText()).isEqualTo("0.000001");
    assertThat(data(create(finance, original.replace("999999999999.999999", "0.000001"), true)))
        .isEqualTo(positive);
    assertThat(count("finance_request")).isEqualTo(1);
    assertThat(count("finance_meter")).isEqualTo(1);
  }

  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String PATH = "/api/finance/meters";

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired ObjectMapper json;
  private TestSessions sessions;
  private TestSessions.Session finance;

  @BeforeEach
  void setup() {
    // The master keeps Finance requests (finance/013) against row deletes, so each test
    // empties this class's own database with TRUNCATE, which those row triggers do not cover.
    jdbc.execute("TRUNCATE finance_request, finance_meter CASCADE");
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-create", RoleCode.FINANCE_STAFF);
  }

  private String body(UUID request, String label) {
    return "{\"requestId\":\""
        + request
        + "\",\"utility\":\"ELECTRICITY\",\"unit\":\"kWh\",\"identifier\":\""
        + label
        + "\",\"registerLimit\":\"999999999999.999999\"}";
  }

  private MockHttpServletResponse create(TestSessions.Session session, String body, boolean csrf)
      throws Exception {
    var request = post(PATH).contentType("application/json").content(body);
    if (session != null) request.cookie(session.cookie());
    if (csrf)
      request
          .cookie(new Cookie("XSRF-TOKEN", "f15-create-csrf"))
          .header("X-XSRF-TOKEN", "f15-create-csrf");
    return mvc.perform(request).andReturn().getResponse();
  }

  private JsonNode data(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    return json.readTree(response.getContentAsString()).get("data");
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void unicodeCodePointBoundaryAndExpandedCanonicalIdentityUseTheActualSchema() throws Exception {
    var label = "\u0130".repeat(128);
    var payload =
        json.writeValueAsString(
            Map.of(
                "requestId",
                UUID.randomUUID(),
                "utility",
                "WATER",
                "unit",
                "m3",
                "identifier",
                label));
    var saved = data(create(finance, payload, true));
    assertThat(saved.get("identifier").asText()).isEqualTo(label);
    assertThat(saved.get("registerLimit").isNull()).isTrue();
    assertThat(
            jdbc.queryForObject(
                "SELECT length(normalized_identity) FROM finance_meter WHERE id=?",
                Integer.class,
                UUID.fromString(saved.get("id").asText())))
        .isEqualTo(256);
    var invalid =
        json.writeValueAsString(
            Map.of(
                "requestId",
                UUID.randomUUID(),
                "utility",
                "WATER",
                "unit",
                "m3",
                "identifier",
                label + "\u0130"));
    assertThat(create(finance, invalid, true).getStatus()).isEqualTo(400);
    assertThat(count("finance_meter")).isEqualTo(1);
    assertThat(count("finance_request")).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void createReplaysOriginalExactDataAndConflictsWithoutAnotherMeter() throws Exception {
    var request = UUID.randomUUID();
    var payload = body(request, "E-HTTP");
    var first = data(create(finance, payload, true));
    var replay = data(create(finance, payload, true));
    assertThat(replay).isEqualTo(first);
    assertThat(first.get("registerLimit").asText()).isEqualTo("999999999999.999999");
    assertThat(first.get("revision").asText()).isEqualTo("0");
    assertThat(first.has("normalizedIdentity")).isFalse();
    var conflict = create(finance, body(request, "Other"), true);
    assertThat(conflict.getStatus()).isEqualTo(409);
    assertThat(json.readTree(conflict.getContentAsString()).get("error").get("code").asText())
        .isEqualTo("IDEMPOTENCY_CONFLICT");
    var duplicate =
        create(
            sessions.staff("f15-second", RoleCode.FINANCE_STAFF),
            body(UUID.randomUUID(), " e-http "),
            true);
    assertThat(duplicate.getStatus()).isEqualTo(409);
    assertThat(json.readTree(duplicate.getContentAsString()).get("error").get("code").asText())
        .isEqualTo("METER_IDENTITY_CONFLICT");
    assertThat(count("finance_meter")).isEqualTo(1);
    assertThat(count("finance_request")).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-001-05")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void authenticationLiveRoleAndRealCsrfRejectBeforePayloadAndWrites() throws Exception {
    var payload = body(UUID.randomUUID(), "E-auth");
    assertThat(create(finance, payload, false).getStatus()).isEqualTo(403);
    assertThat(create(null, payload, true).getStatus()).isEqualTo(401);
    var admin = sessions.staff("f15-create-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(create(admin, "{broken-json", true).getStatus()).isEqualTo(403);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(create(finance, payload, true).getStatus()).isEqualTo(403);
    assertThat(count("finance_meter")).isZero();
    assertThat(count("finance_request")).isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void malformedExactQuantitiesUnknownAndDuplicateFieldsNeverReserveARequest() throws Exception {
    var valid = body(UUID.randomUUID(), "E-invalid");
    for (String payload :
        List.of(
            valid.replace("\"999999999999.999999\"", "1.5"),
            valid.replace("999999999999.999999", "1e3"),
            valid.replace("999999999999.999999", "1000000000000"),
            valid.replace("999999999999.999999", "0.0000001"),
            valid.replace("kWh", "m3"),
            valid.replace("ELECTRICITY", "GAS"),
            valid.replace("E-invalid", ""),
            valid.replace("E-invalid", "A".repeat(129)),
            valid.substring(0, valid.length() - 1) + ",\"extra\":true}",
            valid.substring(0, valid.length() - 1) + ",\"identifier\":\"Other\"}",
            "null",
            "{}")) {
      var response = create(finance, payload, true);
      assertThat(response.getStatus())
          .as(payload + ":" + response.getContentAsString())
          .isEqualTo(400);
      assertThat(json.readTree(response.getContentAsString()).get("error").get("code").asText())
          .isEqualTo("VALIDATION_FAILED");
    }
    assertThat(count("finance_meter")).isZero();
    assertThat(count("finance_request")).isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void concurrentRequestReplaysAndIdentityRacesLeaveOneEffect() throws Exception {
    var request = UUID.randomUUID();
    var payload = body(request, "E-race");
    var start = new CountDownLatch(1);
    try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
      var a =
          workers.submit(() -> {
            start.await();
            return create(finance, payload, true);
          });
      var b =
          workers.submit(() -> {
            start.await();
            return create(finance, payload, true);
          });
      start.countDown();
      assertThat(data(a.get(15, TimeUnit.SECONDS))).isEqualTo(data(b.get(15, TimeUnit.SECONDS)));
      assertThat(count("finance_meter")).isEqualTo(1);
      assertThat(count("finance_request")).isEqualTo(1);
      var gate = new CountDownLatch(1);
      var x =
          workers.submit(() -> {
            gate.await();
            return create(finance, body(UUID.randomUUID(), "E-natural"), true).getStatus();
          });
      var y =
          workers.submit(() -> {
            gate.await();
            return create(finance, body(UUID.randomUUID(), "e-natural"), true).getStatus();
          });
      gate.countDown();
      assertThat(List.of(x.get(15, TimeUnit.SECONDS), y.get(15, TimeUnit.SECONDS)))
          .containsExactlyInAnyOrder(201, 409);
      assertThat(count("finance_meter")).isEqualTo(2);
      assertThat(count("finance_request")).isEqualTo(2);
    }
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void actualDatabaseFailureRollsBackTheRequestAndSuccessfulRetryKeepsItsIdentity()
      throws Exception {
    jdbc.execute(
        "CREATE FUNCTION f15_http_fail_meter() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''fixture failure''; END'");
    jdbc.execute(
        "CREATE TRIGGER f15_http_fail_meter BEFORE INSERT ON finance_meter FOR EACH ROW EXECUTE FUNCTION f15_http_fail_meter()");
    var payload = body(UUID.randomUUID(), "E-rollback");
    try {
      var failure = create(finance, payload, true);
      assertThat(failure.getStatus()).isEqualTo(500);
      assertThat(failure.getContentAsString())
          .doesNotContain("fixture failure", "finance_meter", "INSERT INTO");
      assertThat(count("finance_request")).isZero();
      assertThat(count("finance_meter")).isZero();
    } finally {
      jdbc.execute("DROP TRIGGER f15_http_fail_meter ON finance_meter");
      jdbc.execute("DROP FUNCTION f15_http_fail_meter()");
    }
    var saved = data(create(finance, payload, true));
    assertThat(data(create(finance, payload, true))).isEqualTo(saved);
  }

  private MockHttpServletResponse streamingPost(
      String path, TestSessions.Session actor, AtomicInteger read, int length) throws Exception {
    return mvc.perform(
            post(path)
                .contentType("application/json")
                .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", "stream-stage"))
                .header("X-XSRF-TOKEN", "stream-stage")
                .with(original -> {
                  var streamed =
                      new MockHttpServletRequest(original.getServletContext(), "POST", path) {
                        private final ServletInputStream stream =
                            new ServletInputStream() {
                              public int read() {
                                if (read.get() >= length) return -1;
                                read.incrementAndGet();
                                return ' ';
                              }

                              public boolean isFinished() {
                                return read.get() >= length;
                              }

                              public boolean isReady() {
                                return true;
                              }

                              public void setReadListener(ReadListener listener) {
                                throw new UnsupportedOperationException("Synchronous test source");
                              }
                            };

                        @Override
                        public ServletInputStream getInputStream() {
                          return stream;
                        }

                        @Override
                        public int getContentLength() {
                          return -1;
                        }

                        @Override
                        public long getContentLengthLong() {
                          return -1;
                        }
                      };
                  streamed.setCookies(original.getCookies());
                  streamed.setCharacterEncoding("UTF-8");
                  streamed.setContentType("application/json");
                  streamed.setServletPath(original.getServletPath());
                  for (var name : Collections.list(original.getHeaderNames()))
                    for (var value : Collections.list(original.getHeaders(name)))
                      streamed.addHeader(name, value);
                  streamed.addHeader("Transfer-Encoding", "chunked");
                  return streamed;
                }))
        .andReturn()
        .getResponse();
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void chunkedBodiesAreNotReadForDeniedCallersAndStopAtTheByteLimitForFinance() throws Exception {
    int limit = 5242880;
    var denied = sessions.staff("f15-stage-stream-denied", RoleCode.ACCOMMODATION_STAFF);
    for (var path : List.of(PATH)) {
      var bytes = new AtomicInteger();
      assertThat(streamingPost(path, denied, bytes, limit + 64).getStatus()).isEqualTo(403);
      assertThat(bytes.get()).as("Denied caller body must remain unread").isZero();
      int requests = count("finance_request"), imports = count("finance_meter");
      bytes.set(0);
      assertThat(streamingPost(path, finance, bytes, limit + 64).getStatus()).isEqualTo(400);
      assertThat(bytes.get())
          .as("Read at most one overflow byte, independent of Content-Length")
          .isEqualTo(limit + 1);
      assertThat(count("finance_request")).isEqualTo(requests);
      assertThat(count("finance_meter")).isEqualTo(imports);
    }
  }
}
