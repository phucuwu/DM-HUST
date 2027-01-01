package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.math.*;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageAdjustmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PostedBalanceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/**
 * Real cookie reads over controlled persisted/posted C fixtures, not residency recomputation or
 * write HTTP.
 */
@SpringBootTest(
    properties = {
      "dms.finance.reference-api.enabled=true",
      "dms.finance.adjustment-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceInvoiceReadHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/invoices/",
      COLLECTION = "/api/finance/invoices";
  private static final LocalDate MONTH = LocalDate.of(2026, 12, 1);

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired NamedParameterJdbcOperations named;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired MutableClock clock;
  @Autowired PlatformTransactionManager manager;
  @Autowired TransactionTemplate tx;
  @Autowired FinanceBillingGuard guards;
  @Autowired BillingIssueWriteRepository issues;
  @Autowired PublicationWriteRepository publication;
  @Autowired RequestWriteRepository requests;
  @Autowired EvidenceWriteRepository evidence;
  @Autowired SourceCorrectionWriteRepository origins;
  @Autowired PostedBalanceReadRepository balances;
  @Autowired AdjustmentWriteRepository adjustments;
  private TestSessions sessions;
  private TestSessions.Session finance;
  private Instant base;
  private UUID invoice, student;

  @BeforeEach
  void setup() throws Exception {
    var previous =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1", Timestamp.class);
    base =
        previous == null
            ? Instant.parse("2027-01-01T00:00:00Z")
            : previous.toInstant().plusSeconds(1000);
    clock.set(base.plusSeconds(60));
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-adjust-read", RoleCode.FINANCE_STAFF);
    student = UUID.randomUUID();
    invoice = UUID.randomUUID();
    var result = UUID.randomUUID();
    var basis = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic adjustment read','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    var housing = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = housing.building(1);
    var type = housing.roomType("Synthetic-" + invoice, 1, 100, "ACTIVE", date);
    var room = housing.room(building, "1", type, date);
    var line =
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            type.id(),
            MONTH,
            BillingIssueRecord.Kind.RENT,
            1,
            31,
            BigDecimal.ONE,
            basis(room, type.id()),
            BigInteger.valueOf(100),
            "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1",
            "synthetic-assignment",
            references(),
            "synthetic-rent",
            null,
            null);
    tx.executeWithoutResult(status -> {
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          result,
          student,
          MONTH,
          basis);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{}','{\"complete\":true}',?,?)",
          basis,
          result,
          Timestamp.from(base.minusSeconds(1)),
          finance.accountId());
      guards.lock(Set.of(student));
      issues.issue(
          List.of(
              new BillingIssueRecord(
                  invoice,
                  result,
                  basis,
                  student,
                  MONTH,
                  LocalDate.of(2027, 1, 31),
                  BigInteger.valueOf(100),
                  List.of(line))),
          List.of(),
          finance.accountId(),
          base);
    });
  }

  private UUID origin(int sequence) {
    var id = UUID.randomUUID();
    var proof = UUID.randomUUID();
    tx.executeWithoutResult(status -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "Synthetic admitted corrected target".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              base.plusSeconds(1)));
      origins.insert(
          new SourceCorrection(
              id,
              "SYNTHETIC_TARGET",
              invoice,
              Integer.toString(sequence),
              Integer.toString(sequence + 1),
              proof,
              "Synthetic admitted target",
              finance.accountId(),
              base.plusSeconds(2)));
    });
    return id;
  }

  private ManageAdjustmentHandler command(Instant at) {
    return new ManageAdjustmentHandler(
        manager,
        Clock.fixed(at, ZoneOffset.UTC),
        requests,
        new SourceCorrectionReadRepositoryAdapter(named),
        new InvoiceReadRepositoryAdapter(named),
        guards,
        new InvoiceWriteRepositoryAdapter(named),
        balances,
        publication,
        adjustments,
        json,
        entry -> {});
  }

  private void adjust(int sequence, int target) {
    var id = origin(sequence);
    tx.executeWithoutResult(status ->
        command(base.plusSeconds(30))
            .adjust(
                finance.accountId(),
                UUID.randomUUID(),
                invoice,
                id,
                BigInteger.valueOf(target),
                "Synthetic correction " + sequence));
  }

  private String basis(UUID room, UUID type) {
    var c = new LinkedHashMap<String, Object>();
    c.put("periodStart", "2026-11-30T17:00:00Z");
    c.put("periodEnd", "2026-12-01T17:00:00Z");
    c.put("unit", "resident-night");
    c.put("quantity", "1");
    c.put("unitRateVnd", "3100");
    c.put("residentBillableNights", 1);
    c.put("actualMonthDays", 31);
    c.put("roomBillableNights", null);
    c.put("roomConsumption", null);
    c.put("roundedRoomChargeVnd", null);
    c.put("exactAmountVnd", Map.of("numerator", "100", "denominator", "1"));
    c.put("roundingAdjustmentVnd", "0");
    c.put("roundingRuleVersion", "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1");
    return json.writeValueAsString(
        Map.of(
            "version",
            "F15-LINE-CALCULATION-v1",
            "roomId",
            room,
            "roomTypeId",
            type,
            "serviceMonth",
            MONTH,
            "kind",
            "RENT",
            "calculation",
            c));
  }

  private String references() {
    return json.writeValueAsString(
        Map.of(
            "version",
            "F15-LINE-SOURCE-REFERENCES-v1",
            "sourceReferences",
            List.of(
                Map.of(
                    "kind",
                    "RESIDENCY",
                    "resourceId",
                    UUID.randomUUID(),
                    "revision",
                    "synthetic-assignment"))));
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
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-04")
  void originalProvenanceAndAllPageSortsRepeatAtOneRetainedCut() throws Exception {
    var detail = data(PATH + invoice);
    assertThat(detail.get("originalTotalVnd").asText()).isEqualTo("100");
    assertThat(detail.get("outstandingVnd").asText()).isEqualTo("100");
    assertThat(detail.get("complete").asBoolean()).isTrue();
    var calc = detail.get("lines").get(0).get("calculation");
    assertThat(calc.get("unitRateVnd").asText()).isEqualTo("3100");
    assertThat(calc.get("exactAmountVnd").get("numerator").asText()).isEqualTo("100");
    assertThat(calc.get("roomConsumption").isNull()).isTrue();
    assertThat(detail.toString()).doesNotContain("exact_basis", "basis_refs_json");
    var reference = detail.get("financialReference").get("referenceId").asText();
    assertThat(data(PATH + invoice + "?referenceId=" + reference)).isEqualTo(detail);
    for (var sort : List.of("issuedAt,asc", "issuedAt,desc", "id,asc", "id,desc")) {
      var first =
          data(
              COLLECTION
                  + "?studentAccountId="
                  + student
                  + "&billingMonth="
                  + MONTH
                  + "&sort="
                  + sort
                  + "&referenceId="
                  + reference);
      assertThat(first.get("totalElements").asLong()).isOne();
      assertThat(first.get("items").get(0)).isEqualTo(detail);
      var last =
          data(
              COLLECTION
                  + "?studentAccountId="
                  + student
                  + "&page=2147483647&size=100&sort="
                  + sort
                  + "&referenceId="
                  + reference);
      assertThat(last.get("items").isEmpty()).isTrue();
      assertThat(last.get("totalElements").asLong()).isOne();
    }
    var old = data(COLLECTION + "?studentAccountId=" + student + "&asOf=" + base.minusSeconds(1));
    assertThat(old.get("items").isEmpty()).isTrue();
    var hidden =
        read(
            PATH
                + invoice
                + "?referenceId="
                + old.get("financialReference").get("referenceId").asText(),
            finance);
    assertThat(hidden.getStatus()).isEqualTo(404);
    adjust(1, 80);
    assertThat(data(PATH + invoice + "?referenceId=" + reference)).isEqualTo(detail);
    assertThat(data(PATH + invoice).get("outstandingVnd").asText()).isEqualTo("80");
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void currentAuthorizationPrecedesQueryParsingAndReferenceScope() throws Exception {
    assertThat(read(PATH + "bad?asOf=bad", null).getStatus()).isEqualTo(401);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var denied = sessions.staff("invoice-denied", role);
      assertThat(read(PATH + "bad?asOf=bad", denied).getStatus()).isEqualTo(403);
    }
    var ref = data(PATH + invoice).get("financialReference").get("referenceId").asText();
    var other = sessions.staff("invoice-other", RoleCode.FINANCE_STAFF);
    assertThat(read(PATH + invoice + "?referenceId=" + ref, other).getStatus()).isEqualTo(404);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(read(PATH + "bad", finance).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-04")
  void invalidFiltersAreRejectedAndMissingHistoryNeverBecomesZeroDebt() throws Exception {
    for (var query :
        List.of(
            "size=0",
            "page=-1",
            "sort=private",
            "billingMonth=2026-12-02",
            "studentAccountId=bad",
            "asOf=2099-01-01T00:00:00Z",
            "asOf=" + base + "&referenceId=" + UUID.randomUUID()))
      assertThat(read(COLLECTION + "?" + query, finance).getStatus()).as(query).isEqualTo(400);
    assertThat(read(PATH + UUID.randomUUID(), finance).getStatus()).isEqualTo(404);
    jdbc.execute("ALTER TABLE finance_ledger_event DISABLE TRIGGER USER");
    try {
      jdbc.update("DELETE FROM finance_ledger_event WHERE invoice_id=?", invoice);
    } finally {
      jdbc.execute("ALTER TABLE finance_ledger_event ENABLE TRIGGER USER");
    }
    var incomplete = data(PATH + invoice);
    assertThat(incomplete.get("complete").asBoolean()).isFalse();
    for (var field : List.of("netAdjustmentsVnd", "netReceiptsVnd", "outstandingVnd", "creditVnd"))
      assertThat(incomplete.get(field).isNull()).isTrue();
    assertThat(incomplete.get("completenessReasons").toString()).contains("HISTORY_UNAVAILABLE");
    assertThat(incomplete.get("lines").size()).isOne();
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void unsupportedPrivateRetainedBasisFailsSafelyAndOpenApiPublishesBothReadRoutes()
      throws Exception {
    var original =
        jdbc.queryForObject(
            "SELECT exact_basis::text FROM finance_invoice_line WHERE invoice_id=?",
            String.class,
            invoice);
    jdbc.execute("ALTER TABLE finance_invoice_line DISABLE TRIGGER USER");
    try {
      jdbc.update(
          "UPDATE finance_invoice_line SET exact_basis='{\"private\":\"secret-token\"}' WHERE invoice_id=?",
          invoice);
    } finally {
      jdbc.execute("ALTER TABLE finance_invoice_line ENABLE TRIGGER USER");
    }
    var failed = read(PATH + invoice, finance);
    assertThat(failed.getStatus()).isEqualTo(500);
    assertThat(failed.getContentAsString())
        .doesNotContain("secret-token", "exact_basis", "finance_invoice");
    jdbc.execute("ALTER TABLE finance_invoice_line DISABLE TRIGGER USER");
    try {
      jdbc.update(
          "UPDATE finance_invoice_line SET exact_basis=?::jsonb WHERE invoice_id=?",
          original,
          invoice);
    } finally {
      jdbc.execute("ALTER TABLE finance_invoice_line ENABLE TRIGGER USER");
    }
    var schema =
        json.readTree(
            mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString());
    assertThat(schema.get("paths").has("/api/finance/invoices")).isTrue();
    assertThat(schema.get("paths").has("/api/finance/invoices/{invoiceId}")).isTrue();
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void collectionOrdersAndCountsUseTheSameRetainedSetAcrossPages() throws Exception {
    setup();
    setup();
    var first = data(COLLECTION + "?billingMonth=" + MONTH + "&size=100");
    var ref = first.get("financialReference").get("referenceId").asText();
    for (var sort : List.of("issuedAt,asc", "issuedAt,desc", "id,asc", "id,desc")) {
      String order =
          switch (sort) {
            case "issuedAt,asc" -> "i.issued_at ASC,i.id ASC";
            case "issuedAt,desc" -> "i.issued_at DESC,i.id ASC";
            case "id,asc" -> "i.id ASC";
            default -> "i.id DESC";
          };
      var expected =
          jdbc.queryForList(
              "SELECT i.id FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id WHERE m.billing_month=? ORDER BY "
                  + order,
              UUID.class,
              MONTH);
      var page =
          data(
              COLLECTION
                  + "?billingMonth="
                  + MONTH
                  + "&size=100&sort="
                  + sort
                  + "&referenceId="
                  + ref);
      var actual = new ArrayList<UUID>();
      for (var row : page.get("items")) actual.add(UUID.fromString(row.get("id").asText()));
      assertThat(actual).containsExactlyElementsOf(expected);
      var last =
          data(
              COLLECTION
                  + "?billingMonth="
                  + MONTH
                  + "&size=1&page="
                  + (expected.size() - 1)
                  + "&sort="
                  + sort
                  + "&referenceId="
                  + ref);
      assertThat(last.get("totalElements").asLong()).isEqualTo(expected.size());
      assertThat(last.get("items").get(0).get("id").asText())
          .isEqualTo(expected.getLast().toString());
    }
  }
}
