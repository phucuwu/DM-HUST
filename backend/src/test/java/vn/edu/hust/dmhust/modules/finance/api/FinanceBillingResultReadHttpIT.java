package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.sql.Timestamp;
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
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/**
 * Synthetic persisted Finance records exercise reads, not actual source calculation or issuance.
 */
@SpringBootTest(
    properties = {
      "dms.finance.result-read-api.enabled=true",
      // Off here: this class checks that the reads do not publish the write.
      "dms.finance.result-reopen-api.enabled=false",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceBillingResultReadHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/billing-results/";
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
  private TestSessions sessions;
  private TestSessions.Session finance;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-result-reader", RoleCode.FINANCE_STAFF);
  }

  private UUID result(String state, String coverage, int revisions, boolean invoice) {
    var student = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic read','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    var id = UUID.randomUUID();
    var current = UUID.randomUUID();
    tx.executeWithoutResult(status -> {
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,?,?,?)",
          id,
          student,
          LocalDate.of(2026, 11, 1),
          revisions,
          state,
          current);
      for (int i = 1; i <= revisions; i++)
        jdbc.update(
            "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,?,?,'{}',?::jsonb,?,?)",
            i == revisions ? current : UUID.randomUUID(),
            id,
            i,
            i == revisions ? state : "PREVIEW",
            coverage,
            Timestamp.from(AT.plusSeconds(i)),
            finance.accountId());
      if (invoice)
        jdbc.update(
            "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,1,?,1)",
            UUID.randomUUID(),
            id,
            id.toString(),
            Timestamp.from(AT.plusSeconds(revisions + 1)),
            LocalDate.of(2026, 12, 31),
            current);
    });
    return id;
  }

  private MockHttpServletResponse read(String path, TestSessions.Session actor) throws Exception {
    var request = get(path);
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private JsonNode data(String path) throws Exception {
    var response = read(path, finance);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return json.readTree(response.getContentAsString()).get("data");
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void storedPreviewNoChargeAndIssuedHaveExactFieldsWithoutInventedCompleteness() throws Exception {
    for (var state : List.of("PREVIEW", "NO_CHARGE", "ISSUED")) {
      var id =
          result(
              state,
              "{\"complete\":" + (!state.equals("PREVIEW")) + "}",
              1,
              state.equals("ISSUED"));
      var data = data(PATH + id);
      assertThat(new HashSet<>(data.propertyNames()))
          .containsExactlyInAnyOrder(
              "id",
              "studentAccountId",
              "billingMonth",
              "revision",
              "state",
              "invoiceId",
              "complete",
              "historyCount");
      assertThat(data.get("state").asText()).isEqualTo(state);
      assertThat(data.get("complete").asBoolean()).isEqualTo(!state.equals("PREVIEW"));
      assertThat(data.get("invoiceId").isNull()).isEqualTo(!state.equals("ISSUED"));
      assertThat(data.get("revision").asText()).isEqualTo("1");
      assertThat(data.get("billingMonth").asText()).isEqualTo("2026-11-01");
    }
    assertThat(read(PATH + UUID.randomUUID(), finance).getStatus()).isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void immutableHistoryHasStablePagesNullOriginsAndDeepPageTotals() throws Exception {
    var id = result("NO_CHARGE", "{\"complete\":true}", 3, false);
    var first = data(PATH + id + "/history?size=2");
    assertThat(first.get("totalElements").asInt()).isEqualTo(3);
    assertThat(first.get("totalPages").asInt()).isEqualTo(2);
    var rows = first.get("items");
    assertThat(rows.size()).isEqualTo(2);
    assertThat(rows.get(0).get("revision").asText()).isEqualTo("1");
    assertThat(rows.get(1).get("revision").asText()).isEqualTo("2");
    assertThat(rows.get(0).get("sourceCorrectionId").isNull()).isTrue();
    assertThat(rows.get(0).get("resultId").asText()).isEqualTo(id.toString());
    var last = data(PATH + id + "/history?page=1&size=2");
    assertThat(last.get("items").get(0).get("state").asText()).isEqualTo("NO_CHARGE");
    var deep = data(PATH + id + "/history?page=2147483647&size=100");
    assertThat(deep.get("items").isEmpty()).isTrue();
    assertThat(deep.get("totalElements").asInt()).isEqualTo(3);
    assertThat(read(PATH + UUID.randomUUID() + "/history", finance).getStatus()).isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void cookieAndCurrentFinanceOperationPrecedeMalformedScopeAndPagination() throws Exception {
    assertThat(read(PATH + "bad", null).getStatus()).isEqualTo(401);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var denied = sessions.staff("f15-result-denied", role);
      assertThat(read(PATH + "bad", denied).getStatus()).isEqualTo(403);
      assertThat(read(PATH + "bad/history?page=bad", denied).getStatus()).isEqualTo(403);
    }
    assertThat(read(PATH + "bad", finance).getStatus()).isEqualTo(400);
    for (var query : List.of("page=-1", "size=0", "size=101", "page=2147483648", "page=abc"))
      assertThat(read(PATH + UUID.randomUUID() + "/history?" + query, finance).getStatus())
          .isEqualTo(400);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(read(PATH + "bad", finance).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void missingCompletenessOrInvoiceFailsSecurelyAndOpenApiContainsOnlyTheOfferedGets()
      throws Exception {
    var missing = result("PREVIEW", "{}", 1, false);
    var invalid = result("ISSUED", "{\"complete\":true}", 1, false);
    for (var id : List.of(missing, invalid)) {
      var response = read(PATH + id, finance);
      assertThat(response.getStatus()).isEqualTo(500);
      assertThat(response.getContentAsString()).doesNotContain("source_coverage_json", "SELECT ");
    }
    var response = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    var paths = json.readTree(response.getContentAsString()).get("paths");
    for (var suffix : List.of("{resultId}", "{resultId}/history")) {
      var path = paths.get(PATH + suffix);
      assertThat(path.has("get")).isTrue();
      assertThat(path.has("post")).isFalse();
    }
    assertThat(paths.has(PATH + "{resultId}/reopen")).isFalse();
  }
}
