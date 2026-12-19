package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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
      "dms.finance.tariff-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:finance-read-http-test.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceTariffCreateHttpIT {
  private static final String URL = SharedPostgres.freshDatabase(),
      PATH = "/api/finance/utility-tariffs";
  private static final Instant AT = Instant.parse("2027-01-14T00:00:00Z"),
      BEGIN = Instant.parse("2027-01-01T00:00:00Z");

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
  @Autowired EvidenceWriteRepository evidence;
  @Autowired MeterWriteRepository meters;
  @Autowired MeterAssignmentWriteRepository assignments;

  private record Source(UUID id, String revision) {}

  private TestSessions sessions;
  private TestSessions.Session finance;
  private Source source;

  @BeforeEach
  void setup() {
    clock.set(AT);
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-tariff-create", RoleCode.FINANCE_STAFF);
    source = assignment();
  }

  private Source assignment() {
    var h = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = h.building(1);
    var type = h.roomType("Synthetic-" + UUID.randomUUID(), 1, 100, "ACTIVE", date);
    var room = h.room(building, "1", type, date);
    var meter = UUID.randomUUID();
    var id = UUID.randomUUID();
    var proof = UUID.randomUUID();
    var at = clock.instant();
    tx.executeWithoutResult(s -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.REPLACEMENT,
              "text/plain",
              "Synthetic retained installation".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              at));
      meters.insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      assignments.insert(
          id,
          new MeterAssignmentPolicy.Assignment(meter, room, Meter.Utility.WATER, BEGIN, null),
          proof,
          finance.accountId(),
          at);
    });
    return new Source(
        id,
        jdbc.queryForObject(
                "SELECT current_revision FROM finance_meter_assignment WHERE id=?", UUID.class, id)
            .toString());
  }

  private String body(UUID request, Source s, String month, String price) throws Exception {
    return json.writeValueAsString(
        Map.of(
            "requestId",
            request,
            "meterAssignmentId",
            s.id(),
            "expectedRevision",
            s.revision(),
            "utility",
            "WATER",
            "effectiveMonth",
            month,
            "unitPrice",
            price));
  }

  private MockHttpServletResponse postBody(String value, TestSessions.Session actor, boolean csrf)
      throws Exception {
    var r = post(PATH).contentType("application/json").content(value);
    if (actor != null) r.cookie(actor.cookie());
    if (csrf)
      r.cookie(new Cookie("XSRF-TOKEN", "tariff-create")).header("X-XSRF-TOKEN", "tariff-create");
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
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void exactInitialScheduleReplaysItsOriginalIdentityAndIsReadableWithoutASecondReviewer()
      throws Exception {
    var payload = body(UUID.randomUUID(), source, "2027-02-01", "999999999999.999999");
    long before = count("finance_tariff");
    var first = created(postBody(payload, finance, true));
    assertThat(first.size()).isEqualTo(7);
    assertThat(first.get("unitPrice").asText()).isEqualTo("999999999999.999999");
    assertThat(first.get("meterAssignmentId").asText()).isEqualTo(source.id().toString());
    assertThat(first.get("revision").asText()).isEqualTo("1");
    assertThat(first.get("cancelled").asBoolean()).isFalse();
    assertThat(created(postBody(payload, finance, true))).isEqualTo(first);
    assertThat(count("finance_tariff")).isEqualTo(before + 1);
    var get =
        mvc.perform(get(PATH + "/" + first.get("id").asText()).cookie(finance.cookie()))
            .andReturn()
            .getResponse();
    assertThat(get.getStatus()).isEqualTo(200);
    assertThat(json.readTree(get.getContentAsString()).get("data")).isEqualTo(first);
    var api = mvc.perform(get("/v3/api-docs").cookie(finance.cookie())).andReturn().getResponse();
    assertThat(api.getStatus()).isEqualTo(200);
    var schema =
        json.readTree(api.getContentAsString())
            .get("components")
            .get("schemas")
            .get("FinanceTariffCreateInput");
    assertThat(schema.get("required").size()).isEqualTo(6);
    assertThat(schema.get("additionalProperties").asBoolean()).isFalse();
    assertThat(schema.get("properties").get("unitPrice").get("type").asText()).isEqualTo("string");
    assertThat(schema.get("properties").get("effectiveMonth").get("pattern").asText())
        .contains("0000");

    assertThat(postBody(payload.replace("999999999999.999999", "1"), finance, true).getStatus())
        .isEqualTo(409);
    assertThat(
            postBody(body(UUID.randomUUID(), source, "2027-02-01", "1"), finance, true).getStatus())
        .isEqualTo(409);
    var zero =
        created(postBody(body(UUID.randomUUID(), source, "2027-03-01", "0.000000"), finance, true));
    assertThat(zero.get("unitPrice").asText()).isEqualTo("0");
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-003-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void cookieCsrfAndActiveFinancePermissionPrecedeBodyValidation() throws Exception {
    var payload = body(UUID.randomUUID(), source, "2027-02-01", "1");
    assertThat(postBody(payload, null, true).getStatus()).isEqualTo(401);
    assertThat(postBody(payload, finance, false).getStatus()).isEqualTo(403);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var denied = sessions.staff("tariff-create-denied", role);
      assertThat(postBody("bad", denied, true).getStatus()).isEqualTo(403);
    }
    long requests = count("finance_request"), tariffs = count("finance_tariff");
    for (var b :
        List.of(
            "bad",
            "{}",
            payload.replace("\"1\"", "1"),
            payload.replace("2027-02-01", "2027-02-02"),
            payload.replace("2027-02-01", "+10000-02-01"),
            payload.replace("2027-02-01", "0000-02-01"),
            payload.replace("\"1\"", "\"1e2\""),
            payload.substring(0, payload.length() - 1) + ",\"rent\":1}",
            payload.substring(0, payload.length() - 1) + ",\"unitPrice\":\"2\"}"))
      assertThat(postBody(b, finance, true).getStatus()).as(b).isEqualTo(400);
    assertThat(count("finance_request")).isEqualTo(requests);
    assertThat(count("finance_tariff")).isEqualTo(tariffs);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(postBody(payload, finance, true).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void actualAssignmentRevisionAndCalendarConflictsDoNotLeaveRequestEffects() throws Exception {
    long requests = count("finance_request"), tariffs = count("finance_tariff");
    var stale =
        postBody(
            body(
                UUID.randomUUID(),
                new Source(source.id(), UUID.randomUUID().toString()),
                "2027-02-01",
                "1"),
            finance,
            true);
    assertThat(stale.getStatus()).isEqualTo(409);
    assertThat(json.readTree(stale.getContentAsString()).get("error").get("code").asText())
        .isEqualTo("REVISION_CONFLICT");
    assertThat(
            postBody(
                    body(
                        UUID.randomUUID(),
                        new Source(UUID.randomUUID(), source.revision()),
                        "2027-02-01",
                        "1"),
                    finance,
                    true)
                .getStatus())
        .isEqualTo(404);
    assertThat(
            postBody(body(UUID.randomUUID(), source, "2026-12-01", "1"), finance, true).getStatus())
        .isEqualTo(409);
    assertThat(count("finance_request")).isEqualTo(requests);
    assertThat(count("finance_tariff")).isEqualTo(tariffs);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  void vietnamMonthBoundaryIsEvaluatedByTheInjectedClockOnADistinctUnpricedAssignment()
      throws Exception {
    clock.set(Instant.parse("2027-01-31T16:59:59Z"));
    finance = sessions.staff("tariff-month-boundary", RoleCode.FINANCE_STAFF);
    var other = assignment();
    created(postBody(body(UUID.randomUUID(), source, "2027-02-01", "1"), finance, true));
    clock.advance(Duration.ofSeconds(2));
    var result = postBody(body(UUID.randomUUID(), other, "2027-02-01", "1"), finance, true);
    assertThat(result.getStatus()).isEqualTo(409);
    assertThat(json.readTree(result.getContentAsString()).get("error").get("code").asText())
        .isEqualTo("TARIFF_CONFLICT");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_tariff WHERE assignment_scope=?",
                Long.class,
                other.id()))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void concurrentSameRequestReplaysOnceAndNaturalDuplicateConflictsAtomically() throws Exception {
    var payload = body(UUID.randomUUID(), source, "2027-02-01", "12.340000");
    long requests = count("finance_request"), tariffs = count("finance_tariff");
    var pool = Executors.newFixedThreadPool(2);
    var gate = new CountDownLatch(1);
    try {
      Callable<MockHttpServletResponse> c =
          () -> {
            gate.await();
            return postBody(payload, finance, true);
          };
      var a = pool.submit(c);
      var b = pool.submit(c);
      gate.countDown();
      assertThat(created(a.get(30, TimeUnit.SECONDS)))
          .isEqualTo(created(b.get(30, TimeUnit.SECONDS)));
    } finally {
      pool.shutdownNow();
    }
    assertThat(count("finance_request")).isEqualTo(requests + 1);
    assertThat(count("finance_tariff")).isEqualTo(tariffs + 1);
    assertThat(
            postBody(body(UUID.randomUUID(), source, "2027-02-01", "12.34"), finance, true)
                .getStatus())
        .isEqualTo(409);
    long beforeNaturalRequests = count("finance_request"),
        beforeNaturalTariffs = count("finance_tariff");
    var rival = sessions.staff("tariff-natural-rival", RoleCode.FINANCE_STAFF);
    var naturalPool = Executors.newFixedThreadPool(2);
    var naturalGate = new CountDownLatch(1);
    try {
      var leftPayload = body(UUID.randomUUID(), source, "2027-03-01", "3");
      var rightPayload = body(UUID.randomUUID(), source, "2027-03-01", "4");
      var left =
          naturalPool.submit(() -> {
            naturalGate.await();
            return postBody(leftPayload, finance, true);
          });
      var right =
          naturalPool.submit(() -> {
            naturalGate.await();
            return postBody(rightPayload, rival, true);
          });
      naturalGate.countDown();
      assertThat(
              List.of(
                  left.get(30, TimeUnit.SECONDS).getStatus(),
                  right.get(30, TimeUnit.SECONDS).getStatus()))
          .containsExactlyInAnyOrder(201, 409);
    } finally {
      naturalPool.shutdownNow();
    }
    assertThat(count("finance_request")).isEqualTo(beforeNaturalRequests + 1);
    assertThat(count("finance_tariff")).isEqualTo(beforeNaturalTariffs + 1);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void realStorageFailureRollsBackRequestParentAndHistoryThenTheSameRequestCanRetry()
      throws Exception {
    var payload = body(UUID.randomUUID(), source, "2027-02-01", "2");
    long requests = count("finance_request"),
        tariffs = count("finance_tariff"),
        history = count("finance_tariff_revision");
    jdbc.execute(
        "CREATE FUNCTION f15_fail_tariff_create() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''synthetic tariff failure''; END'");
    jdbc.execute(
        "CREATE TRIGGER f15_fail_tariff_create BEFORE INSERT ON finance_tariff FOR EACH ROW EXECUTE FUNCTION f15_fail_tariff_create()");
    try {
      var failed = postBody(payload, finance, true);
      assertThat(failed.getStatus()).isEqualTo(500);
      assertThat(failed.getContentAsString())
          .doesNotContain("synthetic tariff failure", "INSERT INTO");
      assertThat(count("finance_request")).isEqualTo(requests);
      assertThat(count("finance_tariff")).isEqualTo(tariffs);
      assertThat(count("finance_tariff_revision")).isEqualTo(history);
    } finally {
      jdbc.execute("DROP TRIGGER f15_fail_tariff_create ON finance_tariff");
      jdbc.execute("DROP FUNCTION f15_fail_tariff_create()");
    }
    created(postBody(payload, finance, true));
    assertThat(count("finance_tariff")).isEqualTo(tariffs + 1);
    assertThat(count("finance_tariff_revision")).isEqualTo(history + 1);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-003-02")
  @Tag("BR-AUTH-03")
  void futureAmendmentRequiresFinanceAndCorrectionEvidenceAndReplaysOriginal() throws Exception {
    var original =
        created(postBody(body(UUID.randomUUID(), source, "2027-03-01", "2"), finance, true));
    var tariffId = original.get("id").asText();
    var proof = UUID.randomUUID();
    tx.executeWithoutResult(s ->
        evidence.store(
            FinanceEvidence.create(
                proof,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                "Synthetic future tariff correction".getBytes(StandardCharsets.UTF_8),
                finance.accountId(),
                clock.instant())));
    var requestId = UUID.randomUUID();
    var payload =
        json.writeValueAsString(
            Map.of(
                "requestId",
                requestId,
                "expectedRevision",
                "1",
                "sourceCorrectionId",
                UUID.randomUUID(),
                "action",
                "SUPERSEDE_FUTURE",
                "unitPrice",
                "3.5",
                "evidenceReference",
                proof,
                "reason",
                "Correct future schedule"));
    String route = PATH + "/" + tariffId + "/amendments";
    var denied =
        mvc.perform(
                post(route)
                    .cookie(new Cookie("XSRF-TOKEN", "tariff-anonymous"))
                    .header("X-XSRF-TOKEN", "tariff-anonymous")
                    .contentType("application/json")
                    .content(payload))
            .andReturn()
            .getResponse();
    assertThat(denied.getStatus()).isEqualTo(401);
    var noCsrf =
        mvc.perform(
                post(route)
                    .cookie(finance.cookie())
                    .contentType("application/json")
                    .content(payload))
            .andReturn()
            .getResponse();
    assertThat(noCsrf.getStatus()).isEqualTo(403);
    var first =
        mvc.perform(
                post(route)
                    .cookie(finance.cookie())
                    .cookie(new Cookie("XSRF-TOKEN", "tariff-amend"))
                    .header("X-XSRF-TOKEN", "tariff-amend")
                    .contentType("application/json")
                    .content(payload))
            .andReturn()
            .getResponse();
    var amended = created(first);
    assertThat(amended.get("id").asText()).isEqualTo(tariffId);
    assertThat(amended.get("revision").asText()).isEqualTo("2");
    assertThat(amended.get("unitPrice").asText()).isEqualTo("3.5");
    var replay =
        mvc.perform(
                post(route)
                    .cookie(finance.cookie())
                    .cookie(new Cookie("XSRF-TOKEN", "tariff-amend"))
                    .header("X-XSRF-TOKEN", "tariff-amend")
                    .contentType("application/json")
                    .content(payload))
            .andReturn()
            .getResponse();
    assertThat(created(replay)).isEqualTo(amended);
    assertThat(count("finance_source_correction")).isEqualTo(1);
    var api = mvc.perform(get("/v3/api-docs").cookie(finance.cookie())).andReturn().getResponse();
    assertThat(
            json.readTree(api.getContentAsString())
                .get("paths")
                .get(route.replace(tariffId, "{tariffId}"))
                .get("post"))
        .isNotNull();
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void futureCancellationRequiresExplicitNullAndRejectsChangedReplayOrUnsupportedAction()
      throws Exception {
    var original =
        created(postBody(body(UUID.randomUUID(), source, "2027-04-01", "2"), finance, true));
    var tariffId = original.get("id").asText();
    var proof = UUID.randomUUID();
    tx.executeWithoutResult(s ->
        evidence.store(
            FinanceEvidence.create(
                proof,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                "Synthetic cancellation".getBytes(StandardCharsets.UTF_8),
                finance.accountId(),
                clock.instant())));
    var payload = new LinkedHashMap<String, Object>();
    payload.put("requestId", UUID.randomUUID());
    payload.put("expectedRevision", "1");
    payload.put("sourceCorrectionId", UUID.randomUUID());
    payload.put("action", "CANCEL_FUTURE");
    payload.put("unitPrice", null);
    payload.put("evidenceReference", proof);
    payload.put("reason", "Cancel unused future schedule");
    var route = PATH + "/" + tariffId + "/amendments";
    var request =
        post(route)
            .cookie(finance.cookie())
            .cookie(new Cookie("XSRF-TOKEN", "tariff-cancel"))
            .header("X-XSRF-TOKEN", "tariff-cancel")
            .contentType("application/json")
            .content(json.writeValueAsString(payload));
    var cancelled = created(mvc.perform(request).andReturn().getResponse());
    assertThat(cancelled.get("cancelled").asBoolean()).isTrue();
    assertThat(cancelled.get("unitPrice").isNull()).isTrue();
    assertThat(cancelled.get("revision").asText()).isEqualTo("2");
    assertThat(created(mvc.perform(request).andReturn().getResponse())).isEqualTo(cancelled);
    var changed =
        json.writeValueAsString(payload)
            .replace("Cancel unused future schedule", "Different reason");
    assertThat(
            mvc.perform(
                    post(route)
                        .cookie(finance.cookie())
                        .cookie(new Cookie("XSRF-TOKEN", "tariff-cancel"))
                        .header("X-XSRF-TOKEN", "tariff-cancel")
                        .contentType("application/json")
                        .content(changed))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(409);
    var unsupported =
        json.writeValueAsString(payload).replace("CANCEL_FUTURE", "CORRECT_EFFECTIVE");
    assertThat(
            mvc.perform(
                    post(route)
                        .cookie(finance.cookie())
                        .cookie(new Cookie("XSRF-TOKEN", "tariff-cancel"))
                        .header("X-XSRF-TOKEN", "tariff-cancel")
                        .contentType("application/json")
                        .content(unsupported))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(400);
  }
}
