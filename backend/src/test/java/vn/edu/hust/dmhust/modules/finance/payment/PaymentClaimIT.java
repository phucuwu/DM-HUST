package vn.edu.hust.dmhust.modules.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.CRC32;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialOutcomeFeed;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.support.VerifiedReceiptFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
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
class PaymentClaimIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String INVOICES = "/api/me/invoices";
  private static final String FINANCE_CLAIMS = "/api/finance/payment-claims";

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
  @Autowired FinancialOutcomeFeed outcomeFeed;
  @Autowired ManageNoticeHandler notices;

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

  private static final byte[] PNG =
      Base64.getDecoder()
          .decode(
              "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4//8/AAX+Av4N70a4AAAAAElFTkSuQmCC");
  private static final String CSRF = "f16-csrf-fixture";

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void replaysOwnSubmissionAndValidatesEvidence() throws Exception {
    var owner = approvedStudent("f16-claim-submit", "GRADUATED");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var requestId = UUID.randomUUID();
    var original = data(submit(owner, invoice, requestId, "25", null, png()), 200);
    assertThat(original.path("invoiceId").asText()).isEqualTo(invoice.toString());
    assertThat(original.path("status").asText()).isEqualTo("PENDING");
    assertThat(original.path("reportedAmountVnd").asText()).isEqualTo("25");
    assertThat(Instant.parse(original.path("submittedAt").asText())).isEqualTo(clock.instant());
    assertThat(data(submit(owner, invoice, requestId, "25", null, png()), 200)).isEqualTo(original);
    assertThat(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200))
        .isEqualTo(original);
    assertThat(submit(owner, invoice, requestId, "26", null, png()).getStatus()).isEqualTo(409);
    var distinct = data(submit(owner, invoice, UUID.randomUUID(), "26", null, png()), 200);
    assertThat(distinct.path("id").asText()).isNotEqualTo(original.path("id").asText());
    assertThat(submit(owner, invoice, UUID.randomUUID(), "25", null, png(), png()).getStatus())
        .isEqualTo(400);
    assertThat(submit(owner, invoice, UUID.randomUUID(), "25", null).getStatus()).isEqualTo(400);
    for (var amount : List.of("0", "-1", "1.5", "abc")) {
      assertThat(submit(owner, invoice, UUID.randomUUID(), amount, null, png()).getStatus())
          .isEqualTo(400);
    }
    assertThat(report(owner, invoice, UUID.randomUUID(), "2026-11-29", "25", " ", null, png()))
        .extracting(MockHttpServletResponse::getStatus)
        .isEqualTo(400);
    assertThat(
            report(owner, invoice, UUID.randomUUID(), "29/11/2026", "25", "BA-TEST", null, png()))
        .extracting(MockHttpServletResponse::getStatus)
        .isEqualTo(400);
    assertThat(
            submit(
                    owner,
                    invoice,
                    UUID.randomUUID(),
                    "25",
                    null,
                    new MockMultipartFile("evidence", "bad.png", "image/png", new byte[] {1, 2, 3}))
                .getStatus())
        .isEqualTo(400);
    assertThat(
            submit(
                    owner,
                    invoice,
                    UUID.randomUUID(),
                    "25",
                    null,
                    new MockMultipartFile(
                        "evidence", "bad.txt", "text/plain", new byte[] {1, 2, 3}))
                .getStatus())
        .isEqualTo(415);
    assertThat(
            submit(
                    owner,
                    invoice,
                    UUID.randomUUID(),
                    "25",
                    null,
                    new MockMultipartFile("evidence", "big.png", "image/png", new byte[5_242_881]))
                .getStatus())
        .isEqualTo(413);
    assertThat(submit(owner, invoice, UUID.randomUUID(), "25", null, encryptedPdf()).getStatus())
        .isEqualTo(400);
    assertThat(
            data(submit(owner, invoice, UUID.randomUUID(), "25", null, maximumPng()), 200)
                .path("status")
                .asText())
        .isEqualTo("PENDING");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_payment_claim WHERE invoice_id=?",
                Long.class,
                invoice))
        .isEqualTo(3L);
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM finance_payment_claim_evidence e
                  JOIN finance_payment_claim c ON c.id=e.id
                WHERE c.invoice_id=?
                """,
                Long.class,
                invoice))
        .isEqualTo(3L);
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void concurrentExactSubmissionsReturnTheSameClaim() throws Exception {
    var owner = approvedStudent("f16-claim-concurrent", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    Callable<MockHttpServletResponse> submit =
        () -> submit(owner, invoice, UUID.randomUUID(), "25", null, png());
    var responses = race(submit, submit);
    assertThat(data(responses.get(0), 200)).isEqualTo(data(responses.get(1), 200));
  }

  @Test
  @Tag("AC-S2-F16-003-02")
  @Tag("BR-S2-PAY-02")
  void keepsPendingAfterDueMidnight() throws Exception {
    var owner = approvedStudent("f16-claim-overdue", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var requestId = UUID.randomUUID();
    var original = data(submit(owner, invoice, requestId, "100", null, png()), 200);
    var before = data(read(INVOICES, owner), 200).path("items").get(0);
    assertThat(before.path("outstandingVnd").asText()).isEqualTo("100");
    assertThat(before.path("overdue").asBoolean()).isFalse();
    clock.set(Instant.parse("2027-02-01T16:59:59Z"));
    owner = reauthenticate(owner);
    assertThat(data(read(INVOICES, owner), 200).path("items").get(0).path("overdue").asBoolean())
        .isFalse();
    clock.set(Instant.parse("2027-02-01T17:00:00Z"));
    owner = reauthenticate(owner);
    var after = data(read(INVOICES, owner), 200).path("items").get(0);
    assertThat(after.path("outstandingVnd").asText()).isEqualTo("100");
    assertThat(after.path("netConfirmedVnd").asText()).isEqualTo("0");
    assertThat(after.path("overdue").asBoolean()).isTrue();
    var withdrawn = data(withdraw(owner, claimId(original), UUID.randomUUID()), 200);
    assertThat(withdrawn.path("status").asText()).isEqualTo("WITHDRAWN");
  }

  @Test
  @Tag("AC-S2-F16-003-03")
  @Tag("AC-S2-F16-003-05")
  @Tag("BR-S2-PAY-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void withdrawsOnlyAnOwnedPendingClaim() throws Exception {
    var owner = approvedStudent("f16-claim-withdraw", "STUDYING");
    var foreign = approvedStudent("f16-claim-outsider", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    assertThat(withdraw(foreign, claim, UUID.randomUUID()).getStatus()).isEqualTo(404);
    var requestId = UUID.randomUUID();
    var withdrawn = data(withdraw(owner, claim, requestId), 200);
    assertThat(withdrawn.path("status").asText()).isEqualTo("WITHDRAWN");
    assertThat(withdrawn.path("decisionAt").isString()).isTrue();
    assertThat(data(withdraw(owner, claim, requestId), 200)).isEqualTo(withdrawn);
    assertThat(withdraw(owner, claim, UUID.randomUUID()).getStatus()).isEqualTo(409);
    assertThat(
            data(read(INVOICES, owner), 200).path("items").get(0).path("outstandingVnd").asText())
        .isEqualTo("100");
  }

  @Test
  @Tag("AC-S2-F16-003-05")
  @Tag("BR-S2-PAY-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void concurrentWithdrawalsRecordOneDecision() throws Exception {
    var owner = approvedStudent("f16-claim-withdraw-race", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    Callable<MockHttpServletResponse> withdraw = () -> withdraw(owner, claim, UUID.randomUUID());
    var responses = race(withdraw, withdraw);
    assertThat(responses.stream().map(MockHttpServletResponse::getStatus))
        .containsExactlyInAnyOrder(200, 409);
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM finance_payment_claim_decision
                WHERE claim_id=? AND status='WITHDRAWN'
                """,
                Long.class,
                claim))
        .isOne();
  }

  @Test
  @Tag("AC-S2-F16-003-04")
  @Tag("AC-S2-F16-003-06")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  void linksNewClaimAndAcceptsAlreadySentTransfer() throws Exception {
    var owner = approvedStudent("f16-claim-linked", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var other = issue(owner, LocalDate.of(2026, 12, 1), 200);
    var originalId =
        claimId(data(submit(owner, invoice, UUID.randomUUID(), "20", null, png()), 200));
    var withdrawalId = UUID.randomUUID();
    var original = data(withdraw(owner, originalId, withdrawalId), 200);
    assertThat(submit(owner, other, UUID.randomUUID(), "20", originalId, png()).getStatus())
        .isEqualTo(404);
    tx.executeWithoutResult(status -> {
      guards.lock(Set.of(owner.accountId()));
      jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
      UUID leg = UUID.randomUUID();
      publication.publish(
          List.of(
              new PublicationWriteRepository.Posting(
                  leg,
                  invoice,
                  PublicationWriteRepository.Kind.RECEIPT,
                  BigInteger.valueOf(-100),
                  UUID.randomUUID(),
                  finance)),
          List.of(),
          issuedAt.plusSeconds(1));
      VerifiedReceiptFixtures.retain(jdbc, leg);
    });
    var settledBalances = data(read(INVOICES, owner), 200);
    var child = data(submit(owner, invoice, UUID.randomUUID(), "30", originalId, png()), 200);
    assertThat(claimId(child)).isNotEqualTo(originalId);
    assertThat(child.path("priorClaimId").asText()).isEqualTo(originalId.toString());
    assertThat(child.path("status").asText()).isEqualTo("PENDING");
    assertThat(data(withdraw(owner, originalId, withdrawalId), 200)).isEqualTo(original);

    jdbc.update(
        """
        INSERT INTO finance_payment_claim_decision(claim_id,status,decided_at,decided_by,permitted_reason)
        VALUES (?,'REJECTED',?,?,'Synthetic review reason')
        """,
        claimId(child),
        Timestamp.from(clock.instant()),
        finance);
    var afterRejection =
        data(submit(owner, invoice, UUID.randomUUID(), "35", claimId(child), png()), 200);
    assertThat(afterRejection.path("priorClaimId").asText()).isEqualTo(claimId(child).toString());
    assertThat(afterRejection.path("status").asText()).isEqualTo("PENDING");
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM finance_payment_claim_decision WHERE claim_id=?",
                String.class,
                claimId(child)))
        .isEqualTo("REJECTED");
    assertThat(data(read(INVOICES, owner), 200)).isEqualTo(settledBalances);
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void databaseEnforcesPrivateEvidenceAndImmutableClaimHistory() throws Exception {
    var owner = approvedStudent("f16-claim-history", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO finance_payment_claim_evidence(id,content_type,content) VALUES (?,'text/plain',?)",
                UUID.randomUUID(),
                new byte[] {1}))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_payment_claim_evidence_type");
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO finance_payment_claim_evidence(id,content_type,content) VALUES (?,'image/png',NULL)",
                UUID.randomUUID()))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("null value in column \"content\"");
    var anotherInvoice = issue(owner, LocalDate.of(2026, 10, 1), 100);
    assertThatThrownBy(() ->
            jdbc.update(
                """
                WITH evidence AS (
                  INSERT INTO finance_payment_claim_evidence(id,content_type,content)
                  VALUES (?,'image/png',?) RETURNING id
                )
                INSERT INTO finance_payment_claim(id,invoice_id,prior_claim_id,reported_date,
                  reported_amount_vnd,reported_reference,submitted_at)
                SELECT id,?,?,DATE '2026-11-30',25,'different invoice',CURRENT_TIMESTAMP FROM evidence
                """,
                UUID.randomUUID(),
                PNG,
                anotherInvoice,
                claim))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("fk_payment_claim_prior_invoice");
    assertThatThrownBy(() ->
            jdbc.update(
                "UPDATE finance_payment_claim SET reported_reference='changed' WHERE id=?", claim))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("Finance history is append-only");
    var terminal = data(withdraw(owner, claim, UUID.randomUUID()), 200);
    assertThat(terminal.path("status").asText()).isEqualTo("WITHDRAWN");
    assertThatThrownBy(() ->
            jdbc.update(
                """
                INSERT INTO finance_payment_claim_decision(claim_id,status,decided_at,decided_by)
                VALUES (?,'CONFIRMED',CURRENT_TIMESTAMP,?)
                """,
                claim,
                finance))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("finance_payment_claim_decision_pkey");
    assertThatThrownBy(
            () -> jdbc.update("DELETE FROM finance_payment_claim_decision WHERE claim_id=?", claim))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("Finance history is append-only");
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("AC-S2-F16-001-04")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-NOT-02")
  void hidesForeignClaimAndAttachment() throws Exception {
    var owner = approvedStudent("f16-claim-private", "STUDYING");
    var outsider = approvedStudent("f16-claim-foreign", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var absent = submit(outsider, UUID.randomUUID(), UUID.randomUUID(), "25", null, png());
    var forbidden = submit(outsider, invoice, UUID.randomUUID(), "25", null, png());
    assertScopedNotFound(forbidden, absent);
    var id = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    var path = "/api/me/payment-claims/" + id + "/evidence";
    var file = read(path, owner);
    assertThat(file.getStatus()).isEqualTo(200);
    assertThat(file.getContentType()).isEqualTo("image/png");
    assertThat(file.getContentAsByteArray()).isEqualTo(PNG);
    assertThat(file.getHeader("Cache-Control")).contains("no-store");
    assertThat(file.getHeader("Content-Disposition")).startsWith("attachment");
    assertThat(file.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertScopedNotFound(
        read(path, outsider),
        read("/api/me/payment-claims/" + UUID.randomUUID() + "/evidence", outsider));
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("AC-S2-F16-003-05")
  @Tag("AC-S2-F16-001-04")
  @Tag("BR-S2-PAY-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-NOT-02")
  void publishesAgreedClaimOperationsAndResponses() throws Exception {
    var contract =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    var paths =
        Set.of(
            INVOICES + "/{id}/payment-claims",
            "/api/me/payment-claims/{id}/withdraw",
            "/api/me/payment-claims/{id}/evidence");
    var expected =
        OpenApiContractSupport.retainPaths(
            json.readTree(Files.readString(contract)), paths::contains);
    var actual =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json), paths::contains);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.requestFields(actual))
        .isEqualTo(OpenApiContractSupport.requestFields(expected));
    assertThat(OpenApiContractSupport.requestRequiredFields(actual))
        .isEqualTo(OpenApiContractSupport.requestRequiredFields(expected));

    var submitPath = INVOICES + "/{id}/payment-claims";
    var withdrawPath = "/api/me/payment-claims/{id}/withdraw";
    var multipart = "/requestBody/content/multipart~1form-data/schema";
    var actualForm =
        OpenApiContractSupport.resolveSchema(
            actual, actual.path("paths").path(submitPath).path("post").at(multipart));
    var expectedForm =
        OpenApiContractSupport.resolveSchema(
            expected, expected.path("paths").path(submitPath).path("post").at(multipart));
    assertSchemaFields(actual, actualForm, expected, expectedForm);
    assertThat(actualForm.at("/properties/reportedAmountVnd/pattern"))
        .isEqualTo(expectedForm.at("/properties/reportedAmountVnd/pattern"));
    assertThat(actualForm.at("/properties/evidence/format").asText()).isEqualTo("binary");
    var parameters = OpenApiContractSupport.parameters(actual);
    for (String path : List.of(submitPath, withdrawPath)) {
      assertThat(parameters.get("POST " + path)).containsEntry("X-XSRF-TOKEN", "header:string");
      var actualClaim = OpenApiContractSupport.responseDataSchema(actual, "POST " + path, "200");
      var expectedClaim =
          OpenApiContractSupport.responseDataSchema(expected, "POST " + path, "200");
      assertSchemaFields(actual, actualClaim, expected, expectedClaim);
      assertThat(actualClaim.at("/properties/reportedAmountVnd/pattern"))
          .isEqualTo(expectedClaim.at("/properties/reportedAmountVnd/pattern"));
    }
  }

  private static void assertSchemaFields(
      JsonNode actual, JsonNode actualSchema, JsonNode expected, JsonNode expectedSchema) {
    assertThat(OpenApiContractSupport.schemaProperties(actual, actualSchema))
        .isEqualTo(OpenApiContractSupport.schemaProperties(expected, expectedSchema));
    assertThat(OpenApiContractSupport.requiredProperties(actual, actualSchema))
        .isEqualTo(OpenApiContractSupport.requiredProperties(expected, expectedSchema));
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("AC-S2-F16-004-05")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  @Tag("BR-S2-PAY-02")
  void listsOnlyPendingClaimsAcrossBuildingsWithStablePaging() throws Exception {
    var latest =
        jdbc.queryForObject("SELECT max(submitted_at) FROM finance_payment_claim", Timestamp.class);
    if (latest != null && !clock.instant().isAfter(latest.toInstant())) {
      clock.set(latest.toInstant().plusSeconds(1));
    }
    var reviewer = sessions.staff("f16-queue-finance", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("f16-queue-first", "STUDYING");
    var other = approvedStudent("f16-queue-second", "GRADUATED");
    var firstInvoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var secondInvoice = issue(other, LocalDate.of(2026, 11, 1), 100);
    long baseline =
        jdbc.queryForObject(
            """
            SELECT count(*) FROM finance_payment_claim c
            WHERE NOT EXISTS (SELECT 1 FROM finance_payment_claim_decision d WHERE d.claim_id=c.id)
            """,
            Long.class);
    var first = data(submit(owner, firstInvoice, UUID.randomUUID(), "11", null, png()), 200);
    var second = data(submit(other, secondInvoice, UUID.randomUUID(), "22", null, png()), 200);
    assertThat(first.path("submittedAt")).isEqualTo(second.path("submittedAt"));
    var withdrawn =
        claimId(data(submit(owner, firstInvoice, UUID.randomUUID(), "33", null, png()), 200));
    data(withdraw(owner, withdrawn, UUID.randomUUID()), 200);
    var rejected =
        claimId(data(submit(owner, firstInvoice, UUID.randomUUID(), "44", null, png()), 200));
    var confirmed =
        claimId(data(submit(owner, firstInvoice, UUID.randomUUID(), "55", null, png()), 200));
    jdbc.update(
        """
        INSERT INTO finance_payment_claim_decision(claim_id,status,decided_at,decided_by,permitted_reason)
        VALUES (?,'REJECTED',?,?,'Synthetic review reason'), (?,'CONFIRMED',?,?,NULL)
        """,
        rejected,
        Timestamp.from(clock.instant()),
        finance,
        confirmed,
        Timestamp.from(clock.instant()),
        finance);

    var pageZero = data(read(FINANCE_CLAIMS + "?page=0&size=1", reviewer), 200);
    var pageOne = data(read(FINANCE_CLAIMS + "?page=1&size=1", reviewer), 200);
    var actualFirst = pageZero.path("items").get(0);
    var actualSecond = pageOne.path("items").get(0);
    assertThat(List.of(claimId(actualFirst).toString(), claimId(actualSecond).toString()))
        .containsExactlyElementsOf(
            List.of(claimId(first).toString(), claimId(second).toString()).stream()
                .sorted()
                .toList());
    for (var item : List.of(actualFirst, actualSecond)) {
      boolean fromFirstInvoice = claimId(item).equals(claimId(first));
      var submitted = fromFirstInvoice ? first : second;
      assertThat(item.path("studentAccountId").asText())
          .isEqualTo((fromFirstInvoice ? owner : other).accountId().toString());
      assertThat(item.path("status").asText()).isEqualTo("PENDING");
      assertThat(item.path("invoiceId")).isEqualTo(submitted.path("invoiceId"));
      assertThat(item.path("reportedAmountVnd")).isEqualTo(submitted.path("reportedAmountVnd"));
      assertThat(item.path("reportedReference")).isEqualTo(submitted.path("reportedReference"));
      assertThat(item.path("decisionAt").isNull()).isTrue();
      assertThat(item.path("permittedReason").isNull()).isTrue();
      assertThat(item.has("evidence")).isFalse();
    }
    assertThat(pageZero.path("totalElements").asLong()).isEqualTo(baseline + 2);
    assertThat(pageOne.path("totalElements").asLong()).isEqualTo(baseline + 2);
    var deep = data(read(FINANCE_CLAIMS + "?page=999&size=1", reviewer), 200);
    assertThat(deep.path("items").isArray()).isTrue();
    assertThat(deep.path("items").size()).isZero();
    assertThat(deep.path("page").asInt()).isEqualTo(999);
    assertThat(deep.path("size").asInt()).isEqualTo(1);
    assertThat(deep.path("totalElements").asLong()).isEqualTo(baseline + 2);
    assertThat(deep.path("totalPages").asLong()).isEqualTo(baseline + 2);
    for (var query : List.of("?page=-1", "?size=0", "?size=101", "?sort=reportedAmountVnd,asc")) {
      assertThat(read(FINANCE_CLAIMS + query, reviewer).getStatus()).isEqualTo(400);
    }
    assertThat(
            data(read(INVOICES, owner), 200).path("items").get(0).path("outstandingVnd").asText())
        .isEqualTo("100");
    assertThat(
            data(read(INVOICES, other), 200).path("items").get(0).path("netConfirmedVnd").asText())
        .isEqualTo("0");
  }

  @Test
  @Tag("AC-S2-F16-004-05")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  @Tag("BR-S2-PAY-02")
  void downloadsSubmittedEvidenceOnlyWithCurrentFinanceAccess() throws Exception {
    var reviewer = sessions.staff("f16-queue-evidence-finance", RoleCode.FINANCE_STAFF);
    var administrator = sessions.staff("f16-queue-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    var owner = approvedStudent("f16-queue-evidence-owner", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    var path = FINANCE_CLAIMS + "/" + claim + "/evidence";
    var missingPath = FINANCE_CLAIMS + "/" + UUID.randomUUID() + "/evidence";
    var file = read(path, reviewer);
    assertThat(file.getStatus()).isEqualTo(200);
    assertThat(file.getContentType()).isEqualTo("image/png");
    assertThat(file.getContentAsByteArray()).isEqualTo(PNG);
    assertThat(file.getHeader("Cache-Control")).contains("no-store");
    assertThat(file.getHeader("Content-Disposition")).startsWith("attachment");
    assertThat(file.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(
            data(read(INVOICES, owner), 200).path("items").get(0).path("outstandingVnd").asText())
        .isEqualTo("100");
    var missing = read(missingPath, reviewer);
    assertThat(missing.getStatus()).isEqualTo(404);
    assertThat(missing.getContentType()).startsWith("application/json");
    assertThat(missing.getContentAsString())
        .doesNotContain("image/png", Base64.getEncoder().encodeToString(PNG));
    assertThat(read(FINANCE_CLAIMS + "/invalid-uuid/evidence", reviewer).getStatus())
        .isEqualTo(400);

    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        reviewer.accountId());
    for (var actor : List.of(owner, administrator, reviewer)) {
      assertThat(read(FINANCE_CLAIMS, actor).getStatus()).isEqualTo(403);
      var denied = read(path, actor);
      assertThat(denied.getStatus()).isEqualTo(403);
      assertThat(denied.getContentAsString())
          .isEqualTo(read(missingPath, actor).getContentAsString());
      assertThat(denied.getContentType()).startsWith("application/json");
    }
    assertThat(read(FINANCE_CLAIMS, null).getStatus()).isEqualTo(401);
    assertThat(read(path, null).getStatus()).isEqualTo(401);
  }

  @Test
  @Tag("AC-S2-F16-004-05")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  @Tag("BR-S2-PAY-02")
  void publishesAgreedFinanceClaimReadOperationsAndResponses() throws Exception {
    var contract =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    var evidencePath = FINANCE_CLAIMS + "/{id}/evidence";
    var paths = Set.of(FINANCE_CLAIMS, evidencePath);
    var expected =
        OpenApiContractSupport.retainPaths(
            json.readTree(Files.readString(contract)), paths::contains);
    var actual =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json), paths::contains);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.queryAndPathParameters(actual))
        .isEqualTo(OpenApiContractSupport.queryAndPathParameters(expected));
    var pagePointer = "/responses/200/content/application~1json/schema";
    var actualEnvelope = actual.path("paths").path(FINANCE_CLAIMS).path("get").at(pagePointer);
    var expectedEnvelope = expected.path("paths").path(FINANCE_CLAIMS).path("get").at(pagePointer);
    var actualPage =
        OpenApiContractSupport.resolveSchema(actual, actualEnvelope).at("/properties/data");
    var expectedPage =
        OpenApiContractSupport.resolveSchema(expected, expectedEnvelope).at("/properties/data");
    assertClaimProperties(actual, actualPage, expected, expectedPage);
    assertClaimProperties(
        actual,
        OpenApiContractSupport.resolveSchema(actual, actualPage).at("/properties/items/items"),
        expected,
        OpenApiContractSupport.resolveSchema(expected, expectedPage).at("/properties/items/items"));
    var downloadPointer = "/responses/200/content";
    var actualMedia = actual.path("paths").path(evidencePath).path("get").at(downloadPointer);
    var expectedMedia = expected.path("paths").path(evidencePath).path("get").at(downloadPointer);
    assertThat(actualMedia.propertyNames())
        .containsExactlyInAnyOrderElementsOf(expectedMedia.propertyNames());
    for (String media : expectedMedia.propertyNames()) {
      assertThat(actualMedia.path(media).at("/schema/format"))
          .isEqualTo(expectedMedia.path(media).at("/schema/format"));
    }
  }

  private static void assertClaimProperties(
      JsonNode actual, JsonNode actualSchema, JsonNode expected, JsonNode expectedSchema) {
    assertThat(OpenApiContractSupport.schemaProperties(actual, actualSchema))
        .isEqualTo(OpenApiContractSupport.schemaProperties(expected, expectedSchema));
    assertThat(OpenApiContractSupport.requiredProperties(actual, actualSchema))
        .isEqualTo(OpenApiContractSupport.requiredProperties(expected, expectedSchema));
  }

  @Test
  @Tag("AC-S2-F16-004-02")
  @Tag("AC-S2-F16-004-06")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-PAY-02")
  void rejectsOnlyPendingClaimsAndKeepsPostedBalance() throws Exception {
    var reviewer = sessions.staff("f16-reject-finance", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("f16-reject-owner", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    var before = data(read(INVOICES, owner), 200);
    long pending = data(read(FINANCE_CLAIMS, reviewer), 200).path("totalElements").asLong();
    var request = UUID.randomUUID();
    var result = data(reject(reviewer, claim, request, "Unmatched transfer", true), 200);
    assertThat(result.at("/claim/status").asText()).isEqualTo("REJECTED");
    assertThat(result.at("/claim/permittedReason").asText()).isEqualTo("Unmatched transfer");
    assertThat(result.path("activePostingId").isNull()).isTrue();
    assertThat(result.path("receiptId").isNull()).isTrue();
    assertThat(data(reject(reviewer, claim, request, "Unmatched transfer", true), 200))
        .isEqualTo(result);
    assertThat(reject(reviewer, claim, request, "Changed reason", true).getStatus()).isEqualTo(409);
    assertThat(reject(reviewer, claim, UUID.randomUUID(), "Another decision", true).getStatus())
        .isEqualTo(409);
    assertThat(data(read(FINANCE_CLAIMS, reviewer), 200).path("totalElements").asLong())
        .isEqualTo(pending - 1);
    assertThat(data(read(INVOICES, owner), 200)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F16-004-06")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-PAY-02")
  void checksRejectPermissionAndValidatesReason() throws Exception {
    var reviewer = sessions.staff("f16-reject-guard", RoleCode.FINANCE_STAFF);
    var admin = sessions.staff("f16-reject-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    var owner = approvedStudent("f16-reject-denied", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    assertThat(reject(null, claim, UUID.randomUUID(), "Synthetic reason", true).getStatus())
        .isEqualTo(401);
    for (var denied : List.of(admin, owner)) {
      assertThat(reject(denied, claim, UUID.randomUUID(), "Synthetic reason", true).getStatus())
          .isEqualTo(403);
    }
    assertThat(reject(reviewer, claim, UUID.randomUUID(), "Synthetic reason", false).getStatus())
        .isEqualTo(403);
    assertThat(reject(reviewer, claim, UUID.randomUUID(), "  ", true).getStatus()).isEqualTo(400);
    assertThat(
            reject(reviewer, UUID.randomUUID(), UUID.randomUUID(), "Missing claim", true)
                .getStatus())
        .isEqualTo(404);
    assertThat(data(withdraw(owner, claim, UUID.randomUUID()), 200).path("status").asText())
        .isEqualTo("WITHDRAWN");
  }

  @Test
  @Tag("AC-S2-F16-006-02")
  @Tag("AC-S2-F16-004-06")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-PAY-02")
  @Tag("BR-S2-NOT-02")
  void publishesOneOwnerSafeRejectionNotice() throws Exception {
    var reviewer = sessions.staff("f16-reject-publisher", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("f16-reject-notice", "STUDYING");
    var other = approvedStudent("f16-reject-other", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    long cursor = outcomeFeed.readAfter(0, 100).highestPosition();
    var request = UUID.randomUUID();
    String reason = "Synthetic private reason";
    data(reject(reviewer, claim, request, reason, true), 200);
    data(reject(reviewer, claim, request, reason, true), 200);
    assertThat(outcomeFeed.readAfter(cursor, 100).events())
        .singleElement()
        .satisfies(event -> {
          assertThat(event.kind()).isEqualTo("PAYMENT_CLAIM_REJECTED");
          assertThat(event.studentAccountId()).isEqualTo(owner.accountId());
          assertThat(event.recordRef()).isEqualTo(claim.toString());
          assertThat(json.writeValueAsString(event)).doesNotContain(reason);
        });
    notices.poll(NoticeSource.FINANCE, 100);
    notices.poll(NoticeSource.FINANCE, 100);
    var inbox = data(read("/api/me/notices", owner), 200).path("items");
    assertThat(
            inbox.values().stream()
                .filter(item -> item.path("kind").asText().equals("PAYMENT_CLAIM_REJECTED")))
        .singleElement()
        .satisfies(item -> {
          assertThat(item.path("recordRef").asText()).isEqualTo(claim.toString());
          assertThat(item.toString()).doesNotContain(reason);
        });
    assertThat(data(read("/api/me/notices", other), 200).toString())
        .doesNotContain(claim.toString());
  }

  @Test
  @Tag("AC-S2-F16-004-06")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-PAY-02")
  void serializesWithdrawalAgainstRejection() throws Exception {
    var reviewer = sessions.staff("f16-reject-racer", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("f16-reject-withdraw-race", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    var before = data(read(INVOICES, owner), 200);
    var cursor = outcomeFeed.readAfter(0, 100).highestPosition();
    var results =
        race(
            () -> reject(reviewer, claim, UUID.randomUUID(), "No match", true),
            () -> withdraw(owner, claim, UUID.randomUUID()));
    assertThat(results.stream().map(MockHttpServletResponse::getStatus))
        .containsExactlyInAnyOrder(200, 409);
    boolean rejectionWon = results.get(0).getStatus() == 200;
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM finance_payment_claim_decision WHERE claim_id=?",
                String.class,
                claim))
        .isEqualTo(rejectionWon ? "REJECTED" : "WITHDRAWN");
    assertThat(outcomeFeed.readAfter(cursor, 100).events()).hasSize(rejectionWon ? 1 : 0);
    assertThat(data(read(INVOICES, owner), 200)).isEqualTo(before);
  }

  private MockHttpServletResponse reject(
      TestSessions.Session actor, UUID claim, UUID request, String reason, boolean csrf)
      throws Exception {
    var command =
        post(FINANCE_CLAIMS + "/" + claim + "/reject")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("requestId", request, "reason", reason)));
    if (actor != null) command.cookie(actor.cookie());
    if (csrf) command.cookie(new Cookie("XSRF-TOKEN", CSRF)).header("X-XSRF-TOKEN", CSRF);
    return mvc.perform(command).andReturn().getResponse();
  }

  @Test
  @Tag("AC-S2-F16-004-06")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-PAY-02")
  void rollsBackRejectionWhenNoticePublicationFails() throws Exception {
    var reviewer = sessions.staff("f16-reject-rollback", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("f16-reject-rollback-owner", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var claim = claimId(data(submit(owner, invoice, UUID.randomUUID(), "25", null, png()), 200));
    var request = UUID.randomUUID();
    long audits =
        jdbc.queryForObject(
            "SELECT count(*) FROM audit_event WHERE target_id=?", Long.class, claim.toString());
    long cursor = outcomeFeed.readAfter(0, 100).highestPosition();
    jdbc.execute(
        "ALTER TABLE finance_outcome ADD CONSTRAINT f16_test_reject_rollback "
            + "CHECK (record_ref <> '"
            + claim
            + "') NOT VALID");
    try {
      assertThat(reject(reviewer, claim, request, "No match", true).getStatus()).isEqualTo(500);
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_payment_claim_decision WHERE claim_id=?",
                  Long.class,
                  claim))
          .isZero();
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM audit_event WHERE target_id=?",
                  Long.class,
                  claim.toString()))
          .isEqualTo(audits);
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_request WHERE actor_id=? AND request_id=?",
                  Long.class,
                  reviewer.accountId(),
                  request))
          .isZero();
      assertThat(outcomeFeed.readAfter(cursor, 100).events()).isEmpty();
    } finally {
      jdbc.execute("ALTER TABLE finance_outcome DROP CONSTRAINT f16_test_reject_rollback");
    }
    assertThat(
            data(reject(reviewer, claim, request, "No match", true), 200)
                .at("/claim/status")
                .asText())
        .isEqualTo("REJECTED");
    assertThat(outcomeFeed.readAfter(cursor, 100).events()).hasSize(1);
  }

  private static void assertScopedNotFound(
      MockHttpServletResponse foreign, MockHttpServletResponse absent) throws Exception {
    assertThat(foreign.getStatus()).isEqualTo(404);
    assertThat(absent.getStatus()).isEqualTo(404);
    assertThat(foreign.getContentAsString()).isEqualTo(absent.getContentAsString());
  }

  private static UUID claimId(JsonNode claim) {
    return UUID.fromString(claim.path("id").asText());
  }

  private static MockMultipartFile png() {
    return new MockMultipartFile("evidence", "receipt.png", "image/png", PNG);
  }

  private static MockMultipartFile maximumPng() {
    int maximum = 5_242_880;
    int endChunkStart = PNG.length - 12;
    byte[] text = new byte[maximum - PNG.length - 12];
    Arrays.fill(text, (byte) 'x');
    text[0] = 'K';
    text[1] = 0;
    byte[] type = "tEXt".getBytes(StandardCharsets.US_ASCII);
    var crc = new CRC32();
    crc.update(type);
    crc.update(text);
    byte[] content =
        ByteBuffer.allocate(maximum)
            .put(PNG, 0, endChunkStart)
            .putInt(text.length)
            .put(type)
            .put(text)
            .putInt((int) crc.getValue())
            .put(PNG, endChunkStart, PNG.length - endChunkStart)
            .array();
    return new MockMultipartFile("evidence", "large-valid.png", "image/png", content);
  }

  private static MockMultipartFile encryptedPdf() throws Exception {
    try (var pdf = new PDDocument();
        var output = new ByteArrayOutputStream()) {
      pdf.addPage(new PDPage());
      pdf.protect(
          new StandardProtectionPolicy("test-owner", "test-reader", new AccessPermission()));
      pdf.save(output);
      return new MockMultipartFile(
          "evidence", "locked.pdf", "application/pdf", output.toByteArray());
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

  private MockHttpServletResponse submit(
      TestSessions.Session actor,
      UUID invoice,
      UUID requestId,
      String amount,
      UUID prior,
      MockMultipartFile... files)
      throws Exception {
    return report(actor, invoice, requestId, "2026-11-29", amount, "BA-TEST-REF", prior, files);
  }

  private MockHttpServletResponse report(
      TestSessions.Session actor,
      UUID invoice,
      UUID requestId,
      String date,
      String amount,
      String reference,
      UUID prior,
      MockMultipartFile... files)
      throws Exception {
    var request = multipart(INVOICES + "/" + invoice + "/payment-claims");
    for (var file : files) {
      var part = new MockPart(file.getName(), file.getOriginalFilename(), file.getBytes());
      part.getHeaders().setContentType(MediaType.parseMediaType(file.getContentType()));
      request.part(part);
    }
    request
        .part(
            text("requestId", requestId.toString()),
            text("reportedDate", date),
            text("reportedAmountVnd", amount),
            text("reportedReference", reference))
        .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
        .header("X-XSRF-TOKEN", CSRF);
    if (prior != null) request.part(text("priorClaimId", prior.toString()));
    return mvc.perform(request).andReturn().getResponse();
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

  private TestSessions.Session reauthenticate(TestSessions.Session actor) {
    var email =
        jdbc.queryForObject(
            "SELECT login_email FROM user_account WHERE id=?", String.class, actor.accountId());
    var session = signIn.signIn(email, TestSessions.PASSWORD);
    return new TestSessions.Session(
        session.accountId(),
        session.sessionId(),
        new Cookie("access_token", codec.encode(session.accountId(), session.sessionId())));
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
