package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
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
class FinanceImportAcceptHttpIT {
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
  private final Map<String, Long> baseline = new HashMap<>();

  @BeforeEach
  void setup() {
    for (var table : List.of("finance_reading", "finance_import_accepted_row", "finance_request"))
      baseline.put(table, jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class));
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
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class)
        - baseline.getOrDefault(table, 0L);
  }

  private String acceptBody(UUID request, String revision) throws Exception {
    return json.writeValueAsString(Map.of("requestId", request, "expectedRevision", revision));
  }

  private JsonNode accepted(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    var data = json.readTree(response.getContentAsString()).get("data");
    assertThat(data.get("accepted").asBoolean()).isTrue();
    return data;
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-07")
  void wholeSourceAcceptanceReplaysAndMapsIdenticalRowsToOneReading() throws Exception {
    var staged = created(postTo(PATH, body(UUID.randomUUID(), csv("70", "70")), finance, true));
    var path = PATH + "/" + staged.get("id").asText() + "/accept";
    var payload = acceptBody(UUID.randomUUID(), staged.get("revision").asText());
    var first = accepted(postTo(path, payload, finance, true));
    assertThat(first.get("revision").asText()).isEqualTo("1");
    assertThat(accepted(postTo(path, payload, finance, true))).isEqualTo(first);
    assertThat(count("finance_reading")).isEqualTo(1);
    assertThat(count("finance_import_accepted_row")).isEqualTo(2);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT reading_id) FROM finance_import_accepted_row WHERE import_id=?",
                Long.class,
                UUID.fromString(staged.get("id").asText())))
        .isEqualTo(1);
    var another = sessions.staff("f15-accept-second", RoleCode.FINANCE_STAFF);
    assertThat(postTo(path, acceptBody(UUID.randomUUID(), "0"), another, true).getStatus())
        .isEqualTo(409);
    assertThat(postTo(path, payload.replace("\"0\"", "\"1\""), finance, true).getStatus())
        .isEqualTo(409);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-04")
  @Tag("AC-S2-F15-002-07")
  void unresolvedAndStaleImportsHaveNoPartialAcceptedEffect() throws Exception {
    for (var source : List.of(csv("80", "bad"), csv("80", "81"))) {
      var staged = created(postTo(PATH, body(UUID.randomUUID(), source), finance, true));
      var path = PATH + "/" + staged.get("id").asText() + "/accept";
      long requests = count("finance_request");
      assertThat(postTo(path, acceptBody(UUID.randomUUID(), "0"), finance, true).getStatus())
          .isEqualTo(409);
      assertThat(count("finance_request")).isEqualTo(requests);
      assertThat(count("finance_reading")).isZero();
      assertThat(count("finance_import_accepted_row")).isZero();
    }
    var clean = created(postTo(PATH, body(UUID.randomUUID(), csv("80")), finance, true));
    assertThat(
            postTo(
                    PATH + "/" + clean.get("id").asText() + "/accept",
                    acceptBody(UUID.randomUUID(), "1"),
                    finance,
                    true)
                .getStatus())
        .isEqualTo(409);
    accepted(
        postTo(
            PATH + "/" + clean.get("id").asText() + "/accept",
            acceptBody(UUID.randomUUID(), "0"),
            finance,
            true));
    var conflict = created(postTo(PATH, body(UUID.randomUUID(), csv("81")), finance, true));
    assertThat(
            postTo(
                    PATH + "/" + conflict.get("id").asText() + "/accept",
                    acceptBody(UUID.randomUUID(), "0"),
                    finance,
                    true)
                .getStatus())
        .isEqualTo(409);
    assertThat(count("finance_reading")).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void acceptanceCookieCsrfScopeAndStrictInputPrecedeLookup() throws Exception {
    var path = PATH + "/bad-id/accept";
    assertThat(postTo(path, "bad", null, true).getStatus()).isEqualTo(401);
    assertThat(postTo(path, "bad", finance, false).getStatus()).isEqualTo(403);
    var admin = sessions.staff("f15-accept-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(postTo(path, "bad", admin, true).getStatus()).isEqualTo(403);
    path = PATH + "/" + UUID.randomUUID() + "/accept";
    for (var revision :
        List.of("-1", "01", "+1", "9223372036854775807", "9223372036854775808", "1.0", ""))
      assertThat(postTo(path, acceptBody(UUID.randomUUID(), revision), finance, true).getStatus())
          .isEqualTo(400);
    for (var value :
        List.of(
            "{}",
            "bad",
            "{\"requestId\":null,\"expectedRevision\":0}",
            "{\"requestId\":\"bad\",\"requestId\":\"bad\"}"))
      assertThat(postTo(path, value, finance, true).getStatus()).isEqualTo(400);
    assertThat(postTo(path, acceptBody(UUID.randomUUID(), "0"), finance, true).getStatus())
        .isEqualTo(404);
    assertThat(count("finance_request")).isZero();
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(postTo(path, "bad", finance, true).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-07")
  void concurrentAcceptanceArbitratesTheSameRequestAndCompetingFinanceActors() throws Exception {
    var staged = created(postTo(PATH, body(UUID.randomUUID(), csv("90")), finance, true));
    var path = PATH + "/" + staged.get("id").asText() + "/accept";
    var payload = acceptBody(UUID.randomUUID(), "0");
    var gate = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<MockHttpServletResponse> call =
          () -> {
            gate.await();
            return postTo(path, payload, finance, true);
          };
      var a = pool.submit(call);
      var b = pool.submit(call);
      gate.countDown();
      assertThat(accepted(a.get(30, TimeUnit.SECONDS)))
          .isEqualTo(accepted(b.get(30, TimeUnit.SECONDS)));
    }
    assertThat(count("finance_reading")).isEqualTo(1);
    var other = sessions.staff("f15-accept-race", RoleCode.FINANCE_STAFF);
    var duplicate = created(postTo(PATH, body(UUID.randomUUID(), csv("90")), finance, true));
    var racePath = PATH + "/" + duplicate.get("id").asText() + "/accept";
    var start = new CountDownLatch(1);
    var left = acceptBody(UUID.randomUUID(), "0");
    var right = acceptBody(UUID.randomUUID(), "0");
    try (var pool = Executors.newFixedThreadPool(2)) {
      var a =
          pool.submit(() -> {
            start.await();
            return postTo(racePath, left, finance, true);
          });
      var b =
          pool.submit(() -> {
            start.await();
            return postTo(racePath, right, other, true);
          });
      start.countDown();
      assertThat(
              List.of(
                  a.get(30, TimeUnit.SECONDS).getStatus(), b.get(30, TimeUnit.SECONDS).getStatus()))
          .containsExactlyInAnyOrder(200, 409);
    }
    assertThat(count("finance_reading")).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void acceptanceStorageFailureRollsBackReadingsRequestAndOutcomeThenRetries() throws Exception {
    var staged = created(postTo(PATH, body(UUID.randomUUID(), csv("100")), finance, true));
    var path = PATH + "/" + staged.get("id").asText() + "/accept";
    var payload = acceptBody(UUID.randomUUID(), "0");
    long before = count("finance_request");
    jdbc.execute(
        "CREATE FUNCTION f15_fail_accept() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''synthetic acceptance failure''; END'");
    jdbc.execute(
        "CREATE TRIGGER f15_fail_accept BEFORE INSERT ON finance_import_accepted_row FOR EACH ROW EXECUTE FUNCTION f15_fail_accept()");
    try {
      var response = postTo(path, payload, finance, true);
      assertThat(response.getStatus()).isEqualTo(500);
      assertThat(response.getContentAsString())
          .doesNotContain("synthetic acceptance failure", "INSERT INTO");
      assertThat(count("finance_reading")).isZero();
      assertThat(count("finance_import_accepted_row")).isZero();
      assertThat(count("finance_request")).isEqualTo(before);
      assertThat(
              jdbc.queryForObject(
                  "SELECT outcome FROM finance_import WHERE id=?",
                  String.class,
                  UUID.fromString(staged.get("id").asText())))
          .isEqualTo("VALIDATED");
    } finally {
      jdbc.execute("DROP TRIGGER f15_fail_accept ON finance_import_accepted_row");
      jdbc.execute("DROP FUNCTION f15_fail_accept()");
    }
    accepted(postTo(path, payload, finance, true));
    assertThat(count("finance_reading")).isEqualTo(1);
    assertThat(count("finance_request")).isEqualTo(before + 1);
    var docResponse = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(docResponse.getStatus()).isEqualTo(200);
    var doc = json.readTree(docResponse.getContentAsString());
    assertThat(
            doc.get("paths")
                .get(PATH + "/{importId}/accept")
                .get("post")
                .get("responses")
                .has("200"))
        .isTrue();
    var input = doc.get("components").get("schemas").get("FinanceImportAcceptInput");
    assertThat(input.get("required").size()).isEqualTo(2);
    assertThat(input.get("additionalProperties").asBoolean()).isFalse();
  }
}
