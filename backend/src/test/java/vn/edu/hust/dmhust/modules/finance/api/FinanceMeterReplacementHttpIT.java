package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

@SpringBootTest(
    properties = {
      "dms.finance.meter-replacement-api.enabled=true",
      "dms.finance.meter-read-api.enabled=true",
      "dms.finance.assignment-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceMeterReplacementHttpIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final Instant AT = Instant.parse("2027-01-15T00:00:00Z");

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
  @Autowired MutableClock clock;
  @Autowired MeterWriteRepository meters;
  @Autowired MeterAssignmentWriteRepository assignments;
  @Autowired MeterAssignmentReadRepository assignmentReads;
  @Autowired EvidenceWriteRepository evidence;

  private record Source(UUID assignmentId, UUID nextMeterId, UUID proof, String revision) {}

  private TestSessions.Session finance;
  private Source source;

  @BeforeEach
  void setup() {
    clock.set(AT);
    finance =
        new TestSessions(jdbc, signIn, codec)
            .staff("f15-replacement-http-" + UUID.randomUUID(), RoleCode.FINANCE_STAFF);
    var h = new HousingFixtures(jdbc);
    var start = LocalDate.of(2026, 1, 1);
    var room =
        h.room(
            h.building(1),
            "1",
            h.roomType("replacement-" + UUID.randomUUID(), 1, 100, "ACTIVE", start),
            start);
    UUID old = UUID.randomUUID(), next = UUID.randomUUID(), assignment = UUID.randomUUID();
    UUID proof = UUID.randomUUID();
    byte[] bytes =
        ("""
        {"version":"v1","oldMeterId":"%s","newMeterId":"%s","effectiveBoundary":"%s",
        "observations":[{"meterId":"%s","observedAt":"%s","registerValue":"20","unit":"m3"},
        {"meterId":"%s","observedAt":"%s","registerValue":"3","unit":"m3"}],"reason":"Replacement"}
        """)
            .formatted(old, next, AT, old, AT, next, AT)
            .getBytes(StandardCharsets.UTF_8);
    tx.executeWithoutResult(s -> {
      meters.insert(Meter.create(old, Meter.Utility.WATER, "m3", old.toString(), null));
      meters.insert(Meter.create(next, Meter.Utility.WATER, "m3", next.toString(), null));
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.REPLACEMENT,
              "application/json",
              bytes,
              finance.accountId(),
              AT));
      assignments.insert(
          assignment,
          new MeterAssignmentPolicy.Assignment(
              old, room, Meter.Utility.WATER, AT.minusSeconds(100), AT.plusSeconds(100)),
          proof,
          finance.accountId(),
          AT);
    });
    try {
      var response =
          mvc.perform(get("/api/finance/meters/" + old + "/assignments").cookie(finance.cookie()))
              .andReturn()
              .getResponse();
      assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
      var revision =
          json.readTree(response.getContentAsString())
              .get("data")
              .get("items")
              .get(0)
              .get("revision")
              .asText();
      assertThat(UUID.fromString(revision))
          .isEqualTo(assignmentReads.find(assignment).orElseThrow().revision().id());
      source = new Source(assignment, next, proof, revision);
    } catch (Exception failure) {
      throw new AssertionError("Cannot read the offered assignment revision", failure);
    }
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void missingAssignmentRoomReturnsNotFoundWithoutRequestOrAssignmentEffects() throws Exception {
    UUID request = UUID.randomUUID();
    var body = new LinkedHashMap<String, Object>();
    body.put("requestId", request);
    body.put("roomId", UUID.randomUUID());
    body.put("effectiveFrom", AT.plusSeconds(100).toString());
    body.put("effectiveTo", null);
    body.put("evidenceReference", source.proof());
    body.put("expectedRevision", "0");
    String path = "/api/finance/meters/" + source.nextMeterId() + "/assignments";
    var response =
        mvc.perform(
                post(path)
                    .cookie(finance.cookie())
                    .cookie(new Cookie("XSRF-TOKEN", "missing-room"))
                    .header("X-XSRF-TOKEN", "missing-room")
                    .contentType("application/json")
                    .content(json.writeValueAsString(body)))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(404);
    assertThat(response.getContentAsString())
        .contains("NOT_FOUND")
        .doesNotContain("fk_finance", "SQL");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE actor_id=? AND request_id=?",
                Long.class,
                finance.accountId(),
                request))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment WHERE meter_id=?",
                Long.class,
                source.nextMeterId()))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment_revision WHERE meter_id=?",
                Long.class,
                source.nextMeterId()))
        .isZero();
  }

  private String body(UUID requestId) {
    return json.writeValueAsString(
        Map.of(
            "requestId",
            requestId,
            "assignmentId",
            source.assignmentId(),
            "expectedRevision",
            source.revision(),
            "newMeterId",
            source.nextMeterId(),
            "boundary",
            AT.toString(),
            "evidenceReference",
            source.proof(),
            "reason",
            "Replacement"));
  }

  private org.springframework.mock.web.MockHttpServletResponse replace(String payload)
      throws Exception {
    return mvc.perform(
            post("/api/finance/meter-replacements")
                .cookie(finance.cookie())
                .cookie(new Cookie("XSRF-TOKEN", "replacement-csrf"))
                .header("X-XSRF-TOKEN", "replacement-csrf")
                .contentType("application/json")
                .content(payload))
        .andReturn()
        .getResponse();
  }

  @Autowired ReadingWriteRepository readingWrites;

  @Test
  @Tag("AC-S2-F15-002-06")
  void acceptedObservationAfterBoundaryRejectsWith409AndRollsBackTheClaim() throws Exception {
    var original = assignmentReads.find(source.assignmentId()).orElseThrow();
    var oldMeter = original.revision().assignment().meterId();
    tx.executeWithoutResult(s ->
        readingWrites.insertAll(
            List.of(
                new ReadingWriteRepository.AcceptedReading(
                    new MeterReadingPolicy.Reading(
                        oldMeter, AT.plusSeconds(1), new java.math.BigDecimal("21"), "m3"),
                    source.proof(),
                    finance.accountId(),
                    AT.plusSeconds(1)))));
    clock.set(AT.plusSeconds(2));
    long requests = jdbc.queryForObject("SELECT count(*) FROM finance_request", Long.class);
    long readings = jdbc.queryForObject("SELECT count(*) FROM finance_reading", Long.class);
    var response = replace(body(UUID.randomUUID()));
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(409);
    assertThat(json.readTree(response.getContentAsString()).toString())
        .contains("METER_SOURCE_CONFLICT");
    assertThat(assignmentReads.find(source.assignmentId()).orElseThrow()).isEqualTo(original);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_request", Long.class))
        .isEqualTo(requests);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_reading", Long.class))
        .isEqualTo(readings);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-006-05")
  void assignmentHistoryFailureRollsBackRequestAndParentThenIdenticalHttpRequestRetries()
      throws Exception {
    var current = assignmentReads.find(source.assignmentId()).orElseThrow().revision().assignment();
    var input = new LinkedHashMap<String, Object>();
    input.put("requestId", UUID.randomUUID());
    input.put("roomId", current.roomId());
    input.put("effectiveFrom", AT.plusSeconds(100).toString());
    input.put("effectiveTo", null);
    input.put("evidenceReference", source.proof());
    input.put("expectedRevision", "0");
    String payload = json.writeValueAsString(input);
    String path = "/api/finance/meters/" + source.nextMeterId() + "/assignments";
    long before = jdbc.queryForObject("SELECT count(*) FROM finance_request", Long.class);
    jdbc.execute(
        "CREATE FUNCTION f15_assignment_http_fail() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'synthetic assignment history failure'; END $$");
    jdbc.execute(
        "CREATE TRIGGER f15_assignment_http_fail BEFORE INSERT ON finance_meter_assignment_revision FOR EACH ROW EXECUTE FUNCTION f15_assignment_http_fail()");
    var request =
        post(path)
            .cookie(finance.cookie())
            .cookie(new Cookie("XSRF-TOKEN", "assignment-rollback"))
            .header("X-XSRF-TOKEN", "assignment-rollback")
            .contentType("application/json")
            .content(payload);
    try {
      var failed = mvc.perform(request).andReturn().getResponse();
      assertThat(failed.getStatus()).isEqualTo(500);
      assertThat(failed.getContentAsString())
          .doesNotContain("synthetic assignment history failure");
      assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_request", Long.class))
          .isEqualTo(before);
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_meter_assignment WHERE meter_id=?",
                  Integer.class,
                  source.nextMeterId()))
          .isZero();
    } finally {
      jdbc.execute("DROP TRIGGER f15_assignment_http_fail ON finance_meter_assignment_revision");
      jdbc.execute("DROP FUNCTION f15_assignment_http_fail()");
    }
    var retried = mvc.perform(request).andReturn().getResponse();
    assertThat(retried.getStatus()).as(retried.getContentAsString()).isEqualTo(200);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment WHERE meter_id=?",
                Integer.class,
                source.nextMeterId()))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-006-05")
  void concurrentAssignmentHttpRequestsWithSameIdentityCreateExactlyOneAssignment()
      throws Exception {
    var current = assignmentReads.find(source.assignmentId()).orElseThrow().revision().assignment();
    var input = new LinkedHashMap<String, Object>();
    input.put("requestId", UUID.randomUUID());
    input.put("roomId", current.roomId());
    input.put("effectiveFrom", AT.plusSeconds(100).toString());
    input.put("effectiveTo", null);
    input.put("evidenceReference", source.proof());
    input.put("expectedRevision", "0");
    String payload = json.writeValueAsString(input);
    String path = "/api/finance/meters/" + source.nextMeterId() + "/assignments";
    var start = new java.util.concurrent.CountDownLatch(1);
    var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
    try {
      java.util.concurrent.Callable<org.springframework.mock.web.MockHttpServletResponse> action =
          () -> {
            if (!start.await(10, java.util.concurrent.TimeUnit.SECONDS))
              throw new AssertionError("Start timeout");
            return mvc.perform(
                    post(path)
                        .cookie(finance.cookie())
                        .cookie(new Cookie("XSRF-TOKEN", "assignment-race"))
                        .header("X-XSRF-TOKEN", "assignment-race")
                        .contentType("application/json")
                        .content(payload))
                .andReturn()
                .getResponse();
          };
      var first = pool.submit(action);
      var second = pool.submit(action);
      start.countDown();
      var a = first.get(30, java.util.concurrent.TimeUnit.SECONDS);
      var b = second.get(30, java.util.concurrent.TimeUnit.SECONDS);
      assertThat(a.getStatus()).as(a.getContentAsString()).isEqualTo(200);
      assertThat(b.getStatus()).as(b.getContentAsString()).isEqualTo(200);
      assertThat(json.readTree(a.getContentAsString()).get("data"))
          .isEqualTo(json.readTree(b.getContentAsString()).get("data"));
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_meter_assignment WHERE meter_id=?",
                  Integer.class,
                  source.nextMeterId()))
          .isEqualTo(1);
    } finally {
      start.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  void assignmentHttpDerivesUtilityAndReplaysOriginalWithoutOverlappingEffects() throws Exception {
    var api = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(api.getStatus()).isEqualTo(200);
    var document = json.readTree(api.getContentAsString());
    var operation =
        document.get("paths").get("/api/finance/meters/{meterId}/assignments").get("post");
    assertThat(operation.get("responses").get("200")).isNotNull();
    assertThat(operation.get("responses").get("409")).isNotNull();
    var schema = document.get("components").get("schemas").get("FinanceAssignmentCreate");
    assertThat(schema.get("required").size()).isEqualTo(6);
    assertThat(schema.get("additionalProperties").asBoolean()).isFalse();
    var current = assignmentReads.find(source.assignmentId()).orElseThrow().revision().assignment();
    var body = new LinkedHashMap<String, Object>();
    body.put("requestId", UUID.randomUUID());
    body.put("roomId", current.roomId());
    body.put("effectiveFrom", AT.plusSeconds(100).toString());
    body.put("effectiveTo", null);
    body.put("evidenceReference", source.proof());
    body.put("expectedRevision", "0");
    String path = "/api/finance/meters/" + source.nextMeterId() + "/assignments";
    String payload = json.writeValueAsString(body);
    var stale =
        mvc.perform(
                post(path)
                    .cookie(finance.cookie())
                    .cookie(new Cookie("XSRF-TOKEN", "assignment-stale"))
                    .header("X-XSRF-TOKEN", "assignment-stale")
                    .contentType("application/json")
                    .content(
                        payload.replace(
                            "\"expectedRevision\":\"0\"", "\"expectedRevision\":\"1\"")))
            .andReturn()
            .getResponse();
    assertThat(stale.getStatus()).as(stale.getContentAsString()).isEqualTo(409);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment WHERE meter_id=?",
                Integer.class,
                source.nextMeterId()))
        .isZero();
    assertThat(
            mvc.perform(
                    post(path)
                        .cookie(finance.cookie())
                        .contentType("application/json")
                        .content(payload))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(
            mvc.perform(
                    post(path)
                        .cookie(new Cookie("XSRF-TOKEN", "assignment-anonymous"))
                        .header("X-XSRF-TOKEN", "assignment-anonymous")
                        .contentType("application/json")
                        .content(payload))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
    var request =
        post(path)
            .cookie(finance.cookie())
            .cookie(new Cookie("XSRF-TOKEN", "assignment"))
            .header("X-XSRF-TOKEN", "assignment")
            .contentType("application/json")
            .content(payload);
    var first = mvc.perform(request).andReturn().getResponse();
    assertThat(first.getStatus()).as(first.getContentAsString()).isEqualTo(200);
    var data = json.readTree(first.getContentAsString()).get("data");
    assertThat(data.get("meterId").asText()).isEqualTo(source.nextMeterId().toString());
    assertThat(data.get("effectiveTo").isNull()).isTrue();
    var replay = mvc.perform(request).andReturn().getResponse();
    assertThat(replay.getStatus()).isEqualTo(200);
    assertThat(json.readTree(replay.getContentAsString()).get("data")).isEqualTo(data);
    body.put("effectiveFrom", AT.plusSeconds(101).toString());
    var changed =
        mvc.perform(
                post(path)
                    .cookie(finance.cookie())
                    .cookie(new Cookie("XSRF-TOKEN", "assignment-changed"))
                    .header("X-XSRF-TOKEN", "assignment-changed")
                    .contentType("application/json")
                    .content(json.writeValueAsString(body)))
            .andReturn()
            .getResponse();
    assertThat(changed.getStatus()).as(changed.getContentAsString()).isEqualTo(409);
    body.put("effectiveFrom", AT.plusSeconds(100).toString());
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment WHERE meter_id=?",
                Integer.class,
                source.nextMeterId()))
        .isEqualTo(1);
    body.put("requestId", UUID.randomUUID());
    var overlap =
        mvc.perform(
                post(path)
                    .cookie(finance.cookie())
                    .cookie(new Cookie("XSRF-TOKEN", "assignment"))
                    .header("X-XSRF-TOKEN", "assignment")
                    .contentType("application/json")
                    .content(json.writeValueAsString(body)))
            .andReturn()
            .getResponse();
    assertThat(overlap.getStatus()).isEqualTo(409);
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void storageFailureRollsBackReplacementAndSameHttpRequestCanRetry() throws Exception {
    var payload = body(UUID.randomUUID());
    var original = assignmentReads.find(source.assignmentId());
    long requests = jdbc.queryForObject("SELECT count(*) FROM finance_request", Long.class);
    long readings = jdbc.queryForObject("SELECT count(*) FROM finance_reading", Long.class);
    jdbc.execute(
        "CREATE FUNCTION f15_http_replacement_fail() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'synthetic replacement failure'; END $$");
    jdbc.execute(
        "CREATE TRIGGER f15_http_replacement_fail BEFORE INSERT ON finance_reading FOR EACH ROW EXECUTE FUNCTION f15_http_replacement_fail()");
    try {
      var failed = replace(payload);
      assertThat(failed.getStatus()).isEqualTo(500);
      assertThat(failed.getContentAsString())
          .doesNotContain("synthetic replacement failure", "INSERT INTO");
      assertThat(assignmentReads.find(source.assignmentId())).isEqualTo(original);
      assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_request", Long.class))
          .isEqualTo(requests);
      assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_reading", Long.class))
          .isEqualTo(readings);
    } finally {
      jdbc.execute("DROP TRIGGER f15_http_replacement_fail ON finance_reading");
      jdbc.execute("DROP FUNCTION f15_http_replacement_fail()");
    }
    assertThat(replace(payload).getStatus()).isEqualTo(201);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_reading", Long.class))
        .isEqualTo(readings + 2);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-06")
  @Tag("BR-AUTH-03")
  void cookieCsrfAtomicReplacementAndReplayExposeServerCreatedBoundaryReadings() throws Exception {
    var path = "/api/finance/meter-replacements";
    var payload = body(UUID.randomUUID());
    assertThat(
            mvc.perform(
                    post(path)
                        .cookie(new Cookie("XSRF-TOKEN", "replacement-anonymous"))
                        .header("X-XSRF-TOKEN", "replacement-anonymous")
                        .contentType("application/json")
                        .content(payload))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
    assertThat(
            mvc.perform(
                    post(path)
                        .cookie(finance.cookie())
                        .contentType("application/json")
                        .content(payload))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    var request =
        post(path)
            .cookie(finance.cookie())
            .cookie(new Cookie("XSRF-TOKEN", "replacement-csrf"))
            .header("X-XSRF-TOKEN", "replacement-csrf")
            .contentType("application/json")
            .content(payload);
    var first = mvc.perform(request).andReturn().getResponse();
    assertThat(first.getStatus()).as(first.getContentAsString()).isEqualTo(201);
    JsonNode response = json.readTree(first.getContentAsString()).get("data");
    assertThat(response.size()).isEqualTo(9);
    assertThat(response.get("closedAssignmentId").asText())
        .isEqualTo(source.assignmentId().toString());
    assertThat(response.get("newMeterId").asText()).isEqualTo(source.nextMeterId().toString());
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isEqualTo(2);
    var replay = mvc.perform(request).andReturn().getResponse();
    assertThat(replay.getStatus()).isEqualTo(201);
    assertThat(json.readTree(replay.getContentAsString()).get("data")).isEqualTo(response);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isEqualTo(2);
    var api = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(api.getStatus()).isEqualTo(200);
    assertThat(json.readTree(api.getContentAsString()).get("paths").get(path).get("post"))
        .isNotNull();
  }
}
