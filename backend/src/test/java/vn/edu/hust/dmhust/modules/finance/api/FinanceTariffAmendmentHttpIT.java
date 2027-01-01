package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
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

/** Real Finance persistence and Identity; only future unused amendments are admitted. */
@SpringBootTest(
    properties = {
      "dms.finance.tariff-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceTariffAmendmentHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/utility-tariffs/";
  private static final Instant AT = Instant.parse("2027-01-31T16:59:59Z");
  private static final LocalDate MONTH = LocalDate.of(2027, 2, 1);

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
  @Autowired TariffWriteRepository tariffs;
  private TestSessions sessions;
  private TestSessions.Session finance;
  private UUID tariff, proof, installation;

  @BeforeEach
  void setup() {
    clock.set(AT);
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-tariff-amend", RoleCode.FINANCE_STAFF);
    var h = new HousingFixtures(jdbc);
    var day = LocalDate.of(2026, 1, 1);
    var building = h.building(1);
    var type = h.roomType("Synthetic-" + UUID.randomUUID(), 1, 100, "ACTIVE", day);
    var room = h.room(building, "1", type, day);
    var meter = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    tariff = UUID.randomUUID();
    proof = UUID.randomUUID();
    installation = UUID.randomUUID();
    tx.executeWithoutResult(s -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "Synthetic tariff correction proof".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              AT));
      evidence.store(
          FinanceEvidence.create(
              installation,
              FinanceEvidence.Kind.REPLACEMENT,
              "text/plain",
              "Synthetic installation".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              AT));
      meters.insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      assignments.insert(
          assignment,
          new MeterAssignmentPolicy.Assignment(
              meter, room, Meter.Utility.WATER, Instant.parse("2027-01-01T00:00:00Z"), null),
          installation,
          finance.accountId(),
          AT);
      tariffs.insert(
          tariff,
          new UtilityTariff.Rate(assignment, Meter.Utility.WATER, MONTH, BigDecimal.TEN, 1, false),
          finance.accountId(),
          AT);
    });
  }

  private String body(
      UUID request, long expected, UUID origin, String action, String price, UUID evidenceId)
      throws Exception {
    var fields = new LinkedHashMap<String, Object>();
    fields.put("requestId", request.toString());
    fields.put("expectedRevision", Long.toString(expected));
    fields.put("sourceCorrectionId", origin.toString());
    fields.put("action", action);
    fields.put("unitPrice", price);
    fields.put("reason", "Synthetic future tariff amendment");
    fields.put("evidenceReference", evidenceId.toString());
    return json.writeValueAsString(fields);
  }

  private String body(UUID request, String action, String price) throws Exception {
    return body(request, 1, UUID.randomUUID(), action, price, proof);
  }

  private MockHttpServletResponse amend(
      String pathId, String body, TestSessions.Session actor, boolean csrf) throws Exception {
    var request = post(PATH + pathId + "/amendments").contentType("application/json").content(body);
    if (actor != null) request.cookie(actor.cookie());
    if (csrf)
      request
          .cookie(new Cookie("XSRF-TOKEN", "tariff-amend"))
          .header("X-XSRF-TOKEN", "tariff-amend");
    return mvc.perform(request).andReturn().getResponse();
  }

  private MockHttpServletResponse amend(String body) throws Exception {
    return amend(tariff.toString(), body, finance, true);
  }

  private JsonNode created(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    return json.readTree(response.getContentAsString()).get("data");
  }

  private JsonNode read(String suffix) throws Exception {
    var response =
        mvc.perform(get(PATH + tariff + suffix).cookie(finance.cookie())).andReturn().getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return json.readTree(response.getContentAsString()).get("data");
  }

  private long revisions() {
    return jdbc.queryForObject(
        "SELECT count(*) FROM finance_tariff_revision WHERE tariff_id=?", Long.class, tariff);
  }

  private long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void exactFutureAmendmentPreservesHistoryAndOriginalReplayAfterMonthBecomesEffective()
      throws Exception {
    var payload = body(UUID.randomUUID(), "SUPERSEDE_FUTURE", "999999999999.999999");
    var first = created(amend(payload));
    assertThat(first.size()).isEqualTo(7);
    assertThat(first.get("unitPrice").asText()).isEqualTo("999999999999.999999");
    assertThat(first.get("revision").asText()).isEqualTo("2");
    assertThat(created(amend(payload))).isEqualTo(first);
    var changed = amend(payload.replace("999999999999.999999", "0"));
    assertThat(changed.getStatus()).isEqualTo(409);
    assertThat(changed.getContentAsString()).contains("IDEMPOTENCY_CONFLICT");
    var history = read("/history").get("items");
    assertThat(history.size()).isEqualTo(2);
    assertThat(history.get(0).get("unitPrice").asText()).isEqualTo("10");
    assertThat(history.get(1).get("unitPrice").asText()).isEqualTo("999999999999.999999");
    clock.set(Instant.parse("2027-01-31T17:00:00Z"));
    assertThat(created(amend(payload))).isEqualTo(first);
    var noHistoricalBypass =
        amend(body(UUID.randomUUID(), 2, UUID.randomUUID(), "SUPERSEDE_FUTURE", "0", proof));
    assertThat(noHistoricalBypass.getStatus()).isEqualTo(409);
    assertThat(noHistoricalBypass.getContentAsString()).contains("TARIFF_CONFLICT");
    assertThat(revisions()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void cancellationReturnsNullWithoutDestroyingItsOriginalOrAllowingFurtherChanges()
      throws Exception {
    var payload = body(UUID.randomUUID(), "CANCEL_FUTURE", null);
    var result = created(amend(payload));
    assertThat(result.get("cancelled").asBoolean()).isTrue();
    assertThat(result.get("unitPrice").isNull()).isTrue();
    assertThat(read("")).isEqualTo(result);
    var history = read("/history").get("items");
    assertThat(history.get(0).get("unitPrice").asText()).isEqualTo("10");
    assertThat(history.get(1).get("unitPrice").isNull()).isTrue();
    assertThat(created(amend(payload))).isEqualTo(result);
    var next = amend(body(UUID.randomUUID(), 2, UUID.randomUUID(), "SUPERSEDE_FUTURE", "0", proof));
    assertThat(next.getStatus()).isEqualTo(409);
    assertThat(revisions()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-001-05")
  @Tag("AC-S2-F15-003-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void actualCookieCsrfAndFreshRoleProtectTheAmendmentBeforeMalformedInput() throws Exception {
    var payload = body(UUID.randomUUID(), "SUPERSEDE_FUTURE", "0");
    assertThat(amend(tariff.toString(), payload, null, true).getStatus()).isEqualTo(401);
    assertThat(amend(tariff.toString(), payload, finance, false).getStatus()).isEqualTo(403);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var denied = sessions.staff("f15-tariff-amend-denied", role);
      assertThat(amend("bad", "{", denied, true).getStatus()).isEqualTo(403);
    }
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(amend("bad", "{", finance, true).getStatus()).isEqualTo(403);
    assertThat(revisions()).isOne();
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void invalidOrWrongPurposeSourcesAndHistoricalActionHaveNoEffects() throws Exception {
    long requests = count("finance_request"), origins = count("finance_source_correction");
    var wrongProof =
        body(UUID.randomUUID(), 1, UUID.randomUUID(), "SUPERSEDE_FUTURE", "0", installation);
    var evidenceConflict = amend(wrongProof);
    assertThat(evidenceConflict.getStatus()).isEqualTo(409);
    assertThat(evidenceConflict.getContentAsString()).contains("EVIDENCE_CONFLICT");
    assertThat(amend(body(UUID.randomUUID(), "CORRECT_EFFECTIVE", "0")).getStatus()).isEqualTo(409);
    assertThat(amend(body(UUID.randomUUID(), "CANCEL_FUTURE", "0")).getStatus()).isEqualTo(400);
    assertThat(amend(body(UUID.randomUUID(), "SUPERSEDE_FUTURE", "0.0000001")).getStatus())
        .isEqualTo(400);
    assertThat(
            amend(
                    UUID.randomUUID().toString(),
                    body(UUID.randomUUID(), "SUPERSEDE_FUTURE", "0"),
                    finance,
                    true)
                .getStatus())
        .isEqualTo(404);
    assertThat(count("finance_request")).isEqualTo(requests);
    assertThat(count("finance_source_correction")).isEqualTo(origins);
    assertThat(revisions()).isOne();
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void duplicateRequestsAndCompetingRevisionsCommitOnlyOneEffect() throws Exception {
    var payload = body(UUID.randomUUID(), "SUPERSEDE_FUTURE", "0");
    try (var pool = Executors.newFixedThreadPool(2)) {
      var start = new CountDownLatch(1);
      Callable<MockHttpServletResponse> call =
          () -> {
            start.await();
            return amend(payload);
          };
      var one = pool.submit(call);
      var two = pool.submit(call);
      start.countDown();
      assertThat(created(one.get(30, TimeUnit.SECONDS)))
          .isEqualTo(created(two.get(30, TimeUnit.SECONDS)));
      assertThat(revisions()).isEqualTo(2);
      var race = new CountDownLatch(1);
      var firstPayload =
          body(UUID.randomUUID(), 2, UUID.randomUUID(), "SUPERSEDE_FUTURE", "1", proof);
      var secondPayload =
          body(UUID.randomUUID(), 2, UUID.randomUUID(), "SUPERSEDE_FUTURE", "2", proof);
      var first =
          pool.submit(() -> {
            race.await();
            return amend(firstPayload);
          });
      var second =
          pool.submit(() -> {
            race.await();
            return amend(secondPayload);
          });
      race.countDown();
      var responses = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
      assertThat(responses.stream().map(MockHttpServletResponse::getStatus).toList())
          .containsExactlyInAnyOrder(201, 409);
      // Origin uniqueness can arbitrate before the tariff CAS; either declared conflict is valid.
      assertThat(
              responses.stream()
                  .filter(r -> r.getStatus() == 409)
                  .findFirst()
                  .orElseThrow()
                  .getContentAsString())
          .containsAnyOf("REVISION_CONFLICT", "TARIFF_CONFLICT");
      assertThat(revisions()).isEqualTo(3);
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_source_correction WHERE source_kind='TARIFF' AND source_id=?",
                  Long.class,
                  tariff))
          .isEqualTo(2);
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_request WHERE actor_id=? AND operation='TARIFF_AMEND_FUTURE_V1' AND resource_key=?",
                  Long.class,
                  finance.accountId(),
                  tariff.toString()))
          .isEqualTo(2);
    }
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void databaseFailureRollsBackOriginRequestAndProjectionBeforeIdenticalRetry() throws Exception {
    var payload = body(UUID.randomUUID(), "SUPERSEDE_FUTURE", "0");
    long requests = count("finance_request"), origins = count("finance_source_correction");
    jdbc.execute(
        "CREATE FUNCTION f15_fail_tariff_amend() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''synthetic amendment failure''; END'");
    jdbc.execute(
        "CREATE TRIGGER f15_fail_tariff_amend BEFORE INSERT ON finance_tariff_revision FOR EACH ROW EXECUTE FUNCTION f15_fail_tariff_amend()");
    try {
      var failed = amend(payload);
      assertThat(failed.getStatus()).isEqualTo(500);
      assertThat(failed.getContentAsString())
          .doesNotContain("synthetic amendment failure", "INSERT INTO");
      assertThat(count("finance_request")).isEqualTo(requests);
      assertThat(count("finance_source_correction")).isEqualTo(origins);
      assertThat(revisions()).isOne();
      assertThat(read("").get("revision").asText()).isEqualTo("1");
    } finally {
      jdbc.execute("DROP TRIGGER f15_fail_tariff_amend ON finance_tariff_revision");
      jdbc.execute("DROP FUNCTION f15_fail_tariff_amend()");
    }
    created(amend(payload));
    assertThat(revisions()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void runtimeOpenApiDeclaresTheOfferedAmendmentBodyAndHistoricalRestriction() throws Exception {
    var response =
        mvc.perform(get("/v3/api-docs").cookie(finance.cookie())).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    var doc = json.readTree(response.getContentAsString());
    var operation = doc.get("paths").get(PATH + "{tariffId}/amendments").get("post");
    assertThat(operation.get("operationId").asText()).isEqualTo("amendFinanceTariff");
    assertThat(operation.get("description").asText())
        .contains("Historical correction remains unavailable");
    assertThat(operation.get("responses").has("201")).isTrue();
    var input = doc.get("components").get("schemas").get("FinanceTariffAmendmentInput");
    assertThat(input.get("required").size()).isEqualTo(7);
    assertThat(input.get("additionalProperties").asBoolean()).isFalse();
  }
}
