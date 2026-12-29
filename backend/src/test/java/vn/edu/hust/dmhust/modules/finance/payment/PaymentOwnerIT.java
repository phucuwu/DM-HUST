package vn.edu.hust.dmhust.modules.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.file.Files;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.dmhust.support.TestSessions;

@SpringBootTest(
    properties = {
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml",
      "dms.docs.public=true"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class PaymentOwnerIT {
  private static final String URL = SharedPostgres.freshDatabase();
  private static final String INVOICES = "/api/me/invoices";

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
  @Autowired TransactionTemplate tx;
  @Autowired FinanceBillingGuard guards;
  @Autowired BillingIssueWriteRepository issues;
  @Autowired PublicationWriteRepository publication;

  private TestSessions sessions;
  private UUID finance;
  private UUID profileReviewer;
  private Instant issuedAt;

  @BeforeEach
  void setup() {
    var lastPosted =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1", Timestamp.class);
    issuedAt =
        lastPosted == null
            ? Instant.parse("2026-12-29T00:00:00Z")
            : lastPosted.toInstant().plusSeconds(120);
    clock.set(issuedAt.plusSeconds(60));
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f16-finance", RoleCode.FINANCE_STAFF).accountId();
    profileReviewer =
        sessions.staff("f16-profile-review", RoleCode.ACCOMMODATION_STAFF).accountId();
  }

  @Test
  @Tag("AC-S2-F16-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-PAY-02")
  void listsOnlyOwnIssuedBalancesInStableOrder() throws Exception {
    var owner = approvedStudent("f16-graduate", "GRADUATED");
    checkedOut(owner);
    var foreign = approvedStudent("f16-foreign", "STUDYING");
    var first = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var second = issue(owner, LocalDate.of(2026, 12, 1), 200);
    issue(foreign, LocalDate.of(2026, 12, 1), 400);
    tx.executeWithoutResult(status -> {
      guards.lock(Set.of(owner.accountId()));
      jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", first);
      publication.publish(
          List.of(
              new PublicationWriteRepository.Posting(
                  UUID.randomUUID(),
                  first,
                  PublicationWriteRepository.Kind.RECEIPT,
                  BigInteger.valueOf(-20),
                  UUID.randomUUID(),
                  finance)),
          List.of(),
          issuedAt.plusSeconds(1));
    });

    var expected = List.of(first, second).stream().map(UUID::toString).sorted().toList();
    for (int page = 0; page < expected.size(); page++) {
      var result = data(read(INVOICES + "?sort=issuedAt,desc&size=1&page=" + page, owner), 200);
      assertThat(result.get("totalElements").asInt()).isEqualTo(2);
      assertThat(result.get("items").size()).isOne();
      assertThat(result.get("items").get(0).get("id").asText()).isEqualTo(expected.get(page));
    }
    var list = data(read(INVOICES, owner), 200);
    for (var summary : list.get("items")) {
      boolean partial = summary.get("id").asText().equals(first.toString());
      assertThat(summary.get("settlement").asText())
          .isEqualTo(partial ? "PARTIALLY_PAID" : "UNPAID");
      assertThat(summary.get("originalVnd").asText()).isEqualTo(partial ? "100" : "200");
      assertThat(summary.get("netConfirmedVnd").asText()).isEqualTo(partial ? "20" : "0");
      assertThat(summary.get("outstandingVnd").asText()).isEqualTo(partial ? "80" : "200");
    }
    var page = data(read(INVOICES + "?page=99", owner), 200);
    assertThat(page.get("items").isEmpty()).isTrue();
    assertThat(page.get("totalElements").asInt()).isEqualTo(2);
    for (var query : List.of("page=-1", "size=101", "sort=private")) {
      assertThat(read(INVOICES + "?" + query, owner).getStatus()).isEqualTo(400);
    }
  }

  @Test
  @Tag("AC-S2-F16-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-PAY-02")
  void deniesUnapprovedAndStaffAndInactiveSessions() throws Exception {
    var owner = approvedStudent("f16-owner", "STUDYING");
    var unapproved = sessions.student("f16-incomplete");
    assertThat(read(INVOICES, unapproved).getStatus()).isEqualTo(403);
    var administrator = sessions.staff("f16-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(read(INVOICES, administrator).getStatus()).isEqualTo(403);
    assertThat(read(INVOICES, null).getStatus()).isEqualTo(401);
    new IdentityFixtures(jdbc).deactivate(owner.accountId());
    assertThat(read(INVOICES, owner).getStatus()).isIn(401, 403);
  }

  @Test
  @Tag("AC-S2-F16-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-PAY-02")
  void refusesIncompleteOwnedLedgerWithoutLeakingItToOtherOwners() throws Exception {
    var owner = approvedStudent("f16-unavailable", "GRADUATED");
    var foreign = approvedStudent("f16-observer", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 12, 1), 100);
    jdbc.execute("ALTER TABLE finance_ledger_event DISABLE TRIGGER USER");
    try {
      jdbc.update("DELETE FROM finance_ledger_event WHERE invoice_id=?", invoice);
    } finally {
      jdbc.execute("ALTER TABLE finance_ledger_event ENABLE TRIGGER USER");
    }
    var unavailable = read(INVOICES, owner);
    assertThat(unavailable.getStatus()).isEqualTo(503);
    assertThat(read(INVOICES + "?page=99", owner).getStatus()).isEqualTo(503);
    assertThat(unavailable.getContentAsString())
        .doesNotContain(invoice.toString(), "finance_ledger_event");
    var otherList = data(read(INVOICES, foreign), 200);
    assertThat(otherList.get("items").isEmpty()).isTrue();
    assertThat(otherList.get("totalElements").asInt()).isZero();
  }

  @Test
  @Tag("AC-S2-F16-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-PAY-02")
  void publishesOnlyTheAgreedCollectionOperation() throws Exception {
    var contract =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    var expected =
        OpenApiContractSupport.retainPaths(
            json.readTree(Files.readString(contract)), INVOICES::equals);
    var generated = OpenApiContractSupport.fetchApiDocs(mvc, json);
    assertThat(generated.path("paths").has(INVOICES + "/{id}")).isFalse();
    var actual = OpenApiContractSupport.retainPaths(generated, INVOICES::equals);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.queryAndPathParameters(actual))
        .isEqualTo(OpenApiContractSupport.queryAndPathParameters(expected));
  }

  private TestSessions.Session approvedStudent(String prefix, String enrollment) {
    var student = sessions.student(prefix);
    jdbc.update(
        """
        INSERT INTO student(account_id, student_id, full_name, profile_status, enrollment_status,
                            submitted_at, reviewed_at, reviewed_by, reviewed_by_role, created_at, updated_at)
        VALUES (?, ?, 'Synthetic invoice owner', 'APPROVED', ?, now(), now(), ?, 'ACCOMMODATION_STAFF', now(), now())
        """,
        student.accountId(),
        student.accountId().toString().substring(0, 20),
        enrollment,
        profileReviewer);
    return student;
  }

  private void checkedOut(TestSessions.Session owner) {
    var housing = new HousingFixtures(jdbc);
    var start = LocalDate.of(2026, 11, 1);
    var room = housing.room(housing.building(1), "1", housing.roomType(1, start), start);
    housing.assignment(
        room,
        owner.accountId(),
        "CHECKED_OUT",
        start,
        LocalDate.of(2026, 11, 30),
        Instant.parse("2026-11-30T07:00:00Z"));
  }

  private UUID issue(TestSessions.Session owner, LocalDate month, int amount) {
    var invoice = UUID.randomUUID();
    var result = UUID.randomUUID();
    var basis = UUID.randomUUID();
    var housing = new HousingFixtures(jdbc);
    var start = LocalDate.of(2026, 1, 1);
    var building = housing.building(1);
    var type = housing.roomType("F16-" + invoice, 1, 100, "ACTIVE", start);
    var room = housing.room(building, "1", type, start);
    var total = BigInteger.valueOf(amount);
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
            "{}",
            total,
            "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1",
            "synthetic-stay",
            "{}",
            "synthetic-rent",
            null,
            null);
    tx.executeWithoutResult(status -> {
      jdbc.update(
          """
          INSERT INTO finance_month_result
            (id, student_account_id, billing_month, revision, state, current_revision_id)
          VALUES (?, ?, ?, 1, 'PREVIEW', ?)
          """,
          result,
          owner.accountId(),
          month,
          basis);
      jdbc.update(
          """
          INSERT INTO finance_month_result_revision
            (id, result_id, revision, state, basis_json, source_coverage_json, recorded_at, actor_id)
          VALUES (?, ?, 1, 'PREVIEW', '{}', '{"complete":true}', ?, ?)
          """,
          basis,
          result,
          Timestamp.from(issuedAt.minusSeconds(1)),
          finance);
      guards.lock(Set.of(owner.accountId()));
      issues.issue(
          List.of(
              new BillingIssueRecord(
                  invoice,
                  result,
                  basis,
                  owner.accountId(),
                  month,
                  LocalDate.of(2027, 2, 1),
                  total,
                  List.of(line))),
          List.of(),
          finance,
          issuedAt);
    });
    return invoice;
  }

  private MockHttpServletResponse read(String path, TestSessions.Session actor) throws Exception {
    var request = get(path);
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private JsonNode data(MockHttpServletResponse response, int status) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
    return json.readTree(response.getContentAsString()).get("data");
  }
}
