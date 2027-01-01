package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.time.Instant;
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
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadFinancialReferenceHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

@SpringBootTest(
    properties = {
      "dms.finance.reference-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceBalanceReferenceHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/balance-references";
  private static final String AT = "2026-12-01T00:00:00Z";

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
  @Autowired ReadFinancialReferenceHandler resolver;
  @Autowired org.springframework.transaction.support.TransactionTemplate transaction;

  @Autowired
  vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository publication;

  @Autowired
  vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReferenceReadRepository
      references;

  private TestSessions sessions;
  private TestSessions.Session finance;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-reference", RoleCode.FINANCE_STAFF);
  }

  private String body(UUID request, String time) throws Exception {
    return json.writeValueAsString(Map.of("requestId", request, "asOf", time));
  }

  private MockHttpServletResponse postBody(String value, TestSessions.Session actor, boolean csrf)
      throws Exception {
    var request = post(PATH).contentType("application/json").content(value);
    if (actor != null) request.cookie(actor.cookie());
    if (csrf)
      request.cookie(new Cookie("XSRF-TOKEN", "reference")).header("X-XSRF-TOKEN", "reference");
    return mvc.perform(request).andReturn().getResponse();
  }

  private JsonNode created(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    return json.readTree(response.getContentAsString()).get("data");
  }

  private long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void capturesRealCutExactlyAndReplaysWithoutRecapturingOrLeakingContext() throws Exception {
    var request = UUID.randomUUID();
    long before = count("finance_financial_reference");
    var first = created(postBody(body(request, AT), finance, true));
    assertThat(new HashSet<>(first.propertyNames()))
        .containsExactlyInAnyOrder("referenceId", "asOf", "ledgerRevision");
    assertThat(first.get("asOf").asText()).isEqualTo(AT);
    var cut =
        jdbc.queryForObject(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class);
    assertThat(first.get("ledgerRevision").asText()).isEqualTo(Long.toString(cut));
    assertThat(created(postBody(body(request, "2026-12-01T07:00:00+07:00"), finance, true)))
        .isEqualTo(first);
    assertThat(count("finance_financial_reference")).isEqualTo(before + 1);
    var id = UUID.fromString(first.get("referenceId").asText());
    var scope =
        jdbc.queryForObject(
            "SELECT authorized_context_hash FROM finance_financial_reference WHERE id=?",
            String.class,
            id);
    assertThat(references.find(id, scope)).isPresent();
    assertThat(references.find(id, "b".repeat(64))).isEmpty();
    transaction.executeWithoutResult(status ->
        publication.publish(
            List.of(),
            List.of(
                new vn.edu.hust.dmhust.modules.finance.domain.repository.write
                    .PublicationWriteRepository.Outcome(
                    UUID.randomUUID(),
                    id,
                    "1",
                    finance.accountId(),
                    null,
                    "FINANCE",
                    "SYNTHETIC_TEST",
                    vn.edu.hust.dmhust.modules.finance.domain.repository.write
                        .PublicationWriteRepository.Stream.INTERNAL,
                    null,
                    "FINANCIAL_REFERENCE",
                    id.toString())),
            Instant.now()));
    assertThat(created(postBody(body(request, AT), finance, true))).isEqualTo(first);

    assertThat(postBody(body(request, "2026-11-01T00:00:00Z"), finance, true).getStatus())
        .isEqualTo(409);
    var next = created(postBody(body(UUID.randomUUID(), AT), finance, true));
    assertThat(next.get("referenceId").asText()).isNotEqualTo(first.get("referenceId").asText());
    assertThat(next.get("ledgerRevision").asText()).isEqualTo(Long.toString(cut + 1));
    assertThat(count("finance_ledger_event")).isZero();
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-008-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void cookieCsrfFreshFinanceAndStrictTimeInputPrecedeAnyReferenceWrite() throws Exception {
    assertThat(postBody("bad", null, true).getStatus()).isEqualTo(401);
    assertThat(postBody("bad", finance, false).getStatus()).isEqualTo(403);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF))
      assertThat(postBody("bad", sessions.staff("f15-reference-denied", role), true).getStatus())
          .isEqualTo(403);
    long refs = count("finance_financial_reference"), requests = count("finance_request");
    for (var time :
        List.of(
            "2099-01-01T00:00:00Z",
            "2026-12-01T00:00:00.0000001Z",
            "2026-12-01T00:00:00",
            "not-a-date"))
      assertThat(postBody(body(UUID.randomUUID(), time), finance, true).getStatus()).isEqualTo(400);
    for (var text :
        List.of(
            "{}",
            "bad",
            "{\"requestId\":1,\"asOf\":0}",
            "{\"requestId\":\"bad\",\"requestId\":\"bad\"}"))
      assertThat(postBody(text, finance, true).getStatus()).isEqualTo(400);
    assertThat(count("finance_financial_reference")).isEqualTo(refs);
    assertThat(count("finance_request")).isEqualTo(requests);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(postBody("bad", finance, true).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void concurrentOriginalRequestsRetainOneCutAndOneRequest() throws Exception {
    String payload = body(UUID.randomUUID(), AT);
    long refs = count("finance_financial_reference"), requests = count("finance_request");
    var start = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Callable<MockHttpServletResponse> call =
          () -> {
            start.await();
            return postBody(payload, finance, true);
          };
      var a = pool.submit(call);
      var b = pool.submit(call);
      start.countDown();
      assertThat(created(a.get(30, TimeUnit.SECONDS)))
          .isEqualTo(created(b.get(30, TimeUnit.SECONDS)));
    }
    assertThat(count("finance_financial_reference")).isEqualTo(refs + 1);
    assertThat(count("finance_request")).isEqualTo(requests + 1);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void actualStorageFailureRollsBackRequestAndReferenceAndAllowsSafeRetry() throws Exception {
    String payload = body(UUID.randomUUID(), AT);
    long refs = count("finance_financial_reference"), requests = count("finance_request");
    jdbc.execute(
        "CREATE FUNCTION f15_fail_reference() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''synthetic reference failure''; END'");
    jdbc.execute(
        "CREATE TRIGGER f15_fail_reference BEFORE INSERT ON finance_financial_reference FOR EACH ROW EXECUTE FUNCTION f15_fail_reference()");
    try {
      var response = postBody(payload, finance, true);
      assertThat(response.getStatus()).isEqualTo(500);
      assertThat(response.getContentAsString())
          .doesNotContain("synthetic reference failure", "INSERT INTO");
      assertThat(count("finance_financial_reference")).isEqualTo(refs);
      assertThat(count("finance_request")).isEqualTo(requests);
    } finally {
      jdbc.execute("DROP TRIGGER f15_fail_reference ON finance_financial_reference");
      jdbc.execute("DROP FUNCTION f15_fail_reference()");
    }
    created(postBody(payload, finance, true));
    assertThat(count("finance_financial_reference")).isEqualTo(refs + 1);
    assertThat(count("finance_request")).isEqualTo(requests + 1);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void unavailableRealCutProducerFailsInsteadOfCreatingAZeroReference() throws Exception {
    var cut =
        jdbc.queryForObject(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class);
    var notice =
        jdbc.queryForObject(
            "SELECT last_notice_position FROM finance_publication_fence WHERE id=1", Long.class);
    var readiness =
        jdbc.queryForObject(
            "SELECT last_readiness_position FROM finance_publication_fence WHERE id=1", Long.class);
    var postedAt =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1",
            java.sql.Timestamp.class);
    long refs = count("finance_financial_reference"), requests = count("finance_request");
    var payload = body(UUID.randomUUID(), AT);
    jdbc.update("DELETE FROM finance_publication_fence WHERE id=1");
    try {
      assertThat(postBody(payload, finance, true).getStatus()).isEqualTo(500);
      assertThat(count("finance_financial_reference")).isEqualTo(refs);
      assertThat(count("finance_request")).isEqualTo(requests);
    } finally {
      jdbc.update(
          "INSERT INTO finance_publication_fence(id,ledger_revision,last_notice_position,last_readiness_position,last_posted_at) VALUES (1,?,?,?,?)",
          cut,
          notice,
          readiness,
          postedAt);
    }
    created(postBody(payload, finance, true));
    assertThat(count("finance_financial_reference")).isEqualTo(refs + 1);
    assertThat(count("finance_request")).isEqualTo(requests + 1);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void runtimeOpenApiDescribesOnlyTheOfferedCreateContract() throws Exception {
    var response = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    var doc = json.readTree(response.getContentAsString());
    var path = doc.get("paths").get(PATH);
    assertThat(path.has("post")).isTrue();
    assertThat(path.has("get")).isFalse();
    assertThat(path.get("post").get("responses").has("201")).isTrue();
    var schema = doc.get("components").get("schemas").get("FinanceFinancialReferenceCreate");
    assertThat(schema.get("required").size()).isEqualTo(2);
    assertThat(schema.get("additionalProperties").asBoolean()).isFalse();
  }
}
