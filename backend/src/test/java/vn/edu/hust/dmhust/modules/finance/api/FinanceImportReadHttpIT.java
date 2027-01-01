package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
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
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/** Persisted synthetic diagnostic fixture tests the read contract, not CSV acceptance. */
@SpringBootTest(
    properties = {
      "dms.finance.import-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceImportReadHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/meter-imports/";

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
  @Autowired ImportWriteRepository imports;
  private TestSessions sessions;
  private TestSessions.Session finance;
  private ReadingImport source;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-import-reader", RoleCode.FINANCE_STAFF);
    var creator = sessions.staff("f15-import-creator", RoleCode.FINANCE_STAFF);
    var at = Instant.parse("2026-12-01T00:00:00Z");
    var file =
        FinanceEvidence.create(
            UUID.randomUUID(),
            FinanceEvidence.Kind.READING_SOURCE,
            "text/plain",
            "Synthetic persisted diagnostic source".getBytes(StandardCharsets.UTF_8),
            creator.accountId(),
            at);
    var rows = new ArrayList<ReadingImport.RowReport>();
    for (int i = 0; i < 125; i++)
      rows.add(
          new ReadingImport.RowReport(
              i,
              i == 124
                  ? ReadingImport.Status.EXCEPTION
                  : i == 1 ? ReadingImport.Status.DUPLICATE : ReadingImport.Status.VALID,
              i == 124 ? "SYNTHETIC_UNVERIFIED_READING" : null));
    source =
        new ReadingImport(
            UUID.randomUUID(),
            null,
            file.id(),
            file.sha256(),
            creator.accountId(),
            at,
            0,
            ReadingImport.Outcome.EXCEPTION,
            null,
            null,
            rows);
    tx.executeWithoutResult(s -> {
      evidence.store(file);
      imports.insert(source);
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
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void summaryCountsTheWholeReportIncludingAnExceptionAfterItsFirstHundredRows() throws Exception {
    var view = data(PATH + source.id());
    assertThat(view.size()).isEqualTo(8);
    assertThat(view.get("id").asText()).isEqualTo(source.id().toString());
    assertThat(view.get("revision").asText()).isEqualTo("0");
    assertThat(view.get("accepted").asBoolean()).isFalse();
    assertThat(view.get("rowResults").size()).isEqualTo(100);
    assertThat(view.get("totalRows").asInt()).isEqualTo(125);
    assertThat(view.get("validRows").asInt()).isEqualTo(123);
    assertThat(view.get("duplicateRows").asInt()).isEqualTo(1);
    assertThat(view.get("exceptionRows").asInt()).isEqualTo(1);
    assertThat(view.get("rowResults").get(0).get("reason").isNull()).isTrue();
    assertThat(view.get("rowResults").get(1).get("status").asText()).isEqualTo("DUPLICATE");
    assertThat(view.has("actor")).isFalse();
    assertThat(view.has("sourceDigest")).isFalse();
    assertThat(
            jdbc.queryForObject(
                "SELECT outcome FROM finance_import WHERE id=?", String.class, source.id()))
        .isEqualTo("EXCEPTION");
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void rowsAreZeroBasedAndBoundedWithStableBeyondLastTotals() throws Exception {
    var view = data(PATH + source.id() + "/rows?page=1&size=100");
    assertThat(view.get("items").size()).isEqualTo(25);
    assertThat(view.get("totalElements").asInt()).isEqualTo(125);
    assertThat(view.get("totalPages").asInt()).isEqualTo(2);
    assertThat(view.get("items").get(0).get("row").asInt()).isEqualTo(100);
    assertThat(view.get("items").get(24).get("reason").asText())
        .isEqualTo("SYNTHETIC_UNVERIFIED_READING");
    var beyond = data(PATH + source.id() + "/rows?page=2147483647&size=100");
    assertThat(beyond.get("items").size()).isZero();
    assertThat(beyond.get("totalElements").asInt()).isEqualTo(125);
    assertThat(read(PATH + UUID.randomUUID() + "/rows", finance).getStatus()).isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void operationDenialPrecedesMalformedScopeAndPaginationWithoutExposingAnImport()
      throws Exception {
    assertThat(read(PATH + source.id(), null).getStatus()).isEqualTo(401);
    for (RoleCode role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var denied = sessions.staff("f15-import-denied", role);
      assertThat(read(PATH + "bad/rows?size=bad", denied).getStatus()).isEqualTo(403);
      assertThat(read(PATH + source.id(), denied).getStatus()).isEqualTo(403);
    }
    for (String query : List.of("?size=0", "?size=101", "?page=-1", "?page=bad"))
      assertThat(read(PATH + source.id() + "/rows" + query, finance).getStatus())
          .as(query)
          .isEqualTo(400);
    assertThat(read(PATH + "bad", finance).getStatus()).isEqualTo(400);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(read(PATH + source.id(), finance).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void runtimeOpenApiHasTheOfferedReadPathsAndCompleteCounterShape() throws Exception {
    var r = read("/v3/api-docs", finance);
    assertThat(r.getStatus()).isEqualTo(200);
    var doc = json.readTree(r.getContentAsString());
    var paths = doc.get("paths");
    assertThat(paths.get(PATH + "{importId}")).isNotNull();
    assertThat(paths.get(PATH + "{importId}/rows").has("get")).isTrue();
    var schema = doc.get("components").get("schemas").get("FinanceImportSummary");
    assertThat(schema.get("required").size()).isEqualTo(8);
    assertThat(schema.get("properties").get("rowResults").get("maxItems").asInt()).isEqualTo(100);
  }
}
