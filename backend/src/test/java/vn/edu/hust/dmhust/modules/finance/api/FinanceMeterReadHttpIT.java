package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/** Actual cookie/session/permission producers and real PostgreSQL; no mock Finance repository. */
@SpringBootTest(
    properties = {
      "dms.finance.meter-read-api.enabled=true",
      "dms.docs.public=true",
      "DMS_CORS_ALLOWED_ORIGINS=https://trusted.example.test",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceMeterReadHttpIT {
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
    jdbc.update("DELETE FROM finance_meter");
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-http", RoleCode.FINANCE_STAFF);
  }

  private void meter(UUID id, String utility, String label, String limit) {
    jdbc.update(
        "INSERT INTO finance_meter(id,utility,unit,register_identity,normalized_identity,register_limit,revision) VALUES (?,?,?,?,?,?,7)",
        id,
        utility,
        utility.equals("WATER") ? "m3" : "kWh",
        label,
        label.toLowerCase(Locale.ROOT),
        limit == null ? null : new BigDecimal(limit));
  }

  private MockHttpServletResponse read(String path, TestSessions.Session session) throws Exception {
    var r = get(path);
    if (session != null) r.cookie(session.cookie());
    return mvc.perform(r).andReturn().getResponse();
  }

  private JsonNode data(MockHttpServletResponse r) throws Exception {
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
    return json.readTree(r.getContentAsString()).get("data");
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-001-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-49")
  void actualFinanceCookieReadsExactMeterFieldsAndStableFilteredPages() throws Exception {
    UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001"),
        last = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
    meter(first, "ELECTRICITY", "E-1", "999999999999.999999");
    meter(UUID.randomUUID(), "WATER", "W-1", null);
    meter(last, "ELECTRICITY", "E-2", null);
    var page = data(read(PATH + "?utility=ELECTRICITY&size=1&sort=id,desc", finance));
    assertThat(page.get("totalElements").asLong()).isEqualTo(2);
    assertThat(page.get("totalPages").asLong()).isEqualTo(2);
    assertThat(page.get("items").get(0).get("id").asText()).isEqualTo(last.toString());
    assertThat(page.get("items").get(0).get("registerLimit").isNull()).isTrue();
    var detail = data(read(PATH + "/" + first, finance));
    assertThat(detail.get("registerLimit").isString()).isTrue();
    assertThat(detail.get("registerLimit").asText()).isEqualTo("999999999999.999999");
    assertThat(detail.get("revision").asText()).isEqualTo("7");
    assertThat(page.get("items").get(0).get("revision").asText()).isEqualTo("7");
    assertThat(detail.has("normalizedIdentity")).isFalse();
    assertThat(
            data(read(PATH + "?utility=ELECTRICITY&page=1&size=1&sort=id,desc", finance))
                .get("items")
                .get(0)
                .get("id")
                .asText())
        .isEqualTo(first.toString());
    var beyond = data(read(PATH + "?page=20&size=1", finance));
    assertThat(beyond.get("totalElements").asLong()).isEqualTo(3);
    assertThat(beyond.get("items").size()).isZero();
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-001-05")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void realCookieStatusAndLiveRolePreventDisclosureBeforeQueryValidation() throws Exception {
    assertThat(read(PATH, null).getStatus()).isEqualTo(401);
    var admin = sessions.staff("f15-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(read(PATH + "?size=bad", admin).getStatus()).isEqualTo(403);
    assertThat(read(PATH + "/" + UUID.randomUUID(), admin).getStatus()).isEqualTo(403);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(read(PATH, finance).getStatus()).isEqualTo(403);
    var inactive = sessions.staff("f15-inactive", RoleCode.FINANCE_STAFF);
    new IdentityFixtures(jdbc).deactivate(inactive.accountId());
    assertThat(read(PATH, inactive).getStatus()).isIn(401, 403);
    var union = sessions.staff("f15-union", RoleCode.FINANCE_STAFF, RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(read(PATH, union).getStatus()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-001-05")
  void invalidBoundsSortAndUtilityUseSafeErrorsAndNoCookieMeansNoBearerAlternative()
      throws Exception {
    for (String query :
        List.of(
            "size=0",
            "size=101",
            "page=-1",
            "size=bad",
            "page=2147483648",
            "sort=identifier,asc",
            "sort=id,asc,id",
            "utility=GAS")) {
      var r = read(PATH + "?" + query, finance);
      assertThat(r.getStatus()).as(query + ":" + r.getContentAsString()).isEqualTo(400);
      assertThat(json.readTree(r.getContentAsString()).get("error").get("code").asText())
          .isEqualTo("VALIDATION_FAILED");
    }
    assertThat(read(PATH + "/" + UUID.randomUUID(), finance).getStatus()).isEqualTo(404);
    assertThat(read(PATH + "/bad-uuid", finance).getStatus()).isEqualTo(400);
    assertThat(
            mvc.perform(get(PATH).header("Authorization", "Bearer " + finance.cookie().getValue()))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
    assertThat(
            mvc.perform(
                    get(PATH)
                        .cookie(finance.cookie())
                        .header("Origin", "https://untrusted.example.test"))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-001-05")
  void enabledOpenApiDocumentsImplementedMeterRoutesAndCsrfStillGuardsUnsafeMethods()
      throws Exception {
    var r = read("/v3/api-docs", finance);
    assertThat(r.getStatus()).isEqualTo(200);
    java.nio.file.Files.writeString(
        java.nio.file.Path.of("target/finance-meter-openapi.json"), r.getContentAsString());
    var paths = json.readTree(r.getContentAsString()).get("paths");
    assertThat(paths.get(PATH).has("get")).isTrue();
    assertThat(paths.get(PATH).get("post").get("responses").has("201")).isTrue();
    assertThat(paths.get(PATH).get("post").get("responses").has("409")).isTrue();
    assertThat(paths.get(PATH + "/{meterId}").has("get")).isTrue();
    assertThat(paths.get(PATH + "/{meterId}/assignments").has("get")).isTrue();
    var meter =
        json.readTree(r.getContentAsString()).get("components").get("schemas").get("FinanceMeter");
    assertThat(meter.get("required").toString()).contains("registerLimit", "revision", "id");
    assertThat(meter.get("properties").get("registerLimit").toString()).contains("string", "null");
    var schemas = json.readTree(r.getContentAsString()).get("components").get("schemas");
    assertThat(schemas.get("FinanceMeterPage").get("required").toString())
        .contains("items", "page", "size", "totalElements", "totalPages");
    assertThat(schemas.get("FinanceMeterCreate").get("required").toString())
        .contains("requestId", "utility", "unit", "identifier");
    var assignment = schemas.get("FinanceMeterAssignment");
    assertThat(assignment.get("required").toString())
        .contains("id", "meterId", "roomId", "effectiveFrom", "effectiveTo", "revision");
    assertThat(assignment.get("properties").get("effectiveTo").toString())
        .contains("string", "null", "date-time");
    assertThat(
            mvc.perform(
                    delete(PATH)
                        .cookie(finance.cookie())
                        .contentType("application/json")
                        .content("{}"))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(
            mvc.perform(
                    delete(PATH)
                        .cookie(finance.cookie())
                        .cookie(
                            new jakarta.servlet.http.Cookie("XSRF-TOKEN", "f15-real-csrf-token"))
                        .header("X-XSRF-TOKEN", "f15-real-csrf-token")
                        .contentType("application/json")
                        .content("{}"))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(405);
  }
}
