package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.math.*;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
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
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/**
 * Reconciliation checks over the merged invoice reads that the existing invoice IT leaves open:
 * posting time versus service month at before/at/after cuts, per-invoice credit after synthetic
 * already-posted receipts, cross-building Finance reads, purpose-limited fields and an older
 * retained line version on both read routes. Receipts are synthetic posted ledger facts, not an F16
 * receipt adapter; issuance uses the merged writer, not a real residency/housing producer.
 */
@SpringBootTest(
    properties = {
      "dms.finance.reference-api.enabled=true",
      "dms.finance.adjustment-read-api.enabled=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceInvoiceBalanceReconciliationHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/invoices/",
      COLLECTION = "/api/finance/invoices";
  private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 1),
      NOVEMBER = LocalDate.of(2026, 11, 1),
      DUE = LocalDate.of(2027, 1, 31);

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
  private Instant cursor;

  @BeforeEach
  void setup() {
    var previous =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1", Timestamp.class);
    cursor =
        previous == null
            ? Instant.parse("2027-01-01T00:00:00Z")
            : previous.toInstant().plusSeconds(1000);
    clock.set(cursor.plusSeconds(1));
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-reconcile", RoleCode.FINANCE_STAFF);
  }

  /** The next strictly later posting instant; the application clock stays just after it. */
  private Instant next() {
    cursor = cursor.plusSeconds(10);
    clock.set(cursor.plusSeconds(1));
    return cursor;
  }

  private UUID student(String name) {
    var id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        id,
        id + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,?,'PENDING',now(),now(),now())",
        id,
        id.toString().replace("-", "").substring(0, 20),
        name);
    return id;
  }

  private record Issued(UUID invoice, UUID building, Instant at) {}

  private Issued issue(UUID student, LocalDate month, UUID building) {
    var housing = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var type = housing.roomType(HousingFixtures.unique("F15R"), 1, 100, "ACTIVE", date);
    var room = housing.room(building, "1", type, date);
    var invoice = UUID.randomUUID();
    var result = UUID.randomUUID();
    var basis = UUID.randomUUID();
    var at = next();
    var line =
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            type.id(),
            month,
            BillingIssueRecord.Kind.RENT,
            1,
            month.lengthOfMonth(),
            BigDecimal.ONE,
            basis(room, type.id(), month),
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
          month,
          basis);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{}','{\"complete\":true}',?,?)",
          basis,
          result,
          Timestamp.from(at.minusSeconds(1)),
          finance.accountId());
      guards.lock(Set.of(student));
      issues.issue(
          List.of(
              new BillingIssueRecord(
                  invoice,
                  result,
                  basis,
                  student,
                  month,
                  DUE,
                  BigInteger.valueOf(100),
                  List.of(line))),
          List.of(),
          finance.accountId(),
          at);
    });
    return new Issued(invoice, building, at);
  }

  private void adjust(UUID invoice, int target, String secretEvidence) {
    var origin = UUID.randomUUID();
    var proof = UUID.randomUUID();
    var at = next();
    tx.executeWithoutResult(status -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              secretEvidence.getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              at));
      origins.insert(
          new SourceCorrection(
              origin,
              "SYNTHETIC_TARGET",
              invoice,
              "1",
              "2",
              proof,
              "Synthetic admitted target",
              finance.accountId(),
              at));
    });
    var posted = next();
    tx.executeWithoutResult(status ->
        new ManageAdjustmentHandler(
                manager,
                Clock.fixed(posted, ZoneOffset.UTC),
                requests,
                new SourceCorrectionReadRepositoryAdapter(named),
                new InvoiceReadRepositoryAdapter(named),
                guards,
                new InvoiceWriteRepositoryAdapter(named),
                balances,
                publication,
                adjustments,
                json,
                entry -> {})
            .adjust(
                finance.accountId(),
                UUID.randomUUID(),
                invoice,
                origin,
                BigInteger.valueOf(target),
                "Synthetic later correction"));
  }

  /** A synthetic already-posted ledger fact (not a pending claim and not an F16 adapter). */
  private void post(UUID student, UUID invoice, Kind kind, long amount) {
    var at = next();
    tx.executeWithoutResult(status -> {
      jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", student);
      jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
      publication.publish(
          List.of(
              new Posting(
                  UUID.randomUUID(),
                  invoice,
                  kind,
                  BigInteger.valueOf(amount),
                  UUID.randomUUID(),
                  finance.accountId())),
          List.of(),
          at);
      PaymentActionTestRows.mirrorLedger(jdbc, invoice);
    });
  }

  private String basis(UUID room, UUID type, LocalDate month) {
    var c = new LinkedHashMap<String, Object>();
    var start = month.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
    c.put("periodStart", start.toString());
    c.put("periodEnd", start.plus(Duration.ofDays(1)).toString());
    c.put("unit", "resident-night");
    c.put("quantity", "1");
    c.put("unitRateVnd", Integer.toString(100 * month.lengthOfMonth()));
    c.put("residentBillableNights", 1);
    c.put("actualMonthDays", month.lengthOfMonth());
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
            month,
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

  private static Map<String, JsonNode> byId(JsonNode page) {
    var rows = new HashMap<String, JsonNode>();
    for (var row : page.get("items")) rows.put(row.get("id").asText(), row);
    return rows;
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void postingTimeNotServiceMonthSelectsTheCutWhileOriginalAmountDueDateAndLinesStayStable()
      throws Exception {
    var student = student("Synthetic posting-time student");
    var issued = issue(student, DECEMBER, new HousingFixtures(jdbc).building(1));
    var path = PATH + issued.invoice();
    adjust(issued.invoice(), 80, "Synthetic later evidence");
    var history = data(path + "/adjustments").get("items");
    assertThat(history.size()).isOne();
    var postedAt = Instant.parse(history.get(0).get("postedAt").asText());
    // The later correction is posted after issuance but still belongs to the December service.
    assertThat(postedAt).isAfter(issued.at());
    assertThat(read(path + "?asOf=" + issued.at().minusSeconds(1), finance).getStatus())
        .isEqualTo(404);
    var atIssue = data(path + "?asOf=" + issued.at());
    var beforeCorrection = data(path + "?asOf=" + postedAt.minusNanos(1000));
    var atCorrection = data(path + "?asOf=" + postedAt);
    var current = data(path);
    for (var view : List.of(atIssue, beforeCorrection, atCorrection, current)) {
      assertThat(view.get("billingMonth").asText()).isEqualTo(DECEMBER.toString());
      assertThat(view.get("dueDate").asText()).isEqualTo(DUE.toString());
      assertThat(Instant.parse(view.get("issuedAt").asText())).isEqualTo(issued.at());
      assertThat(view.get("originalTotalVnd").asText()).isEqualTo("100");
      assertThat(view.get("lines")).isEqualTo(atIssue.get("lines"));
      assertThat(view.get("lines").get(0).get("serviceMonth").asText())
          .isEqualTo(DECEMBER.toString());
      assertThat(view.get("complete").asBoolean()).isTrue();
    }
    for (var view : List.of(atIssue, beforeCorrection)) {
      assertThat(view.get("netAdjustmentsVnd").asText()).isEqualTo("0");
      assertThat(view.get("outstandingVnd").asText()).isEqualTo("100");
    }
    for (var view : List.of(atCorrection, current)) {
      assertThat(view.get("netAdjustmentsVnd").asText()).isEqualTo("-20");
      assertThat(view.get("outstandingVnd").asText()).isEqualTo("80");
    }
    // A billing-month filter keeps the invoice under December regardless of posting month.
    var december = data(COLLECTION + "?studentAccountId=" + student + "&billingMonth=" + DECEMBER);
    assertThat(december.get("totalElements").asLong()).isOne();
    var january = data(COLLECTION + "?studentAccountId=" + student + "&billingMonth=2027-01-01");
    assertThat(january.get("totalElements").asLong()).isZero();
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-008-02")
  @Tag("BR-S2-PAY-02")
  void postedCreditStaysOnItsInvoiceAndOldReferencesKeepTheirAmountsAfterReversal()
      throws Exception {
    var student = student("Synthetic credit student");
    var building = new HousingFixtures(jdbc).building(1);
    var credited = issue(student, NOVEMBER, building).invoice();
    var owing = issue(student, DECEMBER, building).invoice();
    post(student, credited, Kind.RECEIPT, -150);
    var page = data(COLLECTION + "?studentAccountId=" + student + "&size=100");
    var reference = page.get("financialReference").get("referenceId").asText();
    assertThat(page.get("totalElements").asLong()).isEqualTo(2);
    var rows = byId(page);
    var a = rows.get(credited.toString());
    assertThat(a.get("netReceiptsVnd").asText()).isEqualTo("150");
    assertThat(a.get("outstandingVnd").asText()).isEqualTo("0");
    assertThat(a.get("creditVnd").asText()).isEqualTo("50");
    var b = rows.get(owing.toString());
    // The other invoice's credit never reduces this invoice's positive debt.
    assertThat(b.get("netReceiptsVnd").asText()).isEqualTo("0");
    assertThat(b.get("outstandingVnd").asText()).isEqualTo("100");
    assertThat(b.get("creditVnd").asText()).isEqualTo("0");
    assertThat(data(PATH + owing).get("outstandingVnd").asText()).isEqualTo("100");
    // A later authorized reversal restores debt only at new cuts.
    post(student, credited, Kind.REVERSAL, 150);
    var restored = data(PATH + credited);
    assertThat(restored.get("netReceiptsVnd").asText()).isEqualTo("0");
    assertThat(restored.get("outstandingVnd").asText()).isEqualTo("100");
    assertThat(restored.get("creditVnd").asText()).isEqualTo("0");
    var old = data(PATH + credited + "?referenceId=" + reference);
    assertThat(old).isEqualTo(a);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void unassignedFinanceReadsInvoicesAcrossBuildingsWhileBuildingScopedStaffStayDenied()
      throws Exception {
    var housing = new HousingFixtures(jdbc);
    var first = housing.building(1);
    var second = housing.building(1);
    var studentA = student("Synthetic building A student");
    var studentB = student("Synthetic building B student");
    var a = issue(studentA, DECEMBER, first).invoice();
    var b = issue(studentB, DECEMBER, second).invoice();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM staff_building_assignment WHERE account_id=?",
                Long.class,
                finance.accountId()))
        .isZero();
    var page = data(COLLECTION + "?billingMonth=" + DECEMBER + "&size=100");
    assertThat(byId(page)).containsKeys(a.toString(), b.toString());
    assertThat(data(PATH + a).get("lines").get(0).get("roomId").asText()).isNotBlank();
    assertThat(data(PATH + b).get("id").asText()).isEqualTo(b.toString());
    var accommodation = sessions.staff("f15-reconcile-scoped", RoleCode.ACCOMMODATION_STAFF);
    jdbc.update(
        "INSERT INTO staff_scope (account_id) VALUES (?) ON CONFLICT DO NOTHING",
        accommodation.accountId());
    jdbc.update(
        "INSERT INTO staff_building_assignment (id, account_id, building_id, assigned_at, assigned_by) VALUES (?, ?, ?, now(), ?)",
        UUID.randomUUID(),
        accommodation.accountId(),
        first,
        accommodation.accountId());
    // An assignment to the invoice's own building is not a Finance grant.
    for (var path : List.of(PATH + a, PATH + a + "/adjustments", COLLECTION))
      assertThat(read(path, accommodation).getStatus()).as(path).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-001-04")
  void invoiceAndAdjustmentViewsDiscloseNoProfileEvidenceBytesOrRawRetainedJson() throws Exception {
    var name = "Synthetic Purpose Student " + UUID.randomUUID().toString().substring(0, 8);
    var student = student(name);
    var invoice = issue(student, DECEMBER, new HousingFixtures(jdbc).building(1)).invoice();
    var secret = "PRIVATE-EVIDENCE-" + UUID.randomUUID();
    adjust(invoice, 90, secret);
    var code = student.toString().replace("-", "").substring(0, 20);
    var views =
        List.of(
            read(PATH + invoice, finance).getContentAsString(StandardCharsets.UTF_8),
            read(COLLECTION + "?studentAccountId=" + student, finance)
                .getContentAsString(StandardCharsets.UTF_8),
            read(PATH + invoice + "/adjustments", finance)
                .getContentAsString(StandardCharsets.UTF_8));
    for (var body : views)
      assertThat(body)
          .contains("\"success\":true")
          .doesNotContain(
              name,
              code,
              student + "@example.invalid",
              secret,
              "evidence",
              "exact_basis",
              "basis_refs_json",
              "basis_json",
              "source_coverage_json",
              "actorId",
              finance.accountId().toString());
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void olderRetainedLineVersionFailsDetailAndCollectionSafelyWithoutPartialAmounts()
      throws Exception {
    var student = student("Synthetic legacy-line student");
    var invoice = issue(student, DECEMBER, new HousingFixtures(jdbc).building(1)).invoice();
    var original =
        jdbc.queryForObject(
            "SELECT exact_basis::text FROM finance_invoice_line WHERE invoice_id=?",
            String.class,
            invoice);
    var legacy =
        original
            .replace("F15-LINE-CALCULATION-v1", "F15-LINE-CALCULATION-v0")
            .replace("\"unitRateVnd\"", "\"legacyRateVnd\"");
    assertThat(legacy).isNotEqualTo(original).contains("F15-LINE-CALCULATION-v0");
    jdbc.execute("ALTER TABLE finance_invoice_line DISABLE TRIGGER USER");
    try {
      jdbc.update(
          "UPDATE finance_invoice_line SET exact_basis=?::jsonb WHERE invoice_id=?",
          legacy,
          invoice);
    } finally {
      jdbc.execute("ALTER TABLE finance_invoice_line ENABLE TRIGGER USER");
    }
    try {
      for (var path :
          List.of(PATH + invoice, COLLECTION + "?studentAccountId=" + student + "&size=100")) {
        var failed = read(path, finance);
        assertThat(failed.getStatus()).as(path).isEqualTo(500);
        assertThat(failed.getContentAsString())
            .as(path)
            .doesNotContain(
                "F15-LINE-CALCULATION-v0",
                "legacyRateVnd",
                "3100",
                "outstandingVnd",
                "exact_basis",
                "finance_invoice");
      }
      // Adjustment history does not decode line formats and stays readable.
      assertThat(read(PATH + invoice + "/adjustments", finance).getStatus()).isEqualTo(200);
    } finally {
      jdbc.execute("ALTER TABLE finance_invoice_line DISABLE TRIGGER USER");
      try {
        jdbc.update(
            "UPDATE finance_invoice_line SET exact_basis=?::jsonb WHERE invoice_id=?",
            original,
            invoice);
      } finally {
        jdbc.execute("ALTER TABLE finance_invoice_line ENABLE TRIGGER USER");
      }
    }
    assertThat(data(PATH + invoice).get("outstandingVnd").asText()).isEqualTo("100");
  }
}
