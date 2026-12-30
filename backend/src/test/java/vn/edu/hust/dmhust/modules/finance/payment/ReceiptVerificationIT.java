package vn.edu.hust.dmhust.modules.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPart;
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
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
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
class ReceiptVerificationIT {
  private static final String URL = SharedPostgres.freshDatabase();
  private static final String INVOICES = "/api/me/invoices";
  private static final String FINANCE_CLAIMS = "/api/finance/payment-claims";
  private static final String EXCEPTIONS = "/api/finance/receipt-exceptions";
  private static final String RECEIPTS = "/api/finance/receipts";
  private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final UUID ACCOUNT = UUID.randomUUID();
  private static final Instant DESTINATION_START = Instant.parse("2026-12-01T00:00:00Z");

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
    if (jdbc.update(
            """
            INSERT INTO finance_receiving_account(id, bank, account_number)
            VALUES (?, 'MB', '0000000112') ON CONFLICT (id) DO NOTHING
            """,
            ACCOUNT)
        == 1) {
      jdbc.update(
          """
          INSERT INTO finance_receiving_instruction_version
            (id, account_id, beneficiary, effective_from, reason, recorded_by, recorded_at)
          VALUES (?, ?, 'Synthetic dormitory', ?, 'Test destination', ?, ?)
          """,
          UUID.randomUUID(),
          ACCOUNT,
          Timestamp.from(DESTINATION_START),
          finance,
          Timestamp.from(DESTINATION_START));
    }
  }

  private static final byte[] PNG =
      Base64.getDecoder()
          .decode(
              "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4//8/AAX+Av4N70a4AAAAAElFTkSuQmCC");
  private static final String CSRF = "f16-csrf-fixture";

  @Test
  @Tag("AC-S2-F16-004-01")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void requiresIndependentBankPdfAndProtectsItFromStudents() throws Exception {
    var reviewer = sessions.staff("receipt-permitted", RoleCode.FINANCE_STAFF);
    var admin = sessions.staff("receipt-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    var owner = approvedStudent("receipt-proof-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID claim = submit(owner, invoice, "25");
    UUID request = UUID.randomUUID();
    var bankId = "FT-EXACT-" + UUID.randomUUID();
    byte[] proof = pdf();
    assertThat(confirm(null, claim, request, bankId, "25", proof, "application/pdf").getStatus())
        .isEqualTo(401);
    assertThat(confirm(admin, claim, request, bankId, "25", proof, "application/pdf").getStatus())
        .isEqualTo(403);
    assertThat(confirm(owner, claim, request, bankId, "25", proof, "application/pdf").getStatus())
        .isEqualTo(403);
    assertThat(confirm(reviewer, claim, request, bankId, "25", PNG, "image/png").getStatus())
        .isEqualTo(415);
    assertThat(confirm(reviewer, claim, request, bankId, "25", PNG, "application/pdf").getStatus())
        .isEqualTo(400);
    assertThat(
            confirm(reviewer, claim, request, bankId, "25", new byte[5_000_001], "application/pdf")
                .getStatus())
        .isEqualTo(413);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");

    var decision =
        data(confirm(reviewer, claim, request, bankId, "25", proof, "application/pdf"), 200);
    assertThat(decision.at("/claim/status").asText()).isEqualTo("CONFIRMED");
    assertThat(decision.path("activePostingId").asText()).isNotBlank();
    assertThat(data(confirm(reviewer, claim, request, bankId, "25", proof, "application/pdf"), 200))
        .isEqualTo(decision);
    assertThat(
            confirm(reviewer, claim, request, bankId, "26", proof, "application/pdf").getStatus())
        .isEqualTo(409);

    var path = RECEIPTS + "/" + decision.path("receiptId").asText() + "/bank-evidence";
    var download = read(path, reviewer);
    assertThat(download.getStatus()).isEqualTo(200);
    assertThat(download.getContentType()).isEqualTo("application/pdf");
    assertThat(download.getContentAsByteArray()).isEqualTo(proof);
    assertThat(download.getHeader("Cache-Control")).contains("no-store");
    assertThat(download.getHeader("Content-Disposition")).startsWith("attachment");
    assertThat(download.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(read(path, owner).getStatus()).isEqualTo(403);
    assertThat(read(path, admin).getStatus()).isEqualTo(403);
    assertThat(read(path, null).getStatus()).isEqualTo(401);
    assertThat(read(RECEIPTS + "/" + UUID.randomUUID() + "/bank-evidence", reviewer).getStatus())
        .isEqualTo(404);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("75");
  }

  @Test
  @Tag("AC-S2-F16-004-02")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  void retainsVerifiedUnclaimedReceiptWithoutPostingAndResolvesItWithClaim() throws Exception {
    var reviewer = sessions.staff("receipt-exceptions", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("receipt-exception-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var date = LocalDate.ofInstant(clock.instant(), BUSINESS_ZONE);
    var requestId = UUID.randomUUID();
    var bankId = "FT-UNCLAIMED-" + UUID.randomUUID();
    byte[] proof = pdf();
    var entry = data(registerException(reviewer, requestId, bankId, date, proof), 200);
    assertThat(entry.path("kind").asText()).isEqualTo("UNCLAIMED");
    assertThat(entry.path("receiptId").asText()).isNotBlank();
    assertThat(entry.path("claimId").isNull()).isTrue();
    assertThat(data(registerException(reviewer, requestId, bankId, date, proof), 200))
        .isEqualTo(entry);
    assertThat(data(read(EXCEPTIONS, reviewer), 200).path("items").values()).contains(entry);
    assertThat(read(EXCEPTIONS, owner).getStatus()).isEqualTo(403);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");

    UUID claim = submit(owner, invoice, "250");
    UUID exceptionId = UUID.fromString(entry.path("id").asText());
    var result = data(confirmExisting(reviewer, claim, UUID.randomUUID(), exceptionId), 200);
    assertThat(result.at("/claim/status").asText()).isEqualTo("CONFIRMED");
    assertThat(result.path("receiptId")).isEqualTo(entry.path("receiptId"));
    assertThat(data(read(EXCEPTIONS, reviewer), 200).path("items").values()).doesNotContain(entry);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("75");
  }

  @Test
  @Tag("AC-S2-F16-004-03")
  @Tag("BR-S2-PAY-01")
  void postsOneCanonicalReceiptAcrossRacingInvoices() throws Exception {
    var staff1 = sessions.staff("receipt-race-first", RoleCode.FINANCE_STAFF);
    var staff2 = sessions.staff("receipt-race-second", RoleCode.FINANCE_STAFF);
    var firstOwner = approvedStudent("receipt-race-owner-a", "STUDYING");
    var secondOwner = approvedStudent("receipt-race-owner-b", "STUDYING");
    UUID invoice1 = issue(firstOwner, LocalDate.of(2026, 11, 1), 100);
    UUID invoice2 = issue(secondOwner, LocalDate.of(2026, 11, 1), 100);
    UUID first = submit(firstOwner, invoice1, "40");
    UUID second = submit(secondOwner, invoice2, "40");
    var bankId = "FT-RACE-" + UUID.randomUUID();
    byte[] proof = pdf();

    var outcomes =
        race(
            () -> confirm(staff1, first, UUID.randomUUID(), bankId, "40", proof, "application/pdf"),
            () ->
                confirm(staff2, second, UUID.randomUUID(), bankId, "40", proof, "application/pdf"));
    assertThat(outcomes.stream().map(MockHttpServletResponse::getStatus))
        .containsExactlyInAnyOrder(200, 409);
    boolean firstWon = outcomes.getFirst().getStatus() == 200;
    assertThat(outcomes.get(firstWon ? 1 : 0).getContentAsString())
        .doesNotContain(
            (firstWon ? invoice1 : invoice2).toString(), (firstWon ? first : second).toString());
    assertThat(summary(firstOwner, invoice1).path("outstandingVnd").asText())
        .isEqualTo(firstWon ? "60" : "100");
    assertThat(summary(secondOwner, invoice2).path("outstandingVnd").asText())
        .isEqualTo(firstWon ? "100" : "60");
    assertThat(data(read(FINANCE_CLAIMS, firstWon ? staff2 : staff1), 200).path("items").toString())
        .contains((firstWon ? second : first).toString())
        .doesNotContain((firstWon ? first : second).toString());
  }

  @Test
  @Tag("AC-S2-F16-004-04")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  void postsDistinctReceiptsAtActualWholeVnd() throws Exception {
    var reviewer = sessions.staff("receipt-amount-finance", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("receipt-amount-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 1_000_000);
    UUID other = issue(owner, LocalDate.of(2026, 12, 1), 200_000);
    UUID partialClaim = submit(owner, invoice, "390000");
    UUID overpaidClaim = submit(owner, invoice, "690000");
    var suffix = UUID.randomUUID().toString();
    byte[] proof = pdf();
    var first =
        data(
            confirm(
                reviewer,
                partialClaim,
                UUID.randomUUID(),
                "FT-00" + suffix,
                "400000",
                proof,
                "application/pdf"),
            200);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("600000");
    var second =
        data(
            confirm(
                reviewer,
                overpaidClaim,
                UUID.randomUUID(),
                "FT-0" + suffix,
                "700000",
                proof,
                "application/pdf"),
            200);
    assertThat(first.path("receiptId")).isNotEqualTo(second.path("receiptId"));
    var current = summary(owner, invoice);
    assertThat(current.path("outstandingVnd").asText()).isEqualTo("0");
    assertThat(current.path("netConfirmedVnd").asText()).isEqualTo("1100000");
    assertThat(current.path("creditVnd").asText()).isEqualTo("100000");
    assertThat(summary(owner, other).path("outstandingVnd").asText()).isEqualTo("200000");
  }

  @Test
  @Tag("AC-S2-F16-003-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-PAY-02")
  void serializesWithdrawalAgainstFinanceConfirmation() throws Exception {
    var reviewer = sessions.staff("receipt-withdraw-finance", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("receipt-withdraw-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID claim = submit(owner, invoice, "40");
    var bankId = "FT-WITHDRAW-" + UUID.randomUUID();
    byte[] proof = pdf();
    var outcomes =
        race(
            () ->
                confirm(reviewer, claim, UUID.randomUUID(), bankId, "40", proof, "application/pdf"),
            () -> withdraw(owner, claim, UUID.randomUUID()));
    assertThat(outcomes.stream().map(MockHttpServletResponse::getStatus))
        .containsExactlyInAnyOrder(200, 409);
    boolean financeWon = outcomes.getFirst().getStatus() == 200;
    assertThat(summary(owner, invoice).path("outstandingVnd").asText())
        .isEqualTo(financeWon ? "60" : "100");
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM finance_payment_claim_decision WHERE claim_id=?",
                String.class,
                claim))
        .isEqualTo(financeWon ? "CONFIRMED" : "WITHDRAWN");
  }

  @Test
  @Tag("AC-S2-F16-004-01")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void publishesTheApprovedFinanceReceiptOperations() throws Exception {
    var path =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    var paths =
        Set.of(FINANCE_CLAIMS + "/{id}/confirm", RECEIPTS + "/{id}/bank-evidence", EXCEPTIONS);
    var expected =
        OpenApiContractSupport.retainPaths(json.readTree(Files.readString(path)), paths::contains);
    var actual =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json), paths::contains);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.parameters(actual))
        .isEqualTo(OpenApiContractSupport.parameters(expected));
  }

  private JsonNode summary(TestSessions.Session owner, UUID invoice) throws Exception {
    return data(read(INVOICES, owner), 200).path("items").values().stream()
        .filter(item -> item.path("id").asText().equals(invoice.toString()))
        .findFirst()
        .orElseThrow();
  }

  private UUID submit(TestSessions.Session actor, UUID invoice, String amount) throws Exception {
    var request =
        multipart(INVOICES + "/" + invoice + "/payment-claims")
            .part(
                file("evidence", "submitted.png", PNG, "image/png"),
                text("requestId", UUID.randomUUID().toString()),
                text("reportedDate", "2026-12-29"),
                text("reportedAmountVnd", amount),
                text("reportedReference", "SAME-SUBMITTED-REFERENCE"))
            .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    return UUID.fromString(
        data(mvc.perform(request).andReturn().getResponse(), 200).path("id").asText());
  }

  private MockHttpServletResponse confirm(
      TestSessions.Session actor,
      UUID claim,
      UUID requestId,
      String bankId,
      String amount,
      byte[] proof,
      String mediaType)
      throws Exception {
    var received = clock.instant().minusSeconds(1);
    var request =
        multipart(FINANCE_CLAIMS + "/" + claim + "/confirm")
            .part(
                file("bankExtract", "bank-proof.pdf", proof, mediaType),
                text("requestId", requestId.toString()),
                text("receivingAccountId", ACCOUNT.toString()),
                text("canonicalBankId", bankId),
                text("receivedDate", LocalDate.ofInstant(received, BUSINESS_ZONE).toString()),
                text("receivedAt", received.toString()),
                text("creditedCurrency", "VND"),
                text("creditedAmountVnd", amount))
            .cookie(new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private MockHttpServletResponse registerException(
      TestSessions.Session actor, UUID request, String bankId, LocalDate date, byte[] proof)
      throws Exception {
    return mvc.perform(
            multipart(EXCEPTIONS)
                .part(
                    file("bankExtract", "bank-proof.pdf", proof, "application/pdf"),
                    text("requestId", request.toString()),
                    text("kind", "UNCLAIMED"),
                    text("reason", "No claim on arrival"),
                    text("receivingAccountId", ACCOUNT.toString()),
                    text("receivedDate", date.toString()),
                    text("canonicalBankId", bankId),
                    text("creditedCurrency", "VND"),
                    text("creditedAmount", "25"))
                .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                .header("X-XSRF-TOKEN", CSRF))
        .andReturn()
        .getResponse();
  }

  private MockHttpServletResponse confirmExisting(
      TestSessions.Session actor, UUID claim, UUID request, UUID exception) throws Exception {
    return mvc.perform(
            post(FINANCE_CLAIMS + "/" + claim + "/confirm")
                .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                .header("X-XSRF-TOKEN", CSRF)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("requestId", request, "exceptionId", exception))))
        .andReturn()
        .getResponse();
  }

  private static MockPart file(String key, String name, byte[] content, String mediaType) {
    var part = new MockPart(key, name, content);
    part.getHeaders().setContentType(MediaType.parseMediaType(mediaType));
    return part;
  }

  private static byte[] pdf() throws Exception {
    try (var pdf = new PDDocument();
        var output = new ByteArrayOutputStream()) {
      pdf.addPage(new PDPage());
      pdf.save(output);
      return output.toByteArray();
    }
  }

  private static List<MockHttpServletResponse> race(
      Callable<MockHttpServletResponse> first, Callable<MockHttpServletResponse> second)
      throws Exception {
    var ready = new CountDownLatch(2);
    var start = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var results =
          List.of(first, second).stream()
              .map(command ->
                  executor.submit(() -> {
                    ready.countDown();
                    assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
                    return command.call();
                  }))
              .toList();
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      start.countDown();
      return List.of(
          results.get(0).get(20, TimeUnit.SECONDS), results.get(1).get(20, TimeUnit.SECONDS));
    }
  }

  private static MockPart text(String field, String value) {
    return new MockPart(field, value.getBytes(StandardCharsets.UTF_8));
  }

  private MockHttpServletResponse withdraw(TestSessions.Session actor, UUID claim, UUID requestId)
      throws Exception {
    return mvc.perform(
            post("/api/me/payment-claims/" + claim + "/withdraw")
                .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                .header("X-XSRF-TOKEN", CSRF)
                .contentType("application/json")
                .content(
                    json.writeValueAsString(java.util.Map.of("requestId", requestId.toString()))))
        .andReturn()
        .getResponse();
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
