package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * S2-F16 T005: the shared HTTP rules on every reviewed payment operation at once. The operations
 * come from the reviewed contract, so one that is added there is checked here too. What each
 * operation does is tested in the {@code finance.payment} classes.
 */
@SpringBootTest(
    properties = {
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml",
      "dms.docs.public=true",
      "dms.finance.meter-read-api.enabled=true",
      "dms.finance.tariff-read-api.enabled=true",
      "DMS_CORS_ALLOWED_ORIGINS=" + PaymentOpenApiIT.TRUSTED
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class PaymentOpenApiIT {

  static final String TRUSTED = "https://trusted.example.test";
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String CSRF = "f16-contract-csrf";
  private static final String EXCEPTIONS = "/api/finance/receipt-exceptions";
  private static final Instant NOW = Instant.parse("2027-01-10T03:00:00Z");

  /** One operation of the contract, for example {@code POST /api/finance/postings/{id}/correct}. */
  private record Operation(HttpMethod method, String path) {
    boolean writes() {
      return !method.equals(HttpMethod.GET);
    }

    boolean ofStudent() {
      return path.startsWith("/api/me/");
    }

    String url() {
      return path.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
    }
  }

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry properties) {
    properties.add("DB_URL", () -> URL);
    properties.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    properties.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired MutableClock clock;

  private JsonNode contract;
  private List<Operation> operations;
  private TestSessions sessions;

  @BeforeEach
  void setup() throws Exception {
    clock.set(NOW);
    contract =
        json.readTree(
            Files.readString(
                OpenApiContractSupport.repoPath(
                    "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json")));
    operations =
        OpenApiContractSupport.operations(contract).keySet().stream()
            .map(key -> key.split(" ", 2))
            .map(key -> new Operation(HttpMethod.valueOf(key[0]), key[1]))
            .toList();
    assertThat(operations).hasSize(18);
    sessions = new TestSessions(jdbc, signIn, codec);
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void publishesTheReviewedRequestsAndResponsesOfEveryOperation() throws Exception {
    var live = live();
    assertThat(OpenApiContractSupport.operations(live))
        .isEqualTo(OpenApiContractSupport.operations(contract));
    assertThat(OpenApiContractSupport.responseCodes(live))
        .isEqualTo(OpenApiContractSupport.responseCodes(contract));
    assertThat(OpenApiContractSupport.parameters(live))
        .isEqualTo(OpenApiContractSupport.parameters(contract));
    assertThat(OpenApiContractSupport.requestFields(live))
        .isEqualTo(OpenApiContractSupport.requestFields(contract));
    assertThat(OpenApiContractSupport.requestRequiredFields(live))
        .isEqualTo(OpenApiContractSupport.requestRequiredFields(contract));
    assertThat(successData(live)).isEqualTo(successData(contract));
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void refusesEveryOperationWithoutASessionOrForTheWrongRole() throws Exception {
    var student = approvedStudent();
    var finance = sessions.staff("f16-http-finance", RoleCode.FINANCE_STAFF);
    var admin = sessions.staff("f16-http-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    for (var operation : operations) {
      assertRefused(send(operation, null, true), 401, operation);
      assertRefused(
          send(operation, operation.ofStudent() ? finance : student, true), 403, operation);
      assertRefused(send(operation, admin, true), 403, operation);
    }
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  void refusesAnUnapprovedStudentAndADeactivatedAccountOnEveryOperation() throws Exception {
    var unapproved = sessions.student("f16-http-unapproved");
    var student = approvedStudent();
    var finance = sessions.staff("f16-http-former", RoleCode.FINANCE_STAFF);
    var fixtures = new IdentityFixtures(jdbc);
    fixtures.deactivate(student.accountId());
    fixtures.deactivate(finance.accountId());
    for (var operation : operations) {
      if (operation.ofStudent()) assertRefused(send(operation, unapproved, true), 403, operation);
      var former = operation.ofStudent() ? student : finance;
      assertThat(send(operation, former, true).getStatus()).as(operation.toString()).isIn(401, 403);
    }
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void refusesEveryWriteWithoutItsCsrfToken() throws Exception {
    var student = approvedStudent();
    var finance = sessions.staff("f16-http-csrf", RoleCode.FINANCE_STAFF);
    var writes = operations.stream().filter(Operation::writes).toList();
    assertThat(writes).hasSize(8);
    for (var operation : writes) {
      var response = send(operation, operation.ofStudent() ? student : finance, false);
      assertRefused(response, 403, operation);
      assertThat(json.readTree(response.getContentAsString()).at("/error/code").asText())
          .as(operation.toString())
          .isEqualTo("CSRF_INVALID");
    }
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  void answersCrossOriginCallsOnlyForTheAllowedOrigin() throws Exception {
    for (var operation : operations) {
      assertThat(preflight(operation, TRUSTED).getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
          .as(operation.toString())
          .isEqualTo(TRUSTED);
      var foreign = preflight(operation, "https://foreign.example.test");
      assertThat(foreign.getStatus()).as(operation.toString()).isEqualTo(403);
      assertThat(foreign.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
          .as(operation.toString())
          .isNull();
    }
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-195")
  void followsTheSessionCookiesThroughExpiryRefreshAndSignOut() throws Exception {
    String email = IdentityFixtures.email("f16-http-cookie");
    approve(new IdentityFixtures(jdbc).student(email, TestSessions.PASSWORD));
    var login =
        mvc.perform(
                csrf(post("/api/auth/login"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        json.writeValueAsString(
                            Map.of("email", email, "password", TestSessions.PASSWORD))))
            .andReturn()
            .getResponse();
    assertThat(login.getStatus()).isEqualTo(200);
    var access = login.getCookie(AuthCookies.ACCESS);
    assertThat(invoices(access)).isEqualTo(200);

    clock.advance(Duration.ofMinutes(11));
    assertThat(invoices(access)).as("the access cookie has expired").isEqualTo(401);
    var refreshed =
        mvc.perform(csrf(post("/api/auth/refresh")).cookie(login.getCookie("refresh_token")))
            .andReturn()
            .getResponse();
    assertThat(refreshed.getStatus()).isEqualTo(204);
    var renewed = refreshed.getCookie(AuthCookies.ACCESS);
    assertThat(invoices(renewed)).isEqualTo(200);

    assertThat(
            mvc.perform(
                    csrf(post("/api/auth/logout"))
                        .cookie(renewed, refreshed.getCookie("refresh_token")))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(204);
    assertThat(invoices(renewed)).as("signed out").isEqualTo(401);
  }

  @Test
  @Tag("AC-S2-F16-004-02")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  void boundsEveryListAndKeepsTiedRowsInOneOrder() throws Exception {
    var student = approvedStudent();
    var finance = sessions.staff("f16-http-lists", RoleCode.FINANCE_STAFF);
    var lists = new ArrayList<Operation>();
    for (var operation : operations) {
      if (OpenApiContractSupport.queryAndPathParameters(contract)
          .get(operation.method() + " " + operation.path())
          .containsKey("size")) lists.add(operation);
    }
    assertThat(lists).hasSize(4);
    for (var list : lists) {
      var actor = list.ofStudent() ? student : finance;
      for (String query :
          List.of("page=-1", "page=x", "size=0", "size=101", "sort=unknown,asc", "sort=id")) {
        assertRefused(read(list.path() + "?" + query, actor), 400, list);
      }
      assertThat(data(read(list.path() + "?size=100", actor)).path("size").asInt()).isEqualTo(100);
      assertThat(data(read(list.path(), actor)).path("size").asInt()).isEqualTo(20);
    }

    // Three rows opened at the same instant: each page adds one of them, always in the same order.
    var tied = new ArrayList<String>();
    for (int i = 0; i < 3; i++) {
      UUID id = UUID.randomUUID();
      tied.add(id.toString());
      jdbc.update(
          "INSERT INTO finance_receipt_exception (id, kind, reason, bank_extract, opened_by,"
              + " opened_at) VALUES (?, 'UNCLAIMED', 'Tied', ?, ?, ?)",
          id,
          new byte[] {1},
          finance.accountId(),
          Timestamp.from(NOW.plusSeconds(3600)));
    }
    for (String sort : List.of("openedAt,asc", "openedAt,desc")) {
      var whole = pageIds("?size=100&sort=" + sort, finance);
      assertThat(whole).containsAll(tied);
      var walked = new ArrayList<String>();
      for (int page = 0; page < whole.size(); page++) {
        walked.addAll(pageIds("?size=1&page=" + page + "&sort=" + sort, finance));
      }
      assertThat(walked).as(sort).isEqualTo(whole);
    }
  }

  @Test
  @Tag("AC-S2-F16-004-02")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  void replaysARegisteredExceptionAndRefusesItsRequestIdForAnother() throws Exception {
    var finance = sessions.staff("f16-http-replay", RoleCode.FINANCE_STAFF);
    String requestId = UUID.randomUUID().toString();
    byte[] extract = pdf();
    long before = jdbc.queryForObject("SELECT count(*) FROM finance_receipt_exception", Long.class);

    var first = data(register(finance, requestId, "Unidentified transfer", extract));
    var replayed = data(register(finance, requestId, "Unidentified transfer", extract));
    var changed = register(finance, requestId, "Another transfer", extract);

    assertThat(replayed).isEqualTo(first);
    assertThat(changed.getStatus()).isEqualTo(409);
    assertThat(json.readTree(changed.getContentAsString()).at("/error/code").asText())
        .isEqualTo("IDEMPOTENCY_CONFLICT");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM finance_receipt_exception", Long.class))
        .isEqualTo(before + 1);
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void leavesTheStaffFinanceEndpointsAsTheyWere() throws Exception {
    var staffContract =
        json.readTree(
            Files.readString(
                OpenApiContractSupport.repoPath(
                    "specs", "015-s2-metering-billing", "contracts", "openapi.proposed.json")));
    assertThat(names(staffContract, "paths")).doesNotContainAnyElementsOf(names(contract, "paths"));

    var student = approvedStudent();
    var finance = sessions.staff("f16-http-staff", RoleCode.FINANCE_STAFF);
    for (String path : List.of("/api/finance/meters", "/api/finance/utility-tariffs")) {
      assertThat(read(path, finance).getStatus()).as(path).isEqualTo(200);
      assertThat(read(path, student).getStatus()).as(path).isEqualTo(403);
      assertThat(read(path, null).getStatus()).as(path).isEqualTo(401);
    }
  }

  // --- The contract ----------------------------------------------------------------------------

  private JsonNode live() throws Exception {
    return OpenApiContractSupport.retainPaths(
        OpenApiContractSupport.fetchApiDocs(mvc, json), names(contract, "paths")::contains);
  }

  private static Set<String> names(JsonNode document, String field) {
    return Set.copyOf(document.path(field).propertyNames());
  }

  /**
   * For each operation that answers JSON: the fields of its data and those always present, then the
   * same for one row where the data is a list or a page.
   */
  private static Map<String, List<Set<String>>> successData(JsonNode document) {
    var result = new TreeMap<String, List<Set<String>>>();
    for (String key : OpenApiContractSupport.operations(document).keySet()) {
      var schema = OpenApiContractSupport.responseDataSchema(document, key, "200");
      if (schema.isMissingNode()) continue;
      var rows = schema.has("items") ? schema.path("items") : schema.at("/properties/items/items");
      result.put(
          key,
          List.of(
              OpenApiContractSupport.schemaProperties(document, schema),
              OpenApiContractSupport.requiredProperties(document, schema),
              OpenApiContractSupport.schemaProperties(document, rows),
              OpenApiContractSupport.requiredProperties(document, rows)));
    }
    return result;
  }

  // --- Requests --------------------------------------------------------------------------------

  /** A well-formed request to records that do not exist, so that only the caller is refused. */
  private MockHttpServletResponse send(
      Operation operation, TestSessions.Session actor, boolean withCsrf) throws Exception {
    AbstractMockHttpServletRequestBuilder<?> request;
    String id = UUID.randomUUID().toString();
    switch (operation.path()) {
      case "/api/me/invoices/{id}/payment-claims" ->
          request =
              multipart(operation.url())
                  .part(
                      file("evidence", "proof.pdf"),
                      text("requestId", id),
                      text("reportedDate", "2027-01-09"),
                      text("reportedAmountVnd", "40"),
                      text("reportedReference", "Synthetic transfer"));
      case "/api/finance/payment-claims/{id}/confirm" ->
          request =
              multipart(operation.url())
                  .part(
                      file("bankExtract", "extract.pdf"),
                      text("requestId", id),
                      text("receivingAccountId", UUID.randomUUID().toString()),
                      text("canonicalBankId", "FT-CONTRACT"),
                      text("receivedDate", "2027-01-09"),
                      text("creditedCurrency", "VND"),
                      text("creditedAmountVnd", "40"));
      case "/api/finance/receiving-instructions/{versionId}/qr" ->
          request =
              multipart(HttpMethod.PUT, operation.url())
                  .part(file("qr", "qr.png"), text("requestId", id));
      default -> {
        if (operation.writes() && operation.path().equals(EXCEPTIONS)) {
          request = exception(id, "Unidentified transfer", pdf());
        } else {
          request = request(operation.method(), operation.url());
          if (operation.writes()) {
            request.contentType(MediaType.APPLICATION_JSON).content(body(operation, id));
          }
        }
      }
    }
    if (withCsrf) csrf(request);
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private String body(Operation operation, String requestId) {
    var body = json.createObjectNode().put("requestId", requestId);
    if (operation.path().endsWith("/reject") || operation.path().endsWith("/correct")) {
      body.put("reason", "Synthetic reason");
    } else if (operation.path().equals("/api/finance/receiving-instructions")) {
      body.put("bank", "MB Bank")
          .put("beneficiary", "Synthetic dormitory")
          .put("accountNumber", "0001")
          .put("effectiveFrom", NOW.plusSeconds(60).toString())
          .put("reason", "Synthetic reason")
          .putNull("expectedCurrentVersionId");
    }
    return body.toString();
  }

  private MockHttpServletResponse register(
      TestSessions.Session actor, String requestId, String reason, byte[] extract)
      throws Exception {
    return mvc.perform(csrf(exception(requestId, reason, extract)).cookie(actor.cookie()))
        .andReturn()
        .getResponse();
  }

  private static AbstractMockHttpServletRequestBuilder<?> exception(
      String requestId, String reason, byte[] extract) {
    return multipart(EXCEPTIONS)
        .part(
            file("bankExtract", "extract.pdf", extract),
            text("requestId", requestId),
            text("kind", "UNCLAIMED"),
            text("reason", reason));
  }

  private MockHttpServletResponse preflight(Operation operation, String origin) throws Exception {
    return mvc.perform(
            options(operation.url())
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, operation.method().name())
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "X-XSRF-TOKEN"))
        .andReturn()
        .getResponse();
  }

  private MockHttpServletResponse read(String url, TestSessions.Session actor) throws Exception {
    var request = get(url);
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private int invoices(Cookie access) throws Exception {
    return mvc.perform(get("/api/me/invoices").cookie(access))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private static <B extends AbstractMockHttpServletRequestBuilder<?>> B csrf(B request) {
    request.cookie(new Cookie("XSRF-TOKEN", CSRF)).header("X-XSRF-TOKEN", CSRF);
    return request;
  }

  // --- Answers ---------------------------------------------------------------------------------

  private void assertRefused(MockHttpServletResponse response, int status, Operation operation)
      throws Exception {
    assertThat(response.getStatus()).as(operation.toString()).isEqualTo(status);
    var body = json.readTree(response.getContentAsString());
    assertThat(body.path("success").asBoolean(true)).as(operation.toString()).isFalse();
    assertThat(body.path("data").isNull()).as(operation.toString()).isTrue();
    assertThat(body.at("/error/code").asText()).as(operation.toString()).isNotBlank();
  }

  private JsonNode data(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return json.readTree(response.getContentAsString()).path("data");
  }

  private List<String> pageIds(String query, TestSessions.Session actor) throws Exception {
    var ids = new ArrayList<String>();
    data(read(EXCEPTIONS + query, actor))
        .path("items")
        .forEach(item -> ids.add(item.path("id").asText()));
    return ids;
  }

  // --- Records ---------------------------------------------------------------------------------

  private TestSessions.Session approvedStudent() {
    var student = sessions.student("f16-http-student");
    approve(student.accountId());
    return student;
  }

  private void approve(UUID account) {
    UUID reviewer = sessions.staff("f16-http-reviewer", RoleCode.ACCOMMODATION_STAFF).accountId();
    jdbc.update(
        """
        INSERT INTO student(account_id,student_id,full_name,profile_status,enrollment_status,
          submitted_at,reviewed_at,reviewed_by,reviewed_by_role,created_at,updated_at)
        VALUES (?,?,'Synthetic owner','APPROVED','STUDYING',now(),now(),?,
          'ACCOMMODATION_STAFF',now(),now())
        """,
        account,
        account.toString().substring(0, 20),
        reviewer);
  }

  private static MockPart file(String name, String filename) {
    return file(name, filename, new byte[] {1});
  }

  private static MockPart file(String name, String filename, byte[] content) {
    var part = new MockPart(name, filename, content);
    part.getHeaders()
        .setContentType(
            filename.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.APPLICATION_PDF);
    return part;
  }

  private static MockPart text(String name, String value) {
    return new MockPart(name, value.getBytes(StandardCharsets.UTF_8));
  }

  private static byte[] pdf() throws Exception {
    try (var document = new PDDocument();
        var output = new ByteArrayOutputStream()) {
      document.addPage(new PDPage());
      document.save(output);
      return output.toByteArray();
    }
  }
}
