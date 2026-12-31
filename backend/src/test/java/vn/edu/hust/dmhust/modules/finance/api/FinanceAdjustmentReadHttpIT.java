package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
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
      // Off here: this class checks that the reads do not publish the write.
      "dms.finance.adjustment-write-api.enabled=false",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceAdjustmentReadHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/invoices/";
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
  void setup() {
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
            "{\"synthetic\":true}",
            BigInteger.valueOf(100),
            "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1",
            "synthetic-assignment",
            "{\"synthetic\":true}",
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

  private String path() {
    return PATH + invoice + "/adjustments";
  }

  private MockHttpServletResponse read(String path, TestSessions.Session actor) throws Exception {
    var request = get(path);
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private JsonNode data(String path) throws Exception {
    var r = read(path, finance);
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
    return json.readTree(r.getContentAsString()).get("data");
  }

  private JsonNode reference(TestSessions.Session actor, Instant asOf) throws Exception {
    var response =
        mvc.perform(
                post("/api/finance/balance-references")
                    .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", "adjust-read"))
                    .header("X-XSRF-TOKEN", "adjust-read")
                    .contentType("application/json")
                    .content(
                        json.writeValueAsString(
                            Map.of("requestId", UUID.randomUUID(), "asOf", asOf.toString()))))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    return json.readTree(response.getContentAsString()).get("data");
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

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-008-03")
  void existingReferenceRetainsItsCutWhileNewReferencesSeePostedAdjustments() throws Exception {
    var old = reference(finance, base.plusSeconds(60));
    adjust(1, 90);
    adjust(2, 80);
    adjust(3, 70);
    var retained = data(path() + "?referenceId=" + old.get("referenceId").asText());
    assertThat(retained.get("items").isEmpty()).isTrue();
    assertThat(retained.get("totalElements").asInt()).isZero();
    assertThat(retained.get("financialReference")).isEqualTo(old);
    var current = data(path());
    assertThat(current.get("items").size()).isEqualTo(3);
    assertThat(current.get("totalElements").asInt()).isEqualTo(3);
    for (var row : current.get("items")) {
      assertThat(new HashSet<>(row.propertyNames()))
          .containsExactlyInAnyOrder(
              "id", "invoiceId", "postedAt", "deltaVnd", "reason", "revision");
      assertThat(row.get("deltaVnd").asText()).isEqualTo("-10");
      assertThat(row.get("invoiceId").asText()).isEqualTo(invoice.toString());
    }
    var ref = current.get("financialReference").get("referenceId").asText();
    var first = data(path() + "?referenceId=" + ref + "&size=2");
    assertThat(first.get("totalPages").asInt()).isEqualTo(2);
    var last = data(path() + "?referenceId=" + ref + "&size=2&page=1");
    assertThat(last.get("items").size()).isEqualTo(1);
    var deep = data(path() + "?referenceId=" + ref + "&size=100&page=2147483647");
    assertThat(deep.get("items").isEmpty()).isTrue();
    assertThat(deep.get("totalElements").asInt()).isEqualTo(3);
    for (var sort : List.of("postedAt,asc", "postedAt,desc", "id,asc")) {
      var rows = data(path() + "?referenceId=" + ref + "&sort=" + sort).get("items");
      var ids = new ArrayList<UUID>();
      for (var row : rows) ids.add(UUID.fromString(row.get("id").asText()));
      if (sort.equals("id,asc"))
        assertThat(ids).isSortedAccordingTo(Comparator.comparing(UUID::toString));
      else {
        var times = new ArrayList<Instant>();
        for (var row : rows) times.add(Instant.parse(row.get("postedAt").asText()));
        assertThat(ids)
            .as("Equal posting times tie by unsigned UUID ascending")
            .isSortedAccordingTo(Comparator.comparing(UUID::toString));
        if (sort.endsWith("asc")) assertThat(times).isSorted();
        else assertThat(times).isSortedAccordingTo(Comparator.reverseOrder());
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-008-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void currentCookiePermissionAndReferenceScopePrecedeParsingAndFinancialLookup() throws Exception {
    assertThat(read(PATH + "bad/adjustments", null).getStatus()).isEqualTo(401);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF))
      assertThat(
              read(PATH + "bad/adjustments?page=bad", sessions.staff("f15-adjust-denied", role))
                  .getStatus())
          .isEqualTo(403);
    for (var query :
        List.of(
            "page=-1",
            "size=0",
            "size=101",
            "page=2147483648",
            "sort=postedAt,random",
            "referenceId=bad"))
      assertThat(read(path() + "?" + query, finance).getStatus()).isEqualTo(400);
    var other = sessions.staff("f15-adjust-other", RoleCode.FINANCE_STAFF);
    var foreign = reference(other, base.plusSeconds(60));
    assertThat(
            read(path() + "?referenceId=" + foreign.get("referenceId").asText(), finance)
                .getStatus())
        .isEqualTo(404);
    assertThat(read(PATH + UUID.randomUUID() + "/adjustments", finance).getStatus()).isEqualTo(404);
    var before = reference(finance, base.minusSeconds(1));
    assertThat(
            read(path() + "?referenceId=" + before.get("referenceId").asText(), finance)
                .getStatus())
        .isEqualTo(404);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(read(path(), finance).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-008-03")
  void uncommittedPublicationDoesNotBlockCaptureOrAppearInTheRetainedHistory() throws Exception {
    var id = origin(1);
    var staged = new CountDownLatch(1);
    var commit = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var writer =
          pool.submit(() ->
              tx.execute(status -> {
                command(base.plusSeconds(30))
                    .adjust(
                        finance.accountId(),
                        UUID.randomUUID(),
                        invoice,
                        id,
                        BigInteger.valueOf(80),
                        "Synthetic concurrent correction");
                staged.countDown();
                try {
                  if (!commit.await(30, TimeUnit.SECONDS))
                    throw new IllegalStateException("Commit barrier timed out");
                } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(interrupted);
                }
                return true;
              }));
      try {
        assertThat(staged.await(20, TimeUnit.SECONDS)).isTrue();
        var capture = pool.submit(() -> reference(finance, base.plusSeconds(60)));
        var old = capture.get(10, TimeUnit.SECONDS);
        commit.countDown();
        assertThat(writer.get(20, TimeUnit.SECONDS)).isTrue();
        assertThat(
                data(path() + "?referenceId=" + old.get("referenceId").asText())
                    .get("items")
                    .isEmpty())
            .isTrue();
        assertThat(data(path()).get("items").size()).isEqualTo(1);
      } finally {
        commit.countDown();
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-008-03")
  void incompletePostedBasisFailsInsteadOfHidingAnExpectedHistory() throws Exception {
    var retained = reference(finance, base.plusSeconds(60));
    // Only synthetic fixture corruption; restore the real append-only trigger even after failure.
    jdbc.execute("ALTER TABLE finance_ledger_event DISABLE TRIGGER immutable_finance_ledger_event");
    try {
      jdbc.update(
          "DELETE FROM finance_ledger_event WHERE invoice_id=? AND kind='ORIGINAL'", invoice);
    } finally {
      jdbc.execute(
          "ALTER TABLE finance_ledger_event ENABLE TRIGGER immutable_finance_ledger_event");
    }
    var response = read(path() + "?referenceId=" + retained.get("referenceId").asText(), finance);
    assertThat(response.getStatus()).isEqualTo(500);
    assertThat(response.getContentAsString()).doesNotContain("finance_ledger_event", "SELECT ");
    jdbc.execute("ALTER TABLE finance_invoice DISABLE TRIGGER immutable_finance_invoice");
    try {
      jdbc.update(
          "UPDATE finance_invoice SET issued_ledger_revision=(SELECT ledger_revision+10 FROM finance_publication_fence WHERE id=1) WHERE id=?",
          invoice);
    } finally {
      jdbc.execute("ALTER TABLE finance_invoice ENABLE TRIGGER immutable_finance_invoice");
    }
    assertThat(
            read(path() + "?referenceId=" + retained.get("referenceId").asText(), finance)
                .getStatus())
        .as("Known corrupt producer metadata must not masquerade as unknown invoice")
        .isEqualTo(500);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-008-03")
  void runtimeOpenApiExposesOnlyTheOfferedHistoryGet() throws Exception {
    var response = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    var doc = json.readTree(response.getContentAsString());
    var path = doc.get("paths").get(PATH + "{invoiceId}/adjustments");
    assertThat(path.has("get")).isTrue();
    assertThat(path.has("post")).isFalse();
    assertThat(doc.get("paths").has(PATH + "{invoiceId}")).isTrue();
    assertThat(doc.get("paths").has("/api/finance/invoices")).isTrue();
  }
}
