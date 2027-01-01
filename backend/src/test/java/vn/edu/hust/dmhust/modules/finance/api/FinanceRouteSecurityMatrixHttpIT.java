package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/**
 * Route-by-route security matrix over every Finance route merged on main, with every Finance opt-in
 * property enabled together. Real cookie sessions, real Identity role/status rows, real CSRF
 * double-submit and real PostgreSQL. It proves only the authorization/session/CSRF subset of
 * US-S2-F15-001; whole-workflow acceptance (prepare/issue/adjust/correct routes) is still missing.
 */
@SpringBootTest(
    properties = {
      "dms.finance.reference-api.enabled=true",
      "dms.finance.adjustment-read-api.enabled=true",
      "dms.finance.result-read-api.enabled=true",
      "dms.finance.evidence-api.enabled=true",
      "dms.finance.assignment-api.enabled=true",
      "dms.finance.meter-read-api.enabled=true",
      "dms.finance.import-read-api.enabled=true",
      "dms.finance.meter-replacement-api.enabled=true",
      "dms.finance.reading-read-api.enabled=true",
      "dms.finance.tariff-read-api.enabled=true",
      "dms.finance.billing-batch-api.enabled=true",
      "dms.finance.reading-correction-api.enabled=true",
      "dms.finance.adjustment-write-api.enabled=true",
      "dms.finance.result-reopen-api.enabled=true",
      "dms.cors.allowed-origins=http://localhost:5173",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceRouteSecurityMatrixHttpIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String BAD = "not-a-uuid";
  private static final String CSRF = "f15-matrix-csrf-token";
  private static final String BAD_QUERY = "?page=-1&size=0&sort=private&asOf=bad";

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  /** One Finance route merged on main, addressed with malformed identifiers and inputs. */
  private record Route(HttpMethod method, String path, String contentType) {
    boolean unsafe() {
      return method == HttpMethod.POST;
    }

    @Override
    public String toString() {
      return method + " " + path;
    }
  }

  private static Route get(String path) {
    return new Route(HttpMethod.GET, path, null);
  }

  private static Route post(String path) {
    return new Route(HttpMethod.POST, path, "application/json");
  }

  /** All 34 Finance routes present on main (18 GET, 16 POST). */
  private static final List<Route> ROUTES =
      List.of(
          get("/api/finance/billing-batches/" + BAD + BAD_QUERY),
          get("/api/finance/billing-results/" + BAD + BAD_QUERY),
          get("/api/finance/billing-results/" + BAD + "/history" + BAD_QUERY),
          get("/api/finance/evidence/" + BAD),
          get("/api/finance/evidence/" + BAD + "/content"),
          get("/api/finance/invoices" + BAD_QUERY),
          get("/api/finance/invoices/" + BAD + BAD_QUERY),
          get("/api/finance/invoices/" + BAD + "/adjustments" + BAD_QUERY),
          get("/api/finance/meters" + BAD_QUERY),
          get("/api/finance/meters/" + BAD + BAD_QUERY),
          get("/api/finance/meters/" + BAD + "/assignments" + BAD_QUERY),
          get("/api/finance/meter-imports/" + BAD + BAD_QUERY),
          get("/api/finance/meter-imports/" + BAD + "/rows" + BAD_QUERY),
          get("/api/finance/readings" + BAD_QUERY),
          get("/api/finance/readings/" + BAD + "/history" + BAD_QUERY),
          get("/api/finance/utility-tariffs" + BAD_QUERY),
          get("/api/finance/utility-tariffs/" + BAD + BAD_QUERY),
          get("/api/finance/utility-tariffs/" + BAD + "/history" + BAD_QUERY),
          post("/api/finance/billing-batches"),
          post("/api/finance/billing-batches/" + BAD + "/issue"),
          post("/api/finance/balance-references"),
          new Route(HttpMethod.POST, "/api/finance/evidence?kind=BAD&requestId=bad", "text/plain"),
          post("/api/finance/meter-imports"),
          post("/api/finance/meter-imports/" + BAD + "/accept"),
          post("/api/finance/meter-imports/" + BAD + "/resubmissions"),
          post("/api/finance/meters"),
          post("/api/finance/meters/" + BAD + "/assignments"),
          post("/api/finance/meter-replacements"),
          post("/api/finance/utility-tariffs"),
          post("/api/finance/utility-tariffs/" + BAD + "/amendments"),
          post("/api/finance/readings/" + BAD + "/corrections"),
          post("/api/finance/invoices/" + BAD + "/adjustments"),
          post("/api/finance/billing-results/" + BAD + "/reopen"),
          post("/api/finance/billing-results/" + BAD + "/residency-corrections"));

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  private TestSessions sessions;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
  }

  /** A malformed body larger than every Finance JSON/upload limit. */
  private static byte[] largeMalformedBody() {
    var bytes = new byte[2 * 1024 * 1024 + 1];
    Arrays.fill(bytes, (byte) '{');
    return bytes;
  }

  private MvcResult send(Route route, TestSessions.Session actor, String csrf, byte[] body)
      throws Exception {
    return send(route, actor == null ? null : actor.cookie(), csrf, body, null);
  }

  private MvcResult send(Route route, Cookie access, String csrf, byte[] body, String origin)
      throws Exception {
    var builder = request(route.method(), route.path());
    if (access != null) builder.cookie(access);
    if (origin != null) builder.header("Origin", origin);
    if (route.unsafe()) {
      builder.contentType(route.contentType()).content(body);
      if (csrf != null) builder.cookie(new Cookie("XSRF-TOKEN", CSRF)).header("X-XSRF-TOKEN", csrf);
    }
    return mvc.perform(builder).andReturn();
  }

  /** Bytes the server left unread in the request body; all of them means no body read. */
  private static int unread(MvcResult result) throws Exception {
    return result.getRequest().getInputStream().available();
  }

  private Map<String, Long> financeRowCounts() {
    var counts = new TreeMap<String, Long>();
    for (var table :
        jdbc.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema=current_schema() AND table_type='BASE TABLE' AND table_name LIKE 'finance\\_%'",
            String.class))
      counts.put(table, jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class));
    assertThat(counts).containsKeys("finance_request", "finance_meter", "finance_evidence");
    return counts;
  }

  private static void assertSafeDenial(MvcResult result, int status, Route route) throws Exception {
    var response = result.getResponse();
    assertThat(response.getStatus())
        .as(route + " -> " + response.getContentAsString())
        .isEqualTo(status);
    assertThat(response.getContentAsString(StandardCharsets.UTF_8))
        .as(route.toString())
        .doesNotContain(BAD, "finance_", "Exception", "FINANCE_STAFF", "SQL");
  }

  @Test
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void everyUnrelatedRoleIsDeniedOnEveryFinanceRouteBeforeParsingLookupOrBodyRead()
      throws Exception {
    var unrelated = new LinkedHashMap<String, TestSessions.Session>();
    unrelated.put("STUDENT", sessions.student("f15-matrix-student"));
    for (var role :
        List.of(
            RoleCode.HOUSING_MANAGER,
            RoleCode.ACCOMMODATION_STAFF,
            RoleCode.MAINTENANCE_STAFF,
            RoleCode.SYSTEM_ADMINISTRATOR))
      unrelated.put(role.name(), sessions.staff("f15-matrix-" + role.name().toLowerCase(), role));
    // Every unrelated staff role at once still has no Finance permission in the union.
    unrelated.put(
        "ALL_NON_FINANCE_STAFF_ROLES",
        sessions.staff(
            "f15-matrix-union",
            RoleCode.HOUSING_MANAGER,
            RoleCode.ACCOMMODATION_STAFF,
            RoleCode.MAINTENANCE_STAFF,
            RoleCode.SYSTEM_ADMINISTRATOR));
    var before = financeRowCounts();
    var body = largeMalformedBody();
    for (var actor : unrelated.entrySet())
      for (var route : ROUTES) {
        var result = send(route, actor.getValue(), CSRF, body);
        assertSafeDenial(
            result, 403, new Route(route.method(), actor.getKey() + " " + route.path(), null));
        if (route.unsafe())
          assertThat(unread(result)).as(actor.getKey() + " " + route).isEqualTo(body.length);
      }
    assertThat(financeRowCounts()).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-001-05")
  void anonymousBearerRevokedSessionCsrfAndUntrustedOriginKeepExistingDenialsOnEveryRoute()
      throws Exception {
    var finance = sessions.staff("f15-matrix-auth", RoleCode.FINANCE_STAFF);
    var before = financeRowCounts();
    var body = largeMalformedBody();
    for (var route : ROUTES) {
      var anonymous = send(route, (TestSessions.Session) null, CSRF, body);
      assertSafeDenial(anonymous, 401, route);
      if (route.unsafe()) assertThat(unread(anonymous)).as(route.toString()).isEqualTo(body.length);
      // No alternative credential transport: the same access token as a bearer header is ignored.
      var builder = request(route.method(), route.path());
      builder.header("Authorization", "Bearer " + finance.cookie().getValue());
      if (route.unsafe())
        builder
            .contentType(route.contentType())
            .content(body)
            .cookie(new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
      assertSafeDenial(mvc.perform(builder).andReturn(), 401, route);
      assertSafeDenial(
          send(route, finance.cookie(), CSRF, body, "https://untrusted.example.test"), 403, route);
      if (route.unsafe()) {
        for (var csrf : Arrays.asList(null, "", "mismatched-" + CSRF)) {
          var result = send(route, finance, csrf, body);
          assertSafeDenial(result, 403, route);
          assertThat(unread(result)).as(route + " csrf=" + csrf).isEqualTo(body.length);
        }
      }
    }
    jdbc.update(
        "UPDATE dms_session SET revoked_at=now(),revocation_reason='LOGOUT' WHERE id=?",
        finance.sessionId());
    for (var route : ROUTES) {
      var revoked = send(route, finance, CSRF, body);
      assertSafeDenial(revoked, 401, route);
      if (route.unsafe()) assertThat(unread(revoked)).as(route.toString()).isEqualTo(body.length);
    }
    assertThat(financeRowCounts()).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-02")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-49")
  void oneUnassignedFinanceActorAndRoleUnionsPassAuthorizationUntilRoleOrAccountIsRevoked()
      throws Exception {
    var single = sessions.staff("f15-matrix-finance", RoleCode.FINANCE_STAFF);
    var withAccommodation =
        sessions.staff(
            "f15-matrix-finance-accommodation",
            RoleCode.FINANCE_STAFF,
            RoleCode.ACCOMMODATION_STAFF);
    var withAdministrator =
        sessions.staff(
            "f15-matrix-finance-admin", RoleCode.FINANCE_STAFF, RoleCode.SYSTEM_ADMINISTRATOR);
    // None of them has any staff building assignment: Finance authority is not building-scoped.
    for (var actor : List.of(single, withAccommodation, withAdministrator))
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM staff_building_assignment WHERE account_id=?",
                  Long.class,
                  actor.accountId()))
          .isZero();
    var before = financeRowCounts();
    var malformed = "{broken".getBytes(StandardCharsets.UTF_8);
    for (var actor : List.of(single, withAccommodation, withAdministrator))
      for (var route : ROUTES) {
        var response = send(route, actor, CSRF, malformed).getResponse();
        // Authorization passed; the malformed identifier, query or body is then a safe 400.
        assertThat(response.getStatus())
            .as(route + " -> " + response.getContentAsString())
            .isEqualTo(400);
        assertThat(response.getContentAsString()).doesNotContain("finance_", "Exception", "SQL");
      }
    // A single actor needs no second approver to reach any Finance route.
    var collections =
        List.of(
            "/api/finance/invoices",
            "/api/finance/meters",
            "/api/finance/readings",
            "/api/finance/utility-tariffs");
    for (var path : collections) {
      var response = send(get(path), single, null, null).getResponse();
      assertThat(response.getStatus())
          .as(path + " -> " + response.getContentAsString())
          .isEqualTo(200);
    }
    // Malformed requests reserve nothing; the invoice collection read may retain a reference.
    var after = financeRowCounts();
    after
        .keySet()
        .removeIf(t -> t.startsWith("finance_financial_reference") || t.equals("finance_request"));
    var expected = new TreeMap<>(before);
    expected
        .keySet()
        .removeIf(t -> t.startsWith("finance_financial_reference") || t.equals("finance_request"));
    assertThat(after).isEqualTo(expected);
    // Revocation of the Finance role, then deactivation, takes effect on the next request.
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        withAccommodation.accountId());
    jdbc.update(
        "UPDATE user_account SET is_active=false,deactivated_at=now() WHERE id=?",
        withAdministrator.accountId());
    var revokedBefore = financeRowCounts();
    var body = largeMalformedBody();
    for (var route : ROUTES) {
      var revoked = send(route, withAccommodation, CSRF, body);
      assertSafeDenial(revoked, 403, route);
      if (route.unsafe()) assertThat(unread(revoked)).as(route.toString()).isEqualTo(body.length);
      var inactive = send(route, withAdministrator, CSRF, body).getResponse();
      assertThat(inactive.getStatus()).as("inactive " + route).isEqualTo(401);
    }
    assertThat(financeRowCounts()).isEqualTo(revokedBefore);
  }
}
