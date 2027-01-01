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
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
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
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentHistoryReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.AdjustmentWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.EvidenceWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.SourceCorrectionWriteRepository;
import vn.edu.hust.dmhust.modules.finance.support.VerifiedReceiptFixtures;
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
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String INVOICES = "/api/me/invoices";
  private static final String HISTORY_CSRF = "f16-history-csrf";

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
  @Autowired AdjustmentWriteRepository adjustments;
  @Autowired EvidenceWriteRepository evidence;
  @Autowired SourceCorrectionWriteRepository adjustmentOrigins;
  @Autowired PaymentHistoryReadRepository histories;
  @Autowired PostedBalanceQuery balances;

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
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-NOT-02")
  void exposesAllReviewedPaymentOperations() throws Exception {
    var contract =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    var expected = json.readTree(Files.readString(contract));
    var live =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json),
            path -> expected.path("paths").has(path));
    assertThat(OpenApiContractSupport.operations(expected)).hasSize(18);
    assertThat(OpenApiContractSupport.operations(live))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(live))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.queryAndPathParameters(live))
        .isEqualTo(OpenApiContractSupport.queryAndPathParameters(expected));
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
      UUID leg = UUID.randomUUID();
      publication.publish(
          List.of(
              new PublicationWriteRepository.Posting(
                  leg,
                  first,
                  PublicationWriteRepository.Kind.RECEIPT,
                  BigInteger.valueOf(-20),
                  UUID.randomUUID(),
                  finance)),
          List.of(),
          issuedAt.plusSeconds(1));
      VerifiedReceiptFixtures.retain(jdbc, leg);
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
    var actual = OpenApiContractSupport.retainPaths(generated, INVOICES::equals);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.queryAndPathParameters(actual))
        .isEqualTo(OpenApiContractSupport.queryAndPathParameters(expected));
  }

  @Test
  @Tag("AC-S2-F16-001-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-PAY-02")
  void listsOwnIssuedHistoryAfterCheckout() throws Exception {
    var owner = approvedStudent("f16-history-graduate", "GRADUATED");
    checkedOut(owner);
    var foreign = approvedStudent("f16-history-other", "STUDYING");
    var reviewer = sessions.staff("f16-history-reviewer", RoleCode.FINANCE_STAFF);
    UUID oldInvoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID latest = issue(owner, LocalDate.of(2026, 12, 1), 200);
    UUID foreignInvoice = issue(foreign, LocalDate.of(2026, 12, 1), 300);
    UUID account = historyReceivingAccount();
    String bankCode = "FT-HISTORY-" + UUID.randomUUID();
    UUID ownClaim = historyClaim(owner, oldInvoice, "30");
    UUID foreignClaim = historyClaim(foreign, foreignInvoice, "30");
    var bankPosting = postHistoryReceipt(reviewer, account, foreignClaim, bankCode);
    var correction =
        data(
            historyCommand(
                "/api/finance/postings/"
                    + bankPosting.path("activePostingId").asText()
                    + "/correct",
                reviewer,
                Map.of(
                    "requestId",
                    UUID.randomUUID(),
                    "reason",
                    "Wrong invoice",
                    "targetClaimId",
                    ownClaim)),
            200);
    UUID pending = historyClaim(owner, oldInvoice, "15");
    var adjustment = adjustHistoryInvoice(owner.accountId(), oldInvoice, LocalDate.of(2026, 11, 1));

    var detail = data(read(INVOICES + "/" + oldInvoice, owner), 200);
    assertThat(detail.path("id").asText()).isEqualTo(oldInvoice.toString());
    assertThat(detail.path("invoiceReference").asText()).isNotBlank();
    assertThat(Instant.parse(detail.path("issuedAt").asText())).isEqualTo(issuedAt);
    assertThat(detail.path("dueDate").asText()).isEqualTo("2027-02-01");
    assertThat(detail.path("settlement").asText()).isEqualTo("PARTIALLY_PAID");
    assertThat(detail.path("originalVnd").asText()).isEqualTo("100");
    assertThat(detail.path("adjustedVnd").asText()).isEqualTo("90");
    assertThat(detail.path("netConfirmedVnd").asText()).isEqualTo("30");
    assertThat(detail.path("outstandingVnd").asText()).isEqualTo("60");
    assertThat(detail.path("creditVnd").asText()).isEqualTo("0");
    assertThat(detail.path("overdue").asBoolean()).isFalse();
    assertThat(detail.path("lines").values())
        .singleElement()
        .satisfies(line -> {
          assertThat(line.path("label").asText()).isNotBlank();
          assertThat(line.path("amountVnd").asText()).isEqualTo("100");
        });
    assertThat(detail.path("adjustments").isArray()).isTrue();
    assertThat(detail.path("adjustments").values())
        .singleElement()
        .satisfies(record -> {
          assertThat(record.path("id").asText()).isEqualTo(adjustment.id().toString());
          assertThat(Instant.parse(record.path("postedAt").asText()))
              .isEqualTo(adjustment.postedAt());
          assertThat(record.path("deltaVnd").asText()).isEqualTo("-10");
          assertThat(record.path("reason").asText()).isEqualTo(adjustment.reason());
        });
    assertThat(detail.toString())
        .doesNotContain(adjustment.sourceCorrectionId().toString(), "Private adjustment evidence");
    assertThat(detail.path("postings").values())
        .singleElement()
        .satisfies(posting -> {
          assertThat(posting.path("kind").asText()).isEqualTo("CORRECTED_POSTING");
          assertThat(posting.path("id")).isEqualTo(correction.path("correctedPostingId"));
          assertThat(posting.path("priorPostingId").isNull()).isTrue();
          assertThat(posting.path("postedAt").asText()).isNotBlank();
        });
    assertThat(detail.path("claims").values().stream().map(claim -> claim.path("id").asText()))
        .containsExactlyInAnyOrder(ownClaim.toString(), pending.toString());
    assertThat(detail.path("claims").values().stream().map(claim -> claim.path("status").asText()))
        .containsExactlyInAnyOrder("CONFIRMED", "PENDING");
    assertThat(detail.toString())
        .doesNotContain(
            foreignInvoice.toString(),
            foreignClaim.toString(),
            foreign.accountId().toString(),
            bankPosting.path("activePostingId").asText(),
            bankPosting.path("receiptId").asText(),
            bankCode);

    var expectedOrder = List.of(oldInvoice, latest).stream().map(UUID::toString).sorted().toList();
    for (int page = 0; page < expectedOrder.size(); page++) {
      var result = data(read(INVOICES + "?sort=issuedAt,desc&size=1&page=" + page, owner), 200);
      assertThat(result.path("totalElements").asInt()).isEqualTo(2);
      assertThat(result.path("items").size()).isOne();
      assertThat(result.path("items").get(0).path("id").asText())
          .isEqualTo(expectedOrder.get(page));
    }
    var latestDetail = data(read(INVOICES + "/" + latest, owner), 200);
    assertThat(latestDetail.path("outstandingVnd").asText()).isEqualTo("200");
    assertThat(latestDetail.path("claims").values()).isEmpty();

    var contract =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    String detailPath = INVOICES + "/{id}";
    var expected =
        OpenApiContractSupport.retainPaths(
            json.readTree(Files.readString(contract)), detailPath::equals);
    var actual =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json), detailPath::equals);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.queryAndPathParameters(actual))
        .isEqualTo(OpenApiContractSupport.queryAndPathParameters(expected));
  }

  @Test
  @Tag("AC-S2-F16-001-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-NOT-02")
  void hidesForeignAndMissingReferences() throws Exception {
    var owner = approvedStudent("f16-private-history", "STUDYING");
    var foreign = approvedStudent("f16-history-observer", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    String resource = INVOICES + "/" + invoice;
    var hidden = read(resource, foreign);
    var absent = read(INVOICES + "/" + UUID.randomUUID(), foreign);
    assertThat(hidden.getStatus()).isEqualTo(404);
    assertThat(absent.getStatus()).isEqualTo(404);
    assertThat(hidden.getContentAsString()).isEqualTo(absent.getContentAsString());
    assertThat(hidden.getContentAsString())
        .doesNotContain(invoice.toString(), owner.accountId().toString());
    assertThat(data(read(INVOICES, foreign), 200).path("items").values()).isEmpty();
    assertThat(read(resource, sessions.student("f16-history-incomplete")).getStatus())
        .isEqualTo(403);
    assertThat(
            read(resource, sessions.staff("f16-history-admin", RoleCode.SYSTEM_ADMINISTRATOR))
                .getStatus())
        .isEqualTo(403);
    assertThat(read(resource, null).getStatus()).isEqualTo(401);
    assertThat(read(INVOICES + "/invalid-id", foreign).getStatus()).isEqualTo(400);
    assertThat(read(resource, owner).getStatus()).isEqualTo(200);
    new IdentityFixtures(jdbc).deactivate(owner.accountId());
    assertThat(read(resource, owner).getStatus()).isIn(401, 403);
  }

  @Test
  @Tag("AC-S2-F16-006-01")
  @Tag("AC-S2-F16-001-01")
  @Tag("BR-S2-PAY-02")
  void derivesSettlementFromAdjustedChargesAndConfirmedMoney() throws Exception {
    var owner = approvedStudent("f16-settled-current", "STUDYING");
    checkedIn(owner);
    var reviewer = sessions.staff("f16-settled-reviewer", RoleCode.FINANCE_STAFF);
    UUID paid = issue(owner, LocalDate.of(2026, 9, 1), 30);
    UUID overpaid = issue(owner, LocalDate.of(2026, 10, 1), 20);
    UUID waived = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID unpaid = issue(owner, LocalDate.of(2026, 12, 1), 100);
    UUID account = historyReceivingAccount();
    var posting =
        postHistoryReceipt(
            reviewer, account, historyClaim(owner, paid, "30"), "FT-PAID-" + UUID.randomUUID());
    postHistoryReceipt(
        reviewer, account, historyClaim(owner, overpaid, "31"), "FT-OVER-" + UUID.randomUUID());
    adjustHistoryInvoice(owner.accountId(), waived, LocalDate.of(2026, 11, 1), -100);

    assertSettlement(owner, paid, "PAID", "0", "0");
    assertSettlement(owner, overpaid, "PAID", "0", "10");
    assertSettlement(owner, waived, "SETTLED_BY_ADJUSTMENT", "0", "0");
    assertSettlement(owner, unpaid, "UNPAID", "100", "0");

    var before = data(read(INVOICES + "/" + paid, owner), 200);
    correctHistoryPosting(reviewer, posting.path("activePostingId").asText(), Map.of());
    assertSettlement(owner, paid, "UNPAID", "30", "0");
    assertSettlement(owner, overpaid, "PAID", "0", "10");
    var after = data(read(INVOICES + "/" + paid, owner), 200);
    for (var kept : List.of("dueDate", "issuedAt", "invoiceReference", "lines")) {
      assertThat(before.path(kept).isMissingNode()).isFalse();
      assertThat(after.path(kept)).isEqualTo(before.path(kept));
    }
  }

  private void assertSettlement(
      TestSessions.Session owner, UUID invoice, String settlement, String owed, String credit)
      throws Exception {
    var detail = data(read(INVOICES + "/" + invoice, owner), 200);
    assertThat(detail.path("settlement").asText()).isEqualTo(settlement);
    assertThat(detail.path("outstandingVnd").asText()).isEqualTo(owed);
    assertThat(detail.path("creditVnd").asText()).isEqualTo(credit);
  }

  private ChargeAdjustment adjustHistoryInvoice(UUID owner, UUID invoice, LocalDate month) {
    return adjustHistoryInvoice(owner, invoice, month, -10);
  }

  private ChargeAdjustment adjustHistoryInvoice(
      UUID owner, UUID invoice, LocalDate month, int change) {
    Instant at = clock.instant().plusSeconds(1);
    clock.set(at);
    return tx.execute(status -> {
      guards.lock(Set.of(owner));
      jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
      UUID evidenceId = UUID.randomUUID();
      evidence.store(
          FinanceEvidence.create(
              evidenceId,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "Private adjustment evidence".getBytes(StandardCharsets.UTF_8),
              finance,
              at));
      UUID originId = UUID.randomUUID();
      adjustmentOrigins.insert(
          new SourceCorrection(
              originId,
              "SYNTHETIC_TARGET",
              invoice,
              "1",
              "2",
              evidenceId,
              "Verified charge source correction",
              finance,
              at));
      UUID adjustmentId = UUID.randomUUID();
      BigInteger delta = BigInteger.valueOf(change);
      var posted =
          publication.publish(
              List.of(
                  new PublicationWriteRepository.Posting(
                      UUID.randomUUID(),
                      invoice,
                      PublicationWriteRepository.Kind.ADJUSTMENT,
                      delta,
                      adjustmentId,
                      finance)),
              List.of(),
              at);
      var adjustment =
          new ChargeAdjustment(
              adjustmentId,
              invoice,
              delta,
              "Corrected service charge",
              finance,
              posted.postedAt(),
              month,
              originId,
              posted.revision());
      adjustments.insert(adjustment, BigInteger.valueOf(100));
      return adjustment;
    });
  }

  @Test
  @Tag("AC-S2-F16-005-01")
  @Tag("AC-S2-F16-001-02")
  @Tag("AC-S2-F16-006-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-NOT-01")
  @Tag("BR-S2-NOT-02")
  void resolvesOnlyAuthorizedInvoicesForPaymentActionTargets() throws Exception {
    var first = approvedStudent("f16-link-first", "STUDYING");
    var second = approvedStudent("f16-link-second", "STUDYING");
    var reviewer = sessions.staff("f16-link-reviewer", RoleCode.FINANCE_STAFF);
    UUID from = issue(first, LocalDate.of(2026, 11, 1), 100);
    UUID to = issue(second, LocalDate.of(2026, 11, 1), 100);
    UUID sameOwner = issue(second, LocalDate.of(2026, 12, 1), 100);
    UUID account = historyReceivingAccount();
    var initial =
        postHistoryReceipt(
            reviewer, account, historyClaim(first, from, "30"), "FT-LINK-" + UUID.randomUUID());
    String active = initial.path("activePostingId").asText();
    UUID target = historyClaim(second, to, "30");
    var move = correctHistoryPosting(reviewer, active, Map.of("targetClaimId", target));
    String path = actionInvoicesPath(move, "correctedPostingId");
    assertInvoiceEffect(path, first, from, "REVERSED");
    assertInvoiceEffect(path, second, to, "CREDITED");

    var foreign = approvedStudent("f16-link-foreign", "STUDYING");
    var denied = read(path, foreign);
    var missing = read("/api/me/payment-actions/" + UUID.randomUUID() + "/invoices", foreign);
    assertThat(denied.getStatus()).isEqualTo(404);
    assertThat(denied.getContentAsString()).isEqualTo(missing.getContentAsString());
    assertThat(missing.getStatus()).isEqualTo(404);
    assertThat(read(path, reviewer).getStatus()).isEqualTo(403);
    assertThat(read(path, null).getStatus()).isEqualTo(401);

    var next =
        correctHistoryPosting(
            reviewer,
            move.path("correctedPostingId").asText(),
            Map.of("targetClaimId", historyClaim(second, sameOwner, "30")));
    String samePath = actionInvoicesPath(next, "correctedPostingId");
    assertThat(data(read(samePath, second), 200).values())
        .containsExactlyInAnyOrder(
            invoiceEffect(to, "REVERSED"), invoiceEffect(sameOwner, "CREDITED"));

    var reverse =
        correctHistoryPosting(reviewer, next.path("correctedPostingId").asText(), Map.of());
    assertInvoiceEffect(
        actionInvoicesPath(reverse, "reversalPostingId"), second, sameOwner, "REVERSED");
  }

  /** The notice of a posted adjustment names the adjustment; its link rechecks the owner. */
  @Test
  @Tag("AC-S2-F17-002-04")
  void anAdjustmentLinkLeadsOnlyItsOwnerToTheInvoice() throws Exception {
    var owner = approvedStudent("f17-adjustment-owner", "STUDYING");
    var foreign = approvedStudent("f17-adjustment-other", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var adjustment = adjustHistoryInvoice(owner.accountId(), invoice, LocalDate.of(2026, 11, 1));
    String link = "/api/me/adjustments/%s/invoice";
    String path = link.formatted(adjustment.id());

    var target = data(read(path, owner), 200);
    assertThat(target.propertyNames()).containsExactly("invoiceId");
    assertThat(target.path("invoiceId").asText()).isEqualTo(invoice.toString());

    var denied = read(path, foreign);
    var missing = read(link.formatted(UUID.randomUUID()), foreign);
    assertThat(denied.getStatus()).isEqualTo(404);
    assertThat(denied.getContentAsString()).isEqualTo(missing.getContentAsString());
    assertThat(read(path, sessions.staff("f17-adjustment-staff", RoleCode.FINANCE_STAFF)))
        .extracting(MockHttpServletResponse::getStatus)
        .isEqualTo(403);
    assertThat(read(path, null).getStatus()).isEqualTo(401);

    new IdentityFixtures(jdbc).deactivate(owner.accountId());
    assertThat(read(path, owner).getStatus()).isEqualTo(401);
  }

  /**
   * A receipt moved from one student's invoice to another's is checked on both legs, whoever reads.
   * Each case damages one thing, names the owners who must then be refused, and rolls back.
   */
  @Test
  @Tag("AC-S2-F16-001-01")
  @Tag("BR-AUTH-195")
  @Tag("BR-S2-PAY-02")
  void refusesHistoryForEachKindOfPostingDamage() throws Exception {
    var move = movedBetweenStudents();
    var both = Set.of("from", "to");
    var all = Set.of("from", "to", "bystander");
    var cases = new LinkedHashMap<String, Set<String>>();
    cases.put("SELECT 1", Set.of());
    for (String kind : List.of("RECEIPT", "REVERSAL")) {
      String leg = " WHERE source_id=:move AND kind='" + kind + "'";
      String set = "UPDATE finance_ledger_event SET ";
      cases.put("DELETE FROM finance_ledger_event" + leg, both);
      cases.put(set + "signed_amount=signed_amount*2" + leg, both);
      cases.put(set + "actor_id=:otherActor" + leg, both);
      cases.put(set + "posted_at=posted_at-interval '1 second'" + leg, both);
      cases.put(set + "posted_at=posted_at+interval '10 days'" + leg, both);
      cases.put(set + "ledger_revision=ledger_revision-1,event_ordinal=99" + leg, both);
      cases.put(set + "invoice_id=:bystander" + leg, all);
    }
    cases.put("DELETE FROM finance_ledger_event WHERE source_id=:move", both);

    String extra =
        """
        INSERT INTO finance_ledger_event
          (id,kind,signed_amount,posted_at,ledger_revision,event_ordinal,source_id,actor_id,invoice_id)
        SELECT gen_random_uuid(),%s,posted_at,ledger_revision,99,%s,actor_id,%s
        FROM finance_ledger_event WHERE source_id=:move AND kind='RECEIPT'
        """;
    cases.put(extra.formatted("'RECEIPT',-5", "gen_random_uuid()", ":from"), Set.of("from"));
    cases.put(extra.formatted("'REVERSAL',5", "gen_random_uuid()", ":to"), Set.of("to"));
    // Another student's invoice, but the source is the first posting of the "from" invoice.
    cases.put(
        extra.formatted("'REVERSAL',5", ":previous", ":bystander"), Set.of("from", "bystander"));

    String action = "UPDATE finance_payment_posting_action SET ";
    cases.put("DELETE FROM finance_payment_posting_action WHERE id=:move", both);
    cases.put(action + "amount_vnd=amount_vnd+1 WHERE id=:move", both);
    cases.put(action + "actor_id=:otherActor WHERE id=:move", both);
    cases.put(action + "posted_at=posted_at+interval '10 days' WHERE id=:move", both);
    cases.put(action + "target_invoice_id=:bystander WHERE id=:move", all);
    cases.put(action + "receipt_id=:otherReceipt WHERE id=:move", both);
    cases.put(action + "corrects_action_id=gen_random_uuid() WHERE id=:move", both);
    // The reversed leg is checked against the corrected posting's invoice, not against this column.
    cases.put(action + "source_invoice_id=:bystander WHERE id=:move", Set.of());

    cases.put("DELETE FROM finance_payment_posting_action WHERE id=:previous", both);
    cases.put(action + "amount_vnd=amount_vnd+1 WHERE id=:previous", both);
    cases.put(action + "ledger_revision=ledger_revision+1000 WHERE id=:previous", both);
    cases.put(action + "target_invoice_id=:bystander WHERE id=:previous", all);
    cases.put("DELETE FROM finance_ledger_event WHERE source_id=:previous", both);
    cases.put(
        "UPDATE finance_ledger_event SET signed_amount=signed_amount*2 WHERE source_id=:previous",
        both);
    cases.put(
        """
        UPDATE finance_bank_receipt SET credited_amount_vnd=credited_amount_vnd+1
        WHERE id=(SELECT receipt_id FROM finance_payment_posting_action WHERE id=:move)
        """,
        both);

    var named = new NamedParameterJdbcTemplate(jdbc);
    cases.forEach((damage, refused) ->
        tx.executeWithoutResult(status -> {
          jdbc.execute("SET LOCAL session_replication_role=replica");
          if (!damage.startsWith("SELECT"))
            assertThat(named.update(damage, move.parameters())).as(damage).isPositive();
          var actual = new TreeSet<String>();
          move.owners()
              .forEach((invoice, owner) -> {
                if (refusesPostings(move.id(invoice), owner)) actual.add(invoice);
              });
          assertThat(actual).as(damage).containsExactlyInAnyOrderElementsOf(refused);
          // Damage or not, a caller who does not own the invoice gets no posting of it.
          assertThat(postings(move.id("to"), move.owners().get("from"))).as(damage).isEmpty();
          status.setRollbackOnly();
        }));

    assertThat(postings(move.id("from"), move.owners().get("from")))
        .extracting(PaymentHistoryReadRepository.Posting::kind)
        .containsExactly("CONFIRM", "REVERSAL");
  }

  /** The history of one invoice must not read the payments of the whole dormitory. */
  @Test
  @Tag("AC-S2-F16-001-01")
  @Tag("BR-S2-PAY-02")
  void readsOnlyThePaymentRowsOfTheRequestedInvoice() throws Exception {
    var move = movedBetweenStudents();
    tx.executeWithoutResult(status -> {
      jdbc.execute("SET LOCAL session_replication_role=replica");
      jdbc.update(
          """
          WITH other AS (
            SELECT gen_random_uuid() AS action, gen_random_uuid() AS invoice, n
            FROM generate_series(1,20000) n
          ), actions AS (
            INSERT INTO finance_payment_posting_action
              (id,receipt_id,kind,target_invoice_id,amount_vnd,expected_receipt_revision,actor_id,
               ledger_revision,posted_at)
            SELECT action,gen_random_uuid(),'CONFIRM',invoice,1,'x',?,1,?::timestamptz FROM other
          )
          INSERT INTO finance_ledger_event
            (id,kind,signed_amount,posted_at,ledger_revision,event_ordinal,source_id,actor_id,invoice_id)
          SELECT gen_random_uuid(),'RECEIPT',-1,?::timestamptz,1,1000+n,action,?,invoice FROM other
          """,
          finance,
          Timestamp.from(issuedAt),
          Timestamp.from(issuedAt),
          finance);
      jdbc.execute("ANALYZE finance_payment_posting_action");
      jdbc.execute("ANALYZE finance_ledger_event");
      for (String invoice : List.of("from", "to")) {
        long before = paymentRowsRead();
        assertThat(postings(move.id(invoice), move.owners().get(invoice))).isNotEmpty();
        assertThat(paymentRowsRead() - before).as(invoice).isBetween(1L, 1000L);
      }
      status.setRollbackOnly();
    });
  }

  private long paymentRowsRead() {
    return jdbc.queryForObject(
        """
        SELECT sum(seq_tup_read+coalesce(idx_tup_fetch,0)) FROM pg_stat_xact_user_tables
        WHERE relname IN ('finance_payment_posting_action','finance_ledger_event')
        """,
        Long.class);
  }

  private record Move(MapSqlParameterSource parameters, Map<String, UUID> owners) {
    UUID id(String invoice) {
      return (UUID) parameters.getValue(invoice);
    }
  }

  /** One receipt confirmed on "from", then moved to "to". "bystander" has its own receipt. */
  private Move movedBetweenStudents() throws Exception {
    var first = approvedStudent("f16-move-from", "STUDYING");
    var second = approvedStudent("f16-move-to", "STUDYING");
    var third = approvedStudent("f16-move-bystander", "STUDYING");
    var reviewer = sessions.staff("f16-move-reviewer", RoleCode.FINANCE_STAFF);
    var month = LocalDate.of(2026, 11, 1);
    UUID from = issue(first, month, 100);
    UUID to = issue(second, month, 100);
    UUID bystander = issue(third, month, 100);
    UUID account = historyReceivingAccount();
    var other =
        postHistoryReceipt(
            reviewer,
            account,
            historyClaim(third, bystander, "30"),
            "FT-MOVE-" + UUID.randomUUID());
    var initial =
        postHistoryReceipt(
            reviewer, account, historyClaim(first, from, "30"), "FT-MOVE-" + UUID.randomUUID());
    clock.set(clock.instant().plusSeconds(60));
    var moved =
        correctHistoryPosting(
            reviewer,
            initial.path("activePostingId").asText(),
            Map.of("targetClaimId", historyClaim(second, to, "30")));
    UUID action = actionOf(moved, "correctedPostingId");
    UUID previous =
        jdbc.queryForObject(
            "SELECT corrects_action_id FROM finance_payment_posting_action WHERE id=?",
            UUID.class,
            action);
    return new Move(
        new MapSqlParameterSource("from", from)
            .addValue("to", to)
            .addValue("bystander", bystander)
            .addValue("previous", previous)
            .addValue("move", action)
            .addValue("otherReceipt", UUID.fromString(other.path("receiptId").asText()))
            .addValue("otherActor", profileReviewer),
        Map.of(
            "from", first.accountId(), "to", second.accountId(), "bystander", third.accountId()));
  }

  private List<PaymentHistoryReadRepository.Posting> postings(UUID invoice, UUID owner) {
    return histories
        .readOwn(invoice, owner, balances.captureReadReference(clock.instant()))
        .postings();
  }

  private boolean refusesPostings(UUID invoice, UUID owner) {
    try {
      postings(invoice, owner);
      return false;
    } catch (InvalidDataAccessApiUsageException failure) {
      // Spring translates the IllegalStateException a repository throws.
      assertThat(failure).hasMessage("Payment history does not reconcile at the balance cut");
      return true;
    }
  }

  private JsonNode correctHistoryPosting(
      TestSessions.Session reviewer, String active, Map<String, Object> fields) throws Exception {
    var body = new java.util.HashMap<>(fields);
    body.put("requestId", UUID.randomUUID());
    body.put("reason", "Fixture correction");
    return data(
        historyCommand("/api/finance/postings/" + active + "/correct", reviewer, body), 200);
  }

  private String actionInvoicesPath(JsonNode correction, String field) {
    return "/api/me/payment-actions/" + actionOf(correction, field) + "/invoices";
  }

  private UUID actionOf(JsonNode result, String field) {
    return jdbc.queryForObject(
        "SELECT source_id FROM finance_ledger_event WHERE id=?",
        UUID.class,
        UUID.fromString(result.path(field).asText()));
  }

  private void assertInvoiceEffect(
      String path, TestSessions.Session actor, UUID invoice, String effect) throws Exception {
    assertThat(data(read(path, actor), 200).values())
        .containsExactly(invoiceEffect(invoice, effect));
  }

  private JsonNode invoiceEffect(UUID invoice, String effect) {
    return json.createObjectNode().put("invoiceId", invoice.toString()).put("effect", effect);
  }

  private UUID historyReceivingAccount() {
    return historyReceivingAccount("0000000178", "2026-12-28T00:00:00Z");
  }

  private UUID historyReceivingAccount(String accountNumber, String effectiveFrom) {
    var existing =
        jdbc.queryForList(
            "SELECT id FROM finance_receiving_account WHERE bank='MB' AND account_number=?",
            UUID.class,
            accountNumber);
    if (!existing.isEmpty()) return existing.getFirst();
    UUID account = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO finance_receiving_account(id, bank, account_number) VALUES (?, 'MB', ?)",
        account,
        accountNumber);
    Instant start = Instant.parse(effectiveFrom);
    jdbc.update(
        """
        INSERT INTO finance_receiving_instruction_version
          (id, account_id, beneficiary, effective_from, reason, recorded_by, recorded_at)
        VALUES (?, ?, 'Fixture dormitory', ?, 'History test destination', ?, ?)
        """,
        UUID.randomUUID(),
        account,
        Timestamp.from(start),
        finance,
        Timestamp.from(start));
    return account;
  }

  private UUID historyClaim(TestSessions.Session owner, UUID invoice, String amount)
      throws Exception {
    byte[] png =
        Base64.getDecoder()
            .decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4//8/AAX+Av4N70a4AAAAAElFTkSuQmCC");
    var call =
        multipart(INVOICES + "/" + invoice + "/payment-claims")
            .part(
                historyPart("evidence", "receipt.png", png, MediaType.IMAGE_PNG),
                historyText("requestId", UUID.randomUUID().toString()),
                historyText("reportedDate", "2026-12-29"),
                historyText("reportedAmountVnd", amount),
                historyText("reportedReference", "Fixture reference"))
            .cookie(owner.cookie(), new Cookie("XSRF-TOKEN", HISTORY_CSRF))
            .header("X-XSRF-TOKEN", HISTORY_CSRF);
    return UUID.fromString(
        data(mvc.perform(call).andReturn().getResponse(), 200).path("id").asText());
  }

  private JsonNode postHistoryReceipt(
      TestSessions.Session reviewer, UUID account, UUID claim, String code) throws Exception {
    byte[] proof;
    try (var pdf = new PDDocument();
        var output = new ByteArrayOutputStream()) {
      pdf.addPage(new PDPage());
      pdf.save(output);
      proof = output.toByteArray();
    }
    var call =
        multipart("/api/finance/payment-claims/" + claim + "/confirm")
            .part(
                historyPart("bankExtract", "bank.pdf", proof, MediaType.APPLICATION_PDF),
                historyText("requestId", UUID.randomUUID().toString()),
                historyText("receivingAccountId", account.toString()),
                historyText("canonicalBankId", code),
                historyText("receivedDate", "2026-12-29"),
                historyText("receivedAt", "2026-12-29T00:00:00Z"),
                historyText("creditedCurrency", "VND"),
                historyText("creditedAmountVnd", "30"))
            .cookie(reviewer.cookie(), new Cookie("XSRF-TOKEN", HISTORY_CSRF))
            .header("X-XSRF-TOKEN", HISTORY_CSRF);
    return data(mvc.perform(call).andReturn().getResponse(), 200);
  }

  private MockHttpServletResponse historyCommand(
      String path, TestSessions.Session actor, Map<String, Object> body) throws Exception {
    return mvc.perform(
            post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", HISTORY_CSRF))
                .header("X-XSRF-TOKEN", HISTORY_CSRF))
        .andReturn()
        .getResponse();
  }

  private static MockPart historyText(String name, String value) {
    return new MockPart(name, value.getBytes(StandardCharsets.UTF_8));
  }

  private static MockPart historyPart(
      String name, String filename, byte[] bytes, MediaType mediaType) {
    var part = new MockPart(name, filename, bytes);
    part.getHeaders().setContentType(mediaType);
    return part;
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

  private void checkedIn(TestSessions.Session owner) {
    var housing = new HousingFixtures(jdbc);
    var start = LocalDate.of(2026, 11, 1);
    var room = housing.room(housing.building(1), "1", housing.roomType(1, start), start);
    housing.assignment(
        room,
        owner.accountId(),
        "CHECKED_IN",
        start,
        LocalDate.of(2027, 6, 30),
        Instant.parse("2026-11-01T02:00:00Z"));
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
