package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.Cookie;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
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
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

@SpringBootTest(
    properties = {
      "dms.finance.import-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceImportCreateHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/meter-imports";
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired TransactionTemplate tx;
  @Autowired EvidenceWriteRepository evidence;
  @Autowired MeterWriteRepository meters;
  @Autowired MeterAssignmentWriteRepository assignments;
  private TestSessions sessions;
  private TestSessions.Session finance;
  private UUID meter;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-import-create", RoleCode.FINANCE_STAFF);
    meter = UUID.randomUUID();
    var h = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = h.building(1);
    var type = h.roomType("Synthetic-" + meter, 1, 100, "ACTIVE", date);
    var room = h.room(building, "101", type, date);
    var proof = UUID.randomUUID();
    tx.executeWithoutResult(s -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.REPLACEMENT,
              "text/plain",
              "Synthetic installation".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              AT));
      meters.insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      assignments.insert(
          UUID.randomUUID(),
          new MeterAssignmentPolicy.Assignment(
              meter, room, Meter.Utility.WATER, AT.minusSeconds(1), null),
          proof,
          finance.accountId(),
          AT);
    });
  }

  private UUID csv(String... values) {
    var id = UUID.randomUUID();
    var b = new StringBuilder("meterId,observedAt,registerValue,unit,evidenceReference\n");
    for (var v : values)
      b.append(meter)
          .append(',')
          .append(AT)
          .append(',')
          .append(v)
          .append(",m3,")
          .append(id)
          .append('\n');
    store(id, "text/csv", b.toString());
    return id;
  }

  private void store(UUID id, String media, String content) {
    tx.executeWithoutResult(s ->
        evidence.store(
            FinanceEvidence.create(
                id,
                FinanceEvidence.Kind.READING_SOURCE,
                media,
                content.getBytes(StandardCharsets.UTF_8),
                finance.accountId(),
                AT)));
  }

  private String body(UUID request, UUID source) throws Exception {
    return json.writeValueAsString(Map.of("requestId", request, "sourceReference", source));
  }

  private MockHttpServletResponse postTo(
      String path, String body, TestSessions.Session actor, boolean csrf) throws Exception {
    var r = post(path).contentType("application/json").content(body);
    if (actor != null) r.cookie(actor.cookie());
    if (csrf)
      r.cookie(new Cookie("XSRF-TOKEN", "import-stage")).header("X-XSRF-TOKEN", "import-stage");
    return mvc.perform(r).andReturn().getResponse();
  }

  private JsonNode created(MockHttpServletResponse r) throws Exception {
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(201);
    return json.readTree(r.getContentAsString()).get("data");
  }

  private long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void wholeFileValidationAndOriginalReplayNeverAcceptReadings() throws Exception {
    var source = csv("10", "10");
    var payload = body(UUID.randomUUID(), source);
    var first = created(postTo(PATH, payload, finance, true));
    assertThat(first.get("accepted").asBoolean()).isFalse();
    assertThat(first.get("validRows").asInt()).isEqualTo(1);
    assertThat(first.get("duplicateRows").asInt()).isEqualTo(1);
    assertThat(created(postTo(PATH, payload, finance, true))).isEqualTo(first);
    assertThat(count("finance_reading")).isZero();
    var changed =
        postTo(PATH, payload.replace(source.toString(), csv("11").toString()), finance, true);
    assertThat(changed.getStatus()).isEqualTo(409);
    var invalid =
        created(postTo(PATH, body(UUID.randomUUID(), csv("10", "invalid")), finance, true));
    assertThat(invalid.get("exceptionRows").asInt()).isPositive();
    assertThat(invalid.get("accepted").asBoolean()).isFalse();
    assertThat(count("finance_reading")).isZero();
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void cookieCsrfAndFreshOperationPrecedeTransportParsing() throws Exception {
    assertThat(postTo(PATH, "{}", null, true).getStatus()).isEqualTo(401);
    assertThat(postTo(PATH, "{}", finance, false).getStatus()).isEqualTo(403);
    var denied = sessions.staff("f15-import-denied", RoleCode.ACCOMMODATION_STAFF);
    assertThat(postTo(PATH, "bad", denied, true).getStatus()).isEqualTo(403);
    assertThat(postTo(PATH, "", denied, true).getStatus()).isEqualTo(403);
    long before = count("finance_request");
    for (var b :
        List.of("bad", "{}", "{\"requestId\":1}", "{\"requestId\":\"bad\",\"requestId\":\"bad\"}"))
      assertThat(postTo(PATH, b, finance, true).getStatus()).isEqualTo(400);
    assertThat(count("finance_request")).isEqualTo(before);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(postTo(PATH, "bad", finance, true).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void resubmissionRetainsTheImmutableParentAndRejectsPathMismatch() throws Exception {
    var parent =
        created(postTo(PATH, body(UUID.randomUUID(), csv("invalid")), finance, true))
            .get("id")
            .asText();
    var originalSource =
        jdbc.queryForObject(
            "SELECT source_reference FROM finance_import WHERE id=?",
            UUID.class,
            UUID.fromString(parent));
    assertThat(
            postTo(
                    PATH + "/" + parent + "/resubmissions",
                    body(UUID.randomUUID(), originalSource),
                    finance,
                    true)
                .getStatus())
        .isEqualTo(400);
    var payload = body(UUID.randomUUID(), csv("12"));
    var child = created(postTo(PATH + "/" + parent + "/resubmissions", payload, finance, true));
    assertThat(
            jdbc.queryForObject(
                "SELECT parent_import_id FROM finance_import WHERE id=?",
                UUID.class,
                UUID.fromString(child.get("id").asText())))
        .isEqualTo(UUID.fromString(parent));
    assertThat(
            jdbc.queryForObject(
                "SELECT outcome FROM finance_import WHERE id=?",
                String.class,
                UUID.fromString(parent)))
        .isEqualTo("EXCEPTION");
    var b = json.readTree(payload).deepCopy();
    ((tools.jackson.databind.node.ObjectNode) b)
        .put("parentImportId", UUID.randomUUID().toString());
    assertThat(
            postTo(
                    PATH + "/" + parent + "/resubmissions",
                    json.writeValueAsString(b),
                    finance,
                    true)
                .getStatus())
        .isEqualTo(400);
    assertThat(
            postTo(PATH + "/" + UUID.randomUUID() + "/resubmissions", payload, finance, true)
                .getStatus())
        .isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void concurrentSameRequestCreatesOneStoredImport() throws Exception {
    var payload = body(UUID.randomUUID(), csv("20"));
    long imports = count("finance_import"), requests = count("finance_request");
    var pool = Executors.newFixedThreadPool(2);
    var gate = new CountDownLatch(1);
    try {
      Callable<MockHttpServletResponse> c =
          () -> {
            gate.await();
            return postTo(PATH, payload, finance, true);
          };
      var a = pool.submit(c);
      var b = pool.submit(c);
      gate.countDown();
      assertThat(created(a.get(30, TimeUnit.SECONDS)))
          .isEqualTo(created(b.get(30, TimeUnit.SECONDS)));
    } finally {
      pool.shutdownNow();
    }
    assertThat(count("finance_import")).isEqualTo(imports + 1);
    assertThat(count("finance_request")).isEqualTo(requests + 1);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void realDatabaseFailureRollsBackImportAndRequestThenAllowsTheSameRequest() throws Exception {
    var payload = body(UUID.randomUUID(), csv("30"));
    long imports = count("finance_import"), requests = count("finance_request");
    jdbc.execute(
        "CREATE FUNCTION f15_fail_import_stage() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''synthetic stage failure''; END'");
    jdbc.execute(
        "CREATE TRIGGER f15_fail_import_stage BEFORE INSERT ON finance_import FOR EACH ROW EXECUTE FUNCTION f15_fail_import_stage()");
    try {
      var r = postTo(PATH, payload, finance, true);
      assertThat(r.getStatus()).isEqualTo(500);
      assertThat(r.getContentAsString()).doesNotContain("synthetic stage failure", "INSERT INTO");
      assertThat(count("finance_import")).isEqualTo(imports);
      assertThat(count("finance_request")).isEqualTo(requests);
    } finally {
      jdbc.execute("DROP TRIGGER f15_fail_import_stage ON finance_import");
      jdbc.execute("DROP FUNCTION f15_fail_import_stage()");
    }
    created(postTo(PATH, payload, finance, true));
    assertThat(count("finance_import")).isEqualTo(imports + 1);
    assertThat(count("finance_request")).isEqualTo(requests + 1);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void manualRowsMustMatchTheCompleteRetainedJsonWithExactStringMoney() throws Exception {
    var source = UUID.randomUUID();
    var row =
        Map.of(
            "meterId",
            meter.toString(),
            "observedAt",
            AT.toString(),
            "registerValue",
            "40.000001",
            "unit",
            "m3",
            "evidenceReference",
            source.toString());
    var rows = List.of(row);
    store(source, "application/json", json.writeValueAsString(rows));
    var payload =
        json.writeValueAsString(
            Map.of("requestId", UUID.randomUUID(), "sourceReference", source, "rows", rows));
    var result = created(postTo(PATH, payload, finance, true));
    assertThat(result.get("validRows").asInt()).isEqualTo(1);
    assertThat(result.get("exceptionRows").asInt()).isZero();
    assertThat(result.get("accepted").asBoolean()).isFalse();
    long before = count("finance_import");
    assertThat(
            postTo(
                    PATH,
                    payload
                        .replace("40.000001", "40.000002")
                        .replace(result.get("id").asText(), UUID.randomUUID().toString()),
                    finance,
                    true)
                .getStatus())
        .isEqualTo(409);
    var fresh = json.readTree(payload);
    ((tools.jackson.databind.node.ObjectNode) fresh).put("requestId", UUID.randomUUID().toString());
    var changed = json.writeValueAsString(fresh).replace("40.000001", "40.000002");
    assertThat(postTo(PATH, changed, finance, true).getStatus()).isEqualTo(400);
    assertThat(
            postTo(PATH, changed.replace("\"40.000002\"", "40.000002"), finance, true).getStatus())
        .isEqualTo(400);
    assertThat(count("finance_import")).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void runtimeOpenApiDescribesTheExactOfferedStagingRequestsAndOutcomes() throws Exception {
    var r = mvc.perform(get("/v3/api-docs").cookie(finance.cookie())).andReturn().getResponse();
    assertThat(r.getStatus()).isEqualTo(200);
    var d = json.readTree(r.getContentAsString());
    assertThat(d.get("paths").get(PATH).get("post").get("responses").has("201")).isTrue();
    assertThat(
            d.get("paths")
                .get(PATH + "/{importId}/resubmissions")
                .get("post")
                .get("responses")
                .has("409"))
        .isTrue();
    var schema = d.get("components").get("schemas").get("FinanceImportCreateInput");
    assertThat(schema.get("required").toString()).contains("requestId", "sourceReference");
    assertThat(schema.get("properties").get("rows").get("maxItems").asInt()).isEqualTo(500);
    var rows =
        List.of(
            Map.of(
                "meterId",
                meter.toString(),
                "observedAt",
                "bad",
                "registerValue",
                "0",
                "unit",
                "m3",
                "evidenceReference",
                UUID.randomUUID().toString()));
    var invalid =
        json.writeValueAsString(
            Map.of(
                "requestId",
                UUID.randomUUID(),
                "sourceReference",
                UUID.randomUUID(),
                "rows",
                rows));
    assertThat(postTo(PATH, invalid, finance, true).getStatus()).isEqualTo(400);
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
  @Tag("AC-S2-F15-002-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void chunkedBodiesAreNotReadForDeniedCallersAndStopAtTheByteLimitForFinance() throws Exception {
    int limit = 5242880;
    var denied = sessions.staff("f15-stage-stream-denied", RoleCode.ACCOMMODATION_STAFF);
    for (var path :
        List.of(
            PATH,
            PATH + "/" + UUID.randomUUID() + "/resubmissions",
            PATH + "/" + UUID.randomUUID() + "/accept")) {
      var bytes = new AtomicInteger();
      assertThat(streamingPost(path, denied, bytes, limit + 64).getStatus()).isEqualTo(403);
      assertThat(bytes.get()).as("Denied caller body must remain unread").isZero();
      long requests = count("finance_request"), imports = count("finance_import");
      bytes.set(0);
      assertThat(streamingPost(path, finance, bytes, limit + 64).getStatus()).isEqualTo(400);
      assertThat(bytes.get())
          .as("Read at most one overflow byte, independent of Content-Length")
          .isEqualTo(limit + 1);
      assertThat(count("finance_request")).isEqualTo(requests);
      assertThat(count("finance_import")).isEqualTo(imports);
    }
  }
}
