package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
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
      "dms.finance.tariff-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceTariffReadHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/utility-tariffs";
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
  private UUID assignment;
  private List<UUID> ids;
  @Autowired TariffWriteRepository tariffs;
  @Autowired SourceCorrectionWriteRepository corrections;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-import-create", RoleCode.FINANCE_STAFF);
    meter = UUID.randomUUID();
    assignment = UUID.randomUUID();
    ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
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
          assignment,
          new MeterAssignmentPolicy.Assignment(
              meter, room, Meter.Utility.WATER, AT.minusSeconds(1), null),
          proof,
          finance.accountId(),
          AT);
      for (int i = 0; i < 3; i++)
        tariffs.insert(
            ids.get(i),
            new UtilityTariff.Rate(
                assignment,
                Meter.Utility.WATER,
                LocalDate.of(2027, i + 1, 1),
                i == 1 ? java.math.BigDecimal.ZERO : java.math.BigDecimal.TEN,
                1,
                false),
            finance.accountId(),
            AT);
      var id = ids.get(2);
      var proofId = UUID.randomUUID();
      evidence.store(
          FinanceEvidence.create(
              proofId,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "Synthetic cancellation".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              AT));
      var origin =
          new SourceCorrection(
              UUID.randomUUID(),
              "TARIFF",
              id,
              "1",
              "2",
              proofId,
              "Synthetic future cancellation",
              finance.accountId(),
              AT);
      corrections.insert(origin);
      var previous =
          new UtilityTariff.Rate(
              assignment,
              Meter.Utility.WATER,
              LocalDate.of(2027, 3, 1),
              java.math.BigDecimal.TEN,
              1,
              false);
      tariffs.amend(
          id,
          previous,
          new UtilityTariff.Rate(
              assignment,
              Meter.Utility.WATER,
              previous.effectiveMonth(),
              previous.price(),
              2,
              true),
          origin);
    });
  }

  private MockHttpServletResponse read(String path, TestSessions.Session actor) throws Exception {
    var r = get(path);
    if (actor != null) r.cookie(actor.cookie());
    return mvc.perform(r).andReturn().getResponse();
  }

  private JsonNode data(String path) throws Exception {
    var r = read(path, finance);
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
    return json.readTree(r.getContentAsString()).get("data");
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void directorySupportsAllOfferedSortsFiltersAndStableEmptyPages() throws Exception {
    var base = PATH + "?meterAssignmentId=" + assignment + "&utility=WATER&size=2";
    var desc = data(base);
    assertThat(desc.get("totalElements").asInt()).isEqualTo(3);
    assertThat(desc.get("totalPages").asInt()).isEqualTo(2);
    assertThat(desc.get("items").get(0).get("id").asText()).isEqualTo(ids.get(2).toString());
    assertThat(desc.get("items").get(1).get("unitPrice").asText()).isEqualTo("0");
    var asc = data(base + "&sort=effectiveMonth,asc");
    assertThat(asc.get("items").get(0).get("id").asText()).isEqualTo(ids.get(0).toString());
    var uuid = data(base.replace("size=2", "size=100") + "&sort=id,asc");
    var actual = new ArrayList<String>();
    for (var v : uuid.get("items")) actual.add(v.get("id").asText());
    assertThat(actual).isSorted();
    var beyond = data(base + "&page=2147483647");
    assertThat(beyond.get("items").size()).isZero();
    assertThat(beyond.get("totalElements").asInt()).isEqualTo(3);
    assertThat(
            data(base.replace("utility=WATER", "utility=ELECTRICITY")).get("totalElements").asInt())
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void currentAndHistoryDistinguishAZeroPriceFromCancellationAndPreserveTheOriginal()
      throws Exception {
    var zero = data(PATH + "/" + ids.get(1));
    assertThat(zero.get("unitPrice").asText()).isEqualTo("0");
    assertThat(zero.get("cancelled").asBoolean()).isFalse();
    var cancelled = data(PATH + "/" + ids.get(2));
    assertThat(cancelled.get("unitPrice").isNull()).isTrue();
    assertThat(cancelled.get("cancelled").asBoolean()).isTrue();
    assertThat(cancelled.get("revision").asText()).isEqualTo("2");
    var h = data(PATH + "/" + ids.get(2) + "/history?size=1");
    assertThat(h.get("totalElements").asInt()).isEqualTo(2);
    assertThat(h.get("items").get(0).get("unitPrice").asText()).isEqualTo("10");
    assertThat(h.get("items").get(0).get("revision").asText()).isEqualTo("1");
    var next = data(PATH + "/" + ids.get(2) + "/history?size=1&page=1");
    assertThat(next.get("items").get(0).get("unitPrice").isNull()).isTrue();
    assertThat(next.get("items").get(0).get("cancelled").asBoolean()).isTrue();
    assertThat(
            data(PATH + "/" + ids.get(2) + "/history?page=2147483647").get("totalElements").asInt())
        .isEqualTo(2);
    assertThat(read(PATH + "/" + UUID.randomUUID(), finance).getStatus()).isEqualTo(404);
    assertThat(read(PATH + "/" + UUID.randomUUID() + "/history", finance).getStatus())
        .isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-003-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void financeWideScopeIsFreshAndAuthorizationPrecedesBadQueryDisclosure() throws Exception {
    assertThat(read(PATH, null).getStatus()).isEqualTo(401);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var other = sessions.staff("tariff-denied", role);
      assertThat(read(PATH + "/bad/history?page=bad", other).getStatus()).isEqualTo(403);
      assertThat(read(PATH + "?size=bad", other).getStatus()).isEqualTo(403);
    }
    for (var q :
        List.of("?page=-1", "?size=101", "?sort=id,desc", "?utility=BAD", "?meterAssignmentId=bad"))
      assertThat(read(PATH + q, finance).getStatus()).as(q).isEqualTo(400);
    assertThat(read(PATH + "/bad", finance).getStatus()).isEqualTo(400);
    assertThat(read(PATH + "/" + ids.get(0) + "/history?size=0", finance).getStatus())
        .isEqualTo(400);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(read(PATH, finance).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void projectionCorruptionFailsSecurelyAndOpenApiPublishesTheTariffCandidate() throws Exception {
    var r = read("/v3/api-docs", finance);
    assertThat(r.getStatus()).isEqualTo(200);
    var doc = json.readTree(r.getContentAsString());
    for (var path : List.of(PATH, PATH + "/{tariffId}", PATH + "/{tariffId}/history")) {
      assertThat(doc.get("paths").get(path).has("get")).isTrue();
      assertThat(doc.get("paths").get(path).has("post")).isEqualTo(path.equals(PATH));
    }
    var props = doc.get("components").get("schemas").get("FinanceTariff").get("properties");
    assertThat(props.has("cancelled")).isTrue();
    jdbc.update("UPDATE finance_tariff SET unit_price=99 WHERE id=?", ids.get(0));
    assertThat(read(PATH + "/" + ids.get(0), finance).getStatus()).isEqualTo(500);
    assertThat(read(PATH + "?meterAssignmentId=" + assignment, finance).getStatus()).isEqualTo(500);
  }
}
