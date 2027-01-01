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
import java.time.Duration;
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
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.LockWaits;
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
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String INVOICES = "/api/me/invoices";
  private static final String FINANCE_CLAIMS = "/api/finance/payment-claims";
  private static final String EXCEPTIONS = "/api/finance/receipt-exceptions";
  private static final String RECEIPTS = "/api/finance/receipts";
  private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final UUID ACCOUNT = UUID.randomUUID();
  private static final Instant DESTINATION_START = Instant.parse("2026-12-28T00:00:00Z");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry properties) {
    properties.add("DB_URL", () -> URL);
    properties.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    properties.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired ManageNoticeHandler notices;
  @Autowired JdbcTemplate jdbc;
  @Autowired vn.edu.hust.dmhust.modules.finance.contract.FinancialOutcomeFeed outcomeFeed;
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
    var now = clock.instant().minusSeconds(1);
    var beforeDestination = DESTINATION_START.minusSeconds(1);
    var tomorrow = clock.instant().plusSeconds(86_400);
    assertThat(observed(reviewer, claim, request, bankId, "VND", beforeDestination).getStatus())
        .isEqualTo(409);
    assertThat(observed(reviewer, claim, request, bankId, "USD", now).getStatus()).isEqualTo(400);
    assertThat(observed(reviewer, claim, request, " ", "VND", now).getStatus()).isEqualTo(400);
    assertThat(observed(reviewer, claim, request, bankId, "VND", tomorrow).getStatus())
        .isEqualTo(400);
    assertThat(data(read(FINANCE_CLAIMS, reviewer), 200).path("items").toString())
        .contains(claim.toString());
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");

    var revoked = sessions.staff("receipt-removed", RoleCode.FINANCE_STAFF);
    try (var pool = Executors.newSingleThreadExecutor();
        var connection = java.util.Objects.requireNonNull(jdbc.getDataSource()).getConnection()) {
      connection.setAutoCommit(false);
      try (var account =
              connection.prepareStatement("SELECT id FROM user_account WHERE id=? FOR UPDATE");
          var remove =
              connection.prepareStatement(
                  "DELETE FROM account_role WHERE account_id=? AND role_code=?")) {
        account.setObject(1, revoked.accountId());
        try (var locked = account.executeQuery()) {
          assertThat(locked.next()).isTrue();
        }
        var waiting =
            pool.submit(
                () -> confirm(revoked, claim, request, bankId, "25", proof, "application/pdf"));
        LockWaits.awaitWaiters(jdbc, 1);
        remove.setObject(1, revoked.accountId());
        remove.setString(2, RoleCode.FINANCE_STAFF.name());
        assertThat(remove.executeUpdate()).isEqualTo(1);
        connection.commit();
        assertThat(waiting.get(10, TimeUnit.SECONDS).getStatus()).isEqualTo(403);
      } finally {
        connection.rollback();
      }
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_bank_receipt WHERE canonical_bank_id=?",
                Long.class,
                bankId))
        .isZero();
    var decision =
        data(confirm(reviewer, claim, request, bankId, "25", proof, "application/pdf"), 200);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_bank_receipt WHERE canonical_bank_id=? AND verified_by=? AND verified_at=?",
                Long.class,
                bankId,
                reviewer.accountId(),
                Timestamp.from(clock.instant())))
        .isEqualTo(1L);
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
    var unknownClaim =
        multipart(EXCEPTIONS)
            .part(
                file("bankExtract", "bank-proof.pdf", proof, "application/pdf"),
                text("requestId", UUID.randomUUID().toString()),
                text("kind", "AMBIGUOUS"),
                text("reason", "Names a claim that does not exist"),
                text("claimId", UUID.randomUUID().toString()))
            .cookie(reviewer.cookie(), new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    assertThat(mvc.perform(unknownClaim).andReturn().getResponse().getStatus()).isEqualTo(404);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");

    UUID claim = submit(owner, invoice, "250");
    UUID exceptionId = UUID.fromString(entry.path("id").asText());
    var result = data(confirmExisting(reviewer, claim, UUID.randomUUID(), exceptionId), 200);
    assertThat(result.at("/claim/status").asText()).isEqualTo("CONFIRMED");
    assertThat(result.path("receiptId")).isEqualTo(entry.path("receiptId"));
    assertThat(data(read(EXCEPTIONS, reviewer), 200).path("items").values()).doesNotContain(entry);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("75");

    UUID unresolvedInvoice = issue(owner, LocalDate.of(2026, 12, 1), 300_000);
    UUID unresolvedClaim = submit(owner, unresolvedInvoice, "250000");
    UUID foreignObservation = null;
    String foreignBankId = "FT-FOREIGN-" + UUID.randomUUID();
    for (var observation :
        List.of(
            new String[] {"UNVERIFIED_AMOUNT", "USD", "10"},
            new String[] {"UNVERIFIED_AMOUNT", "VND", "249000.50"},
            new String[] {"SPLIT", "VND", "249000"},
            new String[] {"AMBIGUOUS", "VND", "249000"},
            new String[] {"UNVERIFIED_ID", "VND", "249000"})) {
      var saved =
          data(
              registerException(
                  reviewer,
                  UUID.randomUUID(),
                  switch (observation[0] + observation[1]) {
                    case "UNVERIFIED_AMOUNTUSD" -> foreignBankId;
                    case "UNVERIFIED_IDVND" -> null;
                    default -> "FT-UNRESOLVED-" + UUID.randomUUID();
                  },
                  date,
                  proof,
                  observation[0],
                  observation[1],
                  observation[2]),
              200);
      var unresolved = UUID.fromString(saved.path("id").asText());
      if ("USD".equals(observation[1])) foreignObservation = unresolved;
      assertThat(
              confirmExisting(reviewer, unresolvedClaim, UUID.randomUUID(), unresolved).getStatus())
          .isEqualTo(409);
      assertThat(data(read(EXCEPTIONS, reviewer), 200).path("items").values()).contains(saved);
      assertThat(summary(owner, unresolvedInvoice).path("outstandingVnd").asText())
          .isEqualTo("300000");
    }
    assertThat(foreignObservation).isNotNull();
    var verified =
        data(
            confirm(
                reviewer,
                unresolvedClaim,
                UUID.randomUUID(),
                foreignBankId,
                "249000",
                proof,
                "application/pdf",
                foreignObservation),
            200);
    assertThat(verified.at("/claim/status").asText()).isEqualTo("CONFIRMED");
    assertThat(summary(owner, unresolvedInvoice).path("outstandingVnd").asText())
        .isEqualTo("51000");
    assertThat(data(read(EXCEPTIONS, reviewer), 200).path("items").toString())
        .doesNotContain(foreignObservation.toString());
  }

  @Test
  @Tag("AC-S2-F16-004-02")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  void postsAColleaguesRetainedReceiptWithoutWaitingForTheirAccount() throws Exception {
    var registrar = sessions.staff("receipt-registrar", RoleCode.FINANCE_STAFF);
    var reviewer = sessions.staff("receipt-colleague", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("receipt-colleague-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var date = LocalDate.ofInstant(clock.instant(), BUSINESS_ZONE);
    var entry =
        data(
            registerException(
                registrar, UUID.randomUUID(), "FT-COLLEAGUE-" + UUID.randomUUID(), date, pdf()),
            200);
    UUID claim = submit(owner, invoice, "25");
    UUID exception = UUID.fromString(entry.path("id").asText());
    // Accounts come first in the lock order, so a posting that reaches for another account at
    // its end can deadlock with that account's own command.
    try (var pool = Executors.newSingleThreadExecutor();
        var connection = java.util.Objects.requireNonNull(jdbc.getDataSource()).getConnection()) {
      connection.setAutoCommit(false);
      try (var account =
          connection.prepareStatement("SELECT id FROM user_account WHERE id=? FOR UPDATE")) {
        account.setObject(1, registrar.accountId());
        account.executeQuery().close();
        var posting =
            pool.submit(() -> confirmExisting(reviewer, claim, UUID.randomUUID(), exception));
        assertThat(posting.get(10, TimeUnit.SECONDS).getStatus()).isEqualTo(200);
      } finally {
        connection.rollback();
      }
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT recorded_by FROM finance_payment_receipt WHERE id=?",
                UUID.class,
                UUID.fromString(entry.path("receiptId").asText())))
        .isEqualTo(reviewer.accountId());
  }

  @Test
  @Tag("AC-S2-F16-004-03")
  @Tag("BR-S2-PAY-01")
  void rollsBackF15PostingWhenF16CannotRetainTheAction() throws Exception {
    var reviewer = sessions.staff("receipt-rollback-finance", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("receipt-rollback-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID claim = submit(owner, invoice, "40");
    var requestId = UUID.randomUUID();
    var bankId = "FT-ROLLBACK-" + UUID.randomUUID();
    byte[] proof = pdf();
    jdbc.execute(
        "ALTER TABLE finance_payment_posting_action ADD CONSTRAINT f16_test_rollback "
            + "CHECK (claim_id <> '"
            + claim
            + "') NOT VALID");
    try {
      assertThat(
              confirm(reviewer, claim, requestId, bankId, "40", proof, "application/pdf")
                  .getStatus())
          .isEqualTo(500);
      assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_bank_receipt WHERE canonical_bank_id=?",
                  Long.class,
                  bankId))
          .isZero();
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_payment_claim_decision WHERE claim_id=?",
                  Long.class,
                  claim))
          .isZero();
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_ledger_event WHERE invoice_id=? AND kind='RECEIPT'",
                  Long.class,
                  invoice))
          .isZero();
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_request WHERE actor_id=? AND request_id=?",
                  Long.class,
                  reviewer.accountId(),
                  requestId))
          .isZero();
    } finally {
      jdbc.execute("ALTER TABLE finance_payment_posting_action DROP CONSTRAINT f16_test_rollback");
    }
    assertThat(
            data(confirm(reviewer, claim, requestId, bankId, "40", proof, "application/pdf"), 200)
                .at("/claim/status")
                .asText())
        .isEqualTo("CONFIRMED");
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("60");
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

    var previous = UUID.randomUUID();
    var started = Timestamp.from(DESTINATION_START.minusSeconds(86400));
    jdbc.update(
        "INSERT INTO finance_receiving_account(id, bank, account_number) VALUES (?, 'MB', '0000000111')",
        previous);
    jdbc.update(
        """
        INSERT INTO finance_receiving_instruction_version
          (id, account_id, beneficiary, effective_from, reason, recorded_by, recorded_at)
        VALUES (?, ?, 'Former dormitory destination', ?, 'Previous destination', ?, ?)
        """,
        UUID.randomUUID(),
        previous,
        started,
        finance,
        started);
    var creditedBeforeRotation = DESTINATION_START.minusSeconds(1);
    var outcomes =
        race(
            () ->
                confirm(
                    staff1,
                    first,
                    UUID.randomUUID(),
                    bankId,
                    "40",
                    proof,
                    "application/pdf",
                    null,
                    previous,
                    creditedBeforeRotation),
            () ->
                confirm(
                    staff2,
                    second,
                    UUID.randomUUID(),
                    bankId,
                    "40",
                    proof,
                    "application/pdf",
                    null,
                    previous,
                    creditedBeforeRotation));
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
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM finance_active_receipt_posting active
                JOIN finance_bank_receipt receipt ON receipt.id=active.receipt_id
                WHERE receipt.receiving_account_id=? AND receipt.canonical_bank_id=?
                """,
                Long.class,
                previous,
                bankId))
        .isEqualTo(1L);

    var loser = firstWon ? secondOwner : firstOwner;
    var losing = data(read(INVOICES + "/" + (firstWon ? invoice2 : invoice1), loser), 200);
    assertThat(losing.path("claims").values())
        .singleElement()
        .satisfies(claim -> assertThat(claim.path("status").asText()).isEqualTo("PENDING"));
    assertThat(losing.toString())
        .doesNotContain(
            (firstWon ? invoice1 : invoice2).toString(),
            (firstWon ? first : second).toString(),
            bankId);

    var winner = firstWon ? firstOwner : secondOwner;
    UUID credited = firstWon ? invoice1 : invoice2;
    UUID sameInvoice = submit(winner, credited, "41");
    assertThat(
            confirm(
                    staff1,
                    sameInvoice,
                    UUID.randomUUID(),
                    bankId,
                    "40",
                    proof,
                    "application/pdf",
                    null,
                    previous,
                    creditedBeforeRotation)
                .getStatus())
        .isEqualTo(409);
    assertThat(summary(winner, credited).path("outstandingVnd").asText()).isEqualTo("60");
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
  @Tag("AC-S2-F16-004-06")
  @Tag("AC-S2-F16-004-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  @Tag("BR-S2-NOT-02")
  void serializesRejectionAgainstPostingAndPublishesOnlyTheWinningOutcome() throws Exception {
    var verifier = sessions.staff("receipt-confirm-race", RoleCode.FINANCE_STAFF);
    var rejector = sessions.staff("receipt-reject-race", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("receipt-finance-race-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID claim = submit(owner, invoice, "40");
    var bankId = "FT-DECIDE-" + UUID.randomUUID();
    byte[] proof = pdf();
    var cursor = outcomeFeed.readAfter(0, 100).highestPosition();
    var denial =
        post(FINANCE_CLAIMS + "/" + claim + "/reject")
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                json.writeValueAsString(
                    Map.of("requestId", UUID.randomUUID(), "reason", "No matching credit")))
            .cookie(rejector.cookie(), new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    var outcomes =
        race(
            () ->
                confirm(verifier, claim, UUID.randomUUID(), bankId, "40", proof, "application/pdf"),
            () -> mvc.perform(denial).andReturn().getResponse());
    assertThat(outcomes.stream().map(MockHttpServletResponse::getStatus))
        .containsExactlyInAnyOrder(200, 409);
    boolean posted = outcomes.getFirst().getStatus() == 200;
    String status = posted ? "CONFIRMED" : "REJECTED";
    assertThat(
            jdbc.queryForList(
                "SELECT status FROM finance_payment_claim_decision WHERE claim_id=?",
                String.class,
                claim))
        .containsExactly(status);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_bank_receipt WHERE canonical_bank_id=?",
                Long.class,
                bankId))
        .isEqualTo(posted ? 1L : 0L);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText())
        .isEqualTo(posted ? "60" : "100");
    assertThat(data(read(FINANCE_CLAIMS, verifier), 200).path("items").toString())
        .doesNotContain(claim.toString());
    assertThat(
            outcomeFeed.readAfter(cursor, 100).events().stream()
                .filter(event -> event.kind().startsWith("PAYMENT_CLAIM_")))
        .singleElement()
        .satisfies(event -> {
          assertThat(event.kind()).isEqualTo("PAYMENT_CLAIM_" + status);
          assertThat(event.studentAccountId()).isEqualTo(owner.accountId());
        });
  }

  @Test
  @Tag("AC-S2-F16-004-06")
  @Tag("BR-S2-NOT-02")
  void rejectionWaitsForTheStudentBeforeItHoldsTheClaimOrTheFence() throws Exception {
    var reviewer = sessions.staff("receipt-reject-order", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("receipt-reject-order-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID claim = submit(owner, invoice, "40");
    var rejection =
        post(FINANCE_CLAIMS + "/" + claim + "/reject")
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                json.writeValueAsString(
                    Map.of("requestId", UUID.randomUUID(), "reason", "No matching credit")))
            .cookie(reviewer.cookie(), new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    // An administrator's change to the student's account must not stall all Finance publication.
    try (var pool = Executors.newSingleThreadExecutor();
        var connection = java.util.Objects.requireNonNull(jdbc.getDataSource()).getConnection()) {
      connection.setAutoCommit(false);
      java.util.concurrent.Future<MockHttpServletResponse> waiting;
      try (var account =
          connection.prepareStatement("SELECT id FROM user_account WHERE id=? FOR UPDATE")) {
        account.setObject(1, owner.accountId());
        account.executeQuery().close();
        waiting = pool.submit(() -> mvc.perform(rejection).andReturn().getResponse());
        LockWaits.awaitWaiters(jdbc, 1);
        assertThat(
                jdbc.queryForList(
                    "SELECT id FROM finance_publication_fence WHERE id=1 FOR UPDATE NOWAIT"))
            .hasSize(1);
        assertThat(
                jdbc.queryForList(
                    "SELECT id FROM finance_payment_claim WHERE id=? FOR UPDATE NOWAIT", claim))
            .hasSize(1);
      } finally {
        connection.rollback();
      }
      assertThat(data(waiting.get(10, TimeUnit.SECONDS), 200).at("/claim/status").asText())
          .isEqualTo("REJECTED");
    }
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
    assertThat(data(read(FINANCE_CLAIMS, reviewer), 200).path("items").toString())
        .doesNotContain(claim.toString());
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM finance_payment_posting_action WHERE claim_id=?
                """,
                Long.class,
                claim))
        .isEqualTo(financeWon ? 1L : 0L);
    assertThat(
            jdbc.queryForList(
                """
                SELECT event_type FROM audit_event WHERE target_type='PAYMENT_CLAIM' AND target_id=?
                  AND event_type IN ('PAYMENT_CLAIM_CONFIRMED','PAYMENT_CLAIM_WITHDRAWN')
                """,
                String.class,
                claim.toString()))
        .containsExactly(financeWon ? "PAYMENT_CLAIM_CONFIRMED" : "PAYMENT_CLAIM_WITHDRAWN");

    UUID decided = submit(owner, invoice, "41");
    postClaim(reviewer, decided, "41");
    var balance = summary(owner, invoice);
    assertThat(withdraw(owner, decided, UUID.randomUUID()).getStatus()).isEqualTo(409);
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM finance_payment_claim_decision WHERE claim_id=?",
                String.class,
                decided))
        .isEqualTo("CONFIRMED");
    assertThat(summary(owner, invoice)).isEqualTo(balance);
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

  @Test
  @Tag("AC-S2-F16-005-01")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void requiresReasonAndRetainsOriginal() throws Exception {
    var verifier = sessions.staff("verified-original", RoleCode.FINANCE_STAFF);
    var reviewer = sessions.staff("explained-correction", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("correction-source", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var original = postReceipt(verifier, owner, invoice, "40");
    var posting = UUID.fromString(original.path("activePostingId").asText());
    var receipt = UUID.fromString(original.path("receiptId").asText());
    var request = UUID.randomUUID();
    var originalRow =
        jdbc.queryForMap("SELECT * FROM finance_payment_posting_action WHERE id=?", posting);
    var decision =
        jdbc.queryForMap(
            "SELECT * FROM finance_payment_claim_decision WHERE claim_id=?",
            originalRow.get("claim_id"));
    byte[] proof =
        read(RECEIPTS + "/" + receipt + "/bank-evidence", reviewer).getContentAsByteArray();
    assertThat(correct(null, posting, request, "Wrong invoice", null).getStatus()).isEqualTo(401);
    assertThat(correct(owner, posting, request, "Wrong invoice", null).getStatus()).isEqualTo(403);
    var admin = sessions.staff("correction-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(correct(admin, posting, request, "Wrong invoice", null).getStatus()).isEqualTo(403);
    assertThat(correct(reviewer, UUID.randomUUID(), request, "Wrong invoice", null).getStatus())
        .isEqualTo(404);
    assertThat(correct(reviewer, posting, request, "", null).getStatus()).isEqualTo(400);
    assertThat(correct(reviewer, posting, request, "   ", null).getStatus()).isEqualTo(400);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("60");
    var result = data(correct(reviewer, posting, request, "Wrong invoice", null), 200);
    assertThat(result.path("originalPostingId").asText()).isEqualTo(posting.toString());
    assertThat(result.path("receiptId").asText()).isEqualTo(receipt.toString());
    assertThat(result.path("correctedPostingId").isNull()).isTrue();
    var reversal = UUID.fromString(result.path("reversalPostingId").asText());
    assertThat(reversal).isNotEqualTo(posting);
    assertThat(jdbc.queryForMap("SELECT * FROM finance_payment_posting_action WHERE id=?", posting))
        .isEqualTo(originalRow);
    assertThat(
            jdbc.queryForMap(
                "SELECT * FROM finance_payment_claim_decision WHERE claim_id=?",
                originalRow.get("claim_id")))
        .isEqualTo(decision);
    assertThat(decision)
        .containsEntry("status", "CONFIRMED")
        .containsEntry("decided_by", verifier.accountId());
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM finance_payment_posting_action a
                JOIN finance_ledger_event l ON l.source_id=a.id
                WHERE l.id=? AND a.receipt_id=? AND a.corrects_action_id=? AND a.kind='REVERSE'
                  AND a.actor_id=? AND a.reason=? AND a.posted_at=l.posted_at
                """,
                Long.class,
                reversal,
                receipt,
                posting,
                reviewer.accountId(),
                "Wrong invoice"))
        .isEqualTo(1L);
    assertThat(read(RECEIPTS + "/" + receipt + "/bank-evidence", reviewer).getContentAsByteArray())
        .isEqualTo(proof);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");
    assertThat(data(correct(reviewer, posting, request, "Wrong invoice", null), 200))
        .isEqualTo(result);
    assertThat(correct(reviewer, posting, request, "Changed reason", null).getStatus())
        .isEqualTo(409);
    assertThat(correct(reviewer, posting, UUID.randomUUID(), "Wrong invoice", null).getStatus())
        .isEqualTo(409);
  }

  @Test
  @Tag("AC-S2-F16-005-02")
  @Tag("BR-S2-PAY-01")
  void movesBothBalancesOrRollsBack() throws Exception {
    var reviewer = sessions.staff("move-finance", RoleCode.FINANCE_STAFF);
    var peer = sessions.staff("move-peer", RoleCode.FINANCE_STAFF);
    var first = approvedStudent("move-first", "STUDYING");
    var second = approvedStudent("move-second", "STUDYING");
    UUID a = issue(first, LocalDate.of(2026, 11, 1), 100);
    UUID b = issue(second, LocalDate.of(2026, 12, 1), 200);
    var posting = postReceipt(reviewer, first, a, "40");
    var source = UUID.fromString(posting.path("activePostingId").asText());
    var receipt = UUID.fromString(posting.path("receiptId").asText());
    var target = submit(second, b, "40");
    var requestId = UUID.randomUUID();
    long before = outcomeFeed.readAfter(0, 100).highestPosition();
    jdbc.execute(
        "ALTER TABLE finance_ledger_event ADD CONSTRAINT f16_test_target "
            + "CHECK (invoice_id <> '"
            + b
            + "' OR kind <> 'RECEIPT') NOT VALID");
    try {
      assertThat(correct(reviewer, source, requestId, "Wrong account", target).getStatus())
          .isEqualTo(500);
      assertThat(summary(first, a).path("outstandingVnd").asText()).isEqualTo("60");
      assertThat(summary(second, b).path("outstandingVnd").asText()).isEqualTo("200");
      assertThat(
              jdbc.queryForObject(
                  "SELECT action_id FROM finance_active_receipt_posting WHERE receipt_id=?",
                  UUID.class,
                  receipt))
          .isEqualTo(source);
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_ledger_event WHERE invoice_id=? AND kind='REVERSAL'",
                  Long.class,
                  a))
          .isZero();
      assertThat(outcomeFeed.readAfter(before, 100).events()).isEmpty();
    } finally {
      jdbc.execute("ALTER TABLE finance_ledger_event DROP CONSTRAINT f16_test_target");
    }
    var result = data(correct(reviewer, source, requestId, "Wrong account", target), 200);
    assertThat(data(correct(reviewer, source, requestId, "Wrong account", target), 200))
        .isEqualTo(result);
    assertThat(result.path("receiptId")).isEqualTo(posting.path("receiptId"));
    assertThat(result.path("exceptionId").isNull()).isTrue();
    var reversal = UUID.fromString(result.path("reversalPostingId").asText());
    var corrected = UUID.fromString(result.path("correctedPostingId").asText());
    assertThat(reversal).isNotEqualTo(corrected);
    UUID moved =
        jdbc.queryForObject(
            """
            SELECT debit.source_id FROM finance_ledger_event debit
            JOIN finance_ledger_event credit ON credit.source_id = debit.source_id
              AND credit.ledger_revision=debit.ledger_revision AND credit.posted_at=debit.posted_at
            WHERE debit.id=? AND debit.kind='REVERSAL' AND debit.invoice_id=?
              AND credit.id=? AND credit.kind='RECEIPT' AND credit.invoice_id=?
            """,
            UUID.class,
            reversal,
            a,
            corrected,
            b);
    assertThat(
            jdbc.queryForObject(
                "SELECT action_id FROM finance_active_receipt_posting WHERE receipt_id=?",
                UUID.class,
                receipt))
        .isEqualTo(moved);
    assertThat(summary(first, a).path("outstandingVnd").asText()).isEqualTo("100");
    assertThat(summary(second, b).path("outstandingVnd").asText()).isEqualTo("160");
    assertThat(
            outcomeFeed.readAfter(before, 100).events().stream()
                .filter(event -> "PAYMENT_POSTING_CORRECTED".equals(event.kind()))
                .map(event -> event.studentAccountId()))
        .containsExactlyInAnyOrder(first.accountId(), second.accountId());

    var other = postReceipt(peer, first, a, "30");
    UUID otherSource = UUID.fromString(other.path("activePostingId").asText());
    UUID toFirst = submit(first, a, "41");
    UUID toSecond = submit(second, b, "30");
    var outcomes =
        race(
            () -> correct(reviewer, moved, UUID.randomUUID(), "Move back", toFirst),
            () -> correct(peer, otherSource, UUID.randomUUID(), "Reconcile second", toSecond));
    assertThat(outcomes.stream().map(MockHttpServletResponse::getStatus)).containsExactly(200, 200);
    assertThat(summary(first, a).path("outstandingVnd").asText()).isEqualTo("60");
    assertThat(summary(second, b).path("outstandingVnd").asText()).isEqualTo("170");
    assertThat(
            jdbc.queryForList(
                "SELECT receipt_id FROM finance_active_receipt_posting WHERE receipt_id IN (?,?)",
                UUID.class,
                receipt,
                UUID.fromString(other.path("receiptId").asText())))
        .containsExactlyInAnyOrder(receipt, UUID.fromString(other.path("receiptId").asText()));
  }

  @Test
  @Tag("AC-S2-F16-005-03")
  @Tag("BR-S2-PAY-01")
  void holdsReversedReceiptUntilEligibleTarget() throws Exception {
    var reviewer = sessions.staff("reverse-reviewer", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("reverse-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID target = issue(owner, LocalDate.of(2026, 12, 1), 300);
    var original = postReceipt(reviewer, owner, invoice, "40");
    UUID posting = UUID.fromString(original.path("activePostingId").asText());
    UUID receipt = UUID.fromString(original.path("receiptId").asText());
    UUID closed = submit(owner, target, "41");
    assertThat(withdraw(owner, closed, UUID.randomUUID()).getStatus()).isEqualTo(200);
    var result =
        data(correct(reviewer, posting, UUID.randomUUID(), "No eligible claim", closed), 200);
    var exception = UUID.fromString(result.path("exceptionId").asText());
    assertThat(result.path("receiptId")).isEqualTo(original.path("receiptId"));
    assertThat(result.path("correctedPostingId").isNull()).isTrue();
    assertThat(
            data(read(EXCEPTIONS, reviewer), 200).path("items").values().stream()
                .filter(item -> item.path("id").asText().equals(exception.toString())))
        .singleElement()
        .satisfies(item -> {
          assertThat(item.path("kind").asText()).isEqualTo("REVERSED");
          assertThat(item.path("receiptId")).isEqualTo(original.path("receiptId"));
        });
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");
    assertThat(summary(owner, target).path("outstandingVnd").asText()).isEqualTo("300");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_active_receipt_posting WHERE receipt_id=?",
                Long.class,
                receipt))
        .isZero();
    assertThat(confirmExisting(reviewer, closed, UUID.randomUUID(), exception).getStatus())
        .isEqualTo(409);
    assertThat(summary(owner, target).path("outstandingVnd").asText()).isEqualTo("300");
    assertThat(data(read(EXCEPTIONS, reviewer), 200).path("items").toString())
        .contains(exception.toString());
    UUID pending = submit(owner, target, "42");
    var request = UUID.randomUUID();
    var relinked = data(confirmExisting(reviewer, pending, request, exception), 200);
    assertThat(relinked.path("receiptId")).isEqualTo(original.path("receiptId"));
    assertThat(data(confirmExisting(reviewer, pending, request, exception), 200))
        .isEqualTo(relinked);
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("100");
    assertThat(summary(owner, target).path("outstandingVnd").asText()).isEqualTo("260");
    assertThat(
            jdbc.queryForObject(
                "SELECT action_id FROM finance_active_receipt_posting WHERE receipt_id=?",
                UUID.class,
                receipt))
        .isEqualTo(UUID.fromString(relinked.path("activePostingId").asText()));
    assertThat(data(read(EXCEPTIONS, reviewer), 200).path("items").toString())
        .doesNotContain(exception.toString());
  }

  @Test
  @Tag("AC-S2-F16-003-06")
  @Tag("AC-S2-F16-003-04")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-S2-PAY-02")
  void verifiesACorrectedClaimAndATransferReportedAfterSettlement() throws Exception {
    var reviewer = sessions.staff("late-report-finance", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("late-report-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID rejected = submit(owner, invoice, "90");
    var refusal =
        post(FINANCE_CLAIMS + "/" + rejected + "/reject")
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                json.writeValueAsString(
                    Map.of("requestId", UUID.randomUUID(), "reason", "Amount does not match")))
            .cookie(reviewer.cookie(), new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    data(mvc.perform(refusal).andReturn().getResponse(), 200);

    UUID corrected = submit(owner, invoice, "100", rejected);
    postClaim(reviewer, corrected, "100");
    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("0");

    // A second transfer was already on its way when the first one settled the invoice.
    UUID late = submit(owner, invoice, "30");
    assertThat(data(read(FINANCE_CLAIMS, reviewer), 200).path("items").toString())
        .contains(late.toString());
    postClaim(reviewer, late, "30");

    assertThat(summary(owner, invoice).path("outstandingVnd").asText()).isEqualTo("0");
    assertThat(summary(owner, invoice).path("creditVnd").asText()).isEqualTo("30");
    var claims = data(read(INVOICES + "/" + invoice, owner), 200).path("claims").values();
    assertThat(claims.stream().map(claim -> claim.path("id").asText()))
        .containsExactlyInAnyOrder(rejected.toString(), corrected.toString(), late.toString());
    for (var claim : claims) {
      var id = UUID.fromString(claim.path("id").asText());
      assertThat(claim.path("status").asText())
          .isEqualTo(id.equals(rejected) ? "REJECTED" : "CONFIRMED");
      if (id.equals(rejected))
        assertThat(claim.path("permittedReason").asText()).isEqualTo("Amount does not match");
      if (id.equals(corrected))
        assertThat(claim.path("priorClaimId").asText()).isEqualTo(rejected.toString());
    }
  }

  private void postClaim(TestSessions.Session reviewer, UUID claim, String amount)
      throws Exception {
    data(
        confirm(
            reviewer,
            claim,
            UUID.randomUUID(),
            "FT-LATE-" + UUID.randomUUID(),
            amount,
            pdf(),
            "application/pdf"),
        200);
  }

  private JsonNode postReceipt(
      TestSessions.Session reviewer, TestSessions.Session owner, UUID invoice, String amount)
      throws Exception {
    UUID claim = submit(owner, invoice, amount);
    return data(
        confirm(
            reviewer,
            claim,
            UUID.randomUUID(),
            "FT-CORRECTION-" + UUID.randomUUID(),
            amount,
            pdf(),
            "application/pdf"),
        200);
  }

  private MockHttpServletResponse correct(
      TestSessions.Session reviewer, UUID posting, UUID request, String reason, UUID target)
      throws Exception {
    var command = new java.util.HashMap<String, Object>();
    command.put("requestId", request);
    command.put("reason", reason);
    if (target != null) command.put("targetClaimId", target);
    var call =
        post("/api/finance/postings/" + posting + "/correct")
            .cookie(new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(command));
    if (reviewer != null) call.cookie(reviewer.cookie());
    return mvc.perform(call).andReturn().getResponse();
  }

  @Test
  @Tag("AC-S2-F16-005-01")
  @Tag("BR-S2-PAY-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  void publishesTheApprovedPostingCorrectionOperation() throws Exception {
    var path =
        OpenApiContractSupport.repoPath(
            "specs", "016-s2-invoice-payments", "contracts", "openapi.proposed.json");
    String route = "/api/finance/postings/{id}/correct";
    var expected =
        OpenApiContractSupport.retainPaths(json.readTree(Files.readString(path)), route::equals);
    var actual =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json), route::equals);
    assertThat(OpenApiContractSupport.operations(actual))
        .isEqualTo(OpenApiContractSupport.operations(expected));
    assertThat(OpenApiContractSupport.responseCodes(actual))
        .isEqualTo(OpenApiContractSupport.responseCodes(expected));
    assertThat(OpenApiContractSupport.parameters(actual))
        .isEqualTo(OpenApiContractSupport.parameters(expected));
  }

  @Test
  @Tag("AC-S2-F16-005-01")
  @Tag("BR-S2-PAY-01")
  @Tag("AC-S2-F16-006-02")
  @Tag("BR-S2-NOT-01")
  @Tag("BR-S2-NOT-02")
  void publishesPrivateReplaySafeOutcomes() throws Exception {
    var reviewer = sessions.staff("f16-notice-reviewer", RoleCode.FINANCE_STAFF);
    var first = approvedStudent("f16-notice-source", "STUDYING");
    var second = approvedStudent("f16-notice-target", "STUDYING");
    var outsider = approvedStudent("f16-notice-outsider", "STUDYING");
    UUID firstInvoice = issue(first, LocalDate.of(2026, 11, 1), 100);
    UUID secondInvoice = issue(second, LocalDate.of(2026, 12, 1), 200);
    UUID sourceClaim = submit(first, firstInvoice, "40");
    UUID targetClaim = submit(second, secondInvoice, "40");
    String bankId = "FT-PRIVATE-" + UUID.randomUUID();
    byte[] proof = pdf();
    var original =
        data(
            confirm(
                reviewer, sourceClaim, UUID.randomUUID(), bankId, "40", proof, "application/pdf"),
            200);
    UUID sourceAction = UUID.fromString(original.path("activePostingId").asText());
    UUID receipt = UUID.fromString(original.path("receiptId").asText());
    UUID request = UUID.randomUUID();
    String reason = "Private correction " + UUID.randomUUID();
    String correctedKind = "PAYMENT_POSTING_CORRECTED";
    while (notices.poll(NoticeSource.FINANCE, 100) == 100) {
      // Drain the original confirmation and all events already committed by this test class.
    }
    long before = outcomeFeed.readAfter(0, 100).highestPosition();

    jdbc.execute(
        "ALTER TABLE finance_outcome ADD CONSTRAINT f16_test_correction_outcome "
            + "CHECK (type <> 'PAYMENT_POSTING_CORRECTED' OR owner <> '"
            + second.accountId()
            + "') NOT VALID");
    try {
      assertThat(correct(reviewer, sourceAction, request, reason, targetClaim).getStatus())
          .isEqualTo(500);
      assertThat(outcomeFeed.readAfter(before, 100).events()).isEmpty();
      assertThat(notices.poll(NoticeSource.FINANCE, 100)).isZero();
      assertThat(paymentNotices(first, correctedKind)).isEmpty();
      assertThat(paymentNotices(second, correctedKind)).isEmpty();
      assertThat(summary(first, firstInvoice).path("outstandingVnd").asText()).isEqualTo("60");
      assertThat(summary(second, secondInvoice).path("outstandingVnd").asText()).isEqualTo("200");
    } finally {
      jdbc.execute("ALTER TABLE finance_outcome DROP CONSTRAINT f16_test_correction_outcome");
    }

    var committed = data(correct(reviewer, sourceAction, request, reason, targetClaim), 200);
    UUID action =
        jdbc.queryForObject(
            "SELECT action_id FROM finance_active_receipt_posting WHERE receipt_id=?",
            UUID.class,
            receipt);
    var published = outcomeFeed.readAfter(before, 100).events();
    assertThat(published).hasSize(2);
    assertThat(published.stream().map(event -> event.studentAccountId()))
        .containsExactlyInAnyOrder(first.accountId(), second.accountId());
    assertThat(published)
        .allSatisfy(event -> {
          assertThat(event.kind()).isEqualTo(correctedKind);
          assertThat(event.recordType()).isEqualTo("PAYMENT_ACTION");
          assertThat(event.recordRef()).isEqualTo(action.toString());
          assertThat(event.recordedAt())
              .isEqualTo(Instant.parse(committed.path("recordedAt").asText()));
          assertThat(json.writeValueAsString(event))
              .doesNotContain(
                  bankId,
                  reason,
                  receipt.toString(),
                  firstInvoice.toString(),
                  secondInvoice.toString(),
                  Base64.getEncoder().encodeToString(proof));
        });
    assertThat(paymentNotices(first, correctedKind)).isEmpty();
    assertThat(paymentNotices(second, correctedKind)).isEmpty();

    clock.advance(Duration.ofMinutes(5));
    assertThat(notices.poll(NoticeSource.FINANCE, 100)).isEqualTo(2);
    assertThat(data(correct(reviewer, sourceAction, request, reason, targetClaim), 200))
        .isEqualTo(committed);
    assertThat(notices.poll(NoticeSource.FINANCE, 100)).isZero();
    assertThat(outcomeFeed.readAfter(before, 100).events()).isEqualTo(published);
    assertThat(paymentNotices(first, "PAYMENT_CLAIM_CONFIRMED")).hasSize(1);
    assertThat(paymentNotices(second, "PAYMENT_CLAIM_CONFIRMED")).isEmpty();
    assertThat(paymentNotices(outsider, correctedKind)).isEmpty();

    var firstNotices = paymentNotices(first, correctedKind);
    var secondNotices = paymentNotices(second, correctedKind);
    assertThat(firstNotices).hasSize(1);
    assertThat(secondNotices).hasSize(1);
    var firstNotice = firstNotices.getFirst();
    var secondNotice = secondNotices.getFirst();
    assertThat(firstNotice.toString())
        .doesNotContain(
            secondInvoice.toString(),
            second.accountId().toString(),
            secondNotice.path("id").asText());
    assertThat(secondNotice.toString())
        .doesNotContain(
            firstInvoice.toString(), first.accountId().toString(), firstNotice.path("id").asText());
    assertThat(openNotice(first, secondNotice).getStatus()).isEqualTo(404);
    assertThat(openNotice(second, firstNotice).getStatus()).isEqualTo(404);
    assertThat(openNotice(outsider, firstNotice).getStatus()).isEqualTo(404);
    for (var owner : List.of(first, second)) {
      boolean sourceOwner = owner.equals(first);
      var target = data(openNotice(owner, sourceOwner ? firstNotice : secondNotice), 200);
      assertThat(target.propertyNames()).containsExactlyInAnyOrder("recordType", "recordRef");
      assertThat(target.path("recordType").asText()).isEqualTo("PAYMENT_ACTION");
      assertThat(target.path("recordRef").asText()).isEqualTo(action.toString());
      String link = "/api/me/payment-actions/" + target.path("recordRef").asText() + "/invoices";
      var effects = data(read(link, owner), 200);
      assertThat(effects.values()).hasSize(1);
      var effect = effects.get(0);
      UUID expected = sourceOwner ? firstInvoice : secondInvoice;
      assertThat(effect.path("effect").asText()).isEqualTo(sourceOwner ? "REVERSED" : "CREDITED");
      assertThat(effect.path("invoiceId").asText()).isEqualTo(expected.toString());
      var detail = data(read("/api/me/invoices/" + effect.path("invoiceId").asText(), owner), 200);
      assertThat(detail.path("id").asText()).isEqualTo(expected.toString());
      assertThat(detail.toString())
          .doesNotContain(
              bankId,
              reason,
              receipt.toString(),
              (sourceOwner ? secondInvoice : firstInvoice).toString());
      assertThat(read(link, outsider).getStatus()).isEqualTo(404);
    }
    assertThat(summary(first, firstInvoice).path("outstandingVnd").asText()).isEqualTo("100");
    assertThat(summary(second, secondInvoice).path("outstandingVnd").asText()).isEqualTo("160");
  }

  @Test
  @Tag("AC-S2-F17-001-01")
  void aRejectedAndAConfirmedClaimEachNotifyOnlyTheirOwnerOnce() throws Exception {
    var reviewer = sessions.staff("f17-claim-reviewer", RoleCode.FINANCE_STAFF);
    var refused = approvedStudent("f17-claim-refused", "STUDYING");
    var accepted = approvedStudent("f17-claim-accepted", "STUDYING");
    var withdrawn = approvedStudent("f17-claim-withdrawn", "STUDYING");
    UUID refusedClaim = submit(refused, issue(refused, LocalDate.of(2026, 11, 1), 100), "40");
    UUID acceptedClaim = submit(accepted, issue(accepted, LocalDate.of(2026, 11, 1), 100), "40");
    UUID withdrawnClaim = submit(withdrawn, issue(withdrawn, LocalDate.of(2026, 11, 1), 100), "40");
    pollFinance();
    long before = noticeCount();

    data(rejectClaim(reviewer, refusedClaim, "Private refusal"), 200);
    var decision =
        data(
            confirm(
                reviewer,
                acceptedClaim,
                UUID.randomUUID(),
                "FT-F17-" + UUID.randomUUID(),
                "40",
                pdf(),
                "application/pdf"),
            200);
    // A withdrawal is not an outcome the student is notified of.
    data(withdraw(withdrawn, withdrawnClaim, UUID.randomUUID()), 200);
    pollFinance();
    pollFinance();

    assertThat(noticeCount()).isEqualTo(before + 2);
    assertThat(paymentNotices(refused, "PAYMENT_CLAIM_REJECTED"))
        .singleElement()
        .satisfies(notice -> {
          assertThat(notice.path("recordType").asText()).isEqualTo("PAYMENT_CLAIM");
          assertThat(notice.path("recordRef").asText()).isEqualTo(refusedClaim.toString());
          assertThat(notice.toString()).doesNotContain("Private refusal");
        });
    assertThat(paymentNotices(accepted, "PAYMENT_CLAIM_CONFIRMED"))
        .singleElement()
        .satisfies(notice -> {
          assertThat(notice.path("recordType").asText()).isEqualTo("PAYMENT_ACTION");
          assertThat(notice.path("recordRef").asText())
              .isEqualTo(decision.path("activePostingId").asText());
        });
  }

  /** Every payment command's entry is found in the Finance history, and a rejection has no gap. */
  @Test
  @Tag("AC-S2-F17-008-06")
  @Tag("AC-S2-F17-008-01")
  void paymentCommandsAppearInTheFinanceHistoryWithoutAGap() throws Exception {
    var reviewer = sessions.staff("f17-history-reviewer", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("f17-history-owner", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID refused = submit(owner, invoice, "10");
    data(rejectClaim(reviewer, refused, "Unmatched transfer"), 200);
    UUID accepted = submit(owner, invoice, "40");
    var decision =
        data(
            confirm(
                reviewer,
                accepted,
                UUID.randomUUID(),
                "FT-F17-" + UUID.randomUUID(),
                "40",
                pdf(),
                "application/pdf"),
            200);
    pollFinance();

    var rejection = financeHistory(reviewer, "PAYMENT_CLAIM", refused.toString());
    assertThat(rejection.path("items").values())
        .extracting(item -> item.path("eventType").asText())
        .containsExactlyInAnyOrder("PAYMENT_CLAIM_SUBMITTED", "PAYMENT_CLAIM_REJECTED");
    assertThat(rejection.path("gaps")).isEmpty();
    var confirmation = financeHistory(reviewer, "PAYMENT_CLAIM", accepted.toString());
    assertThat(confirmation.path("items").values())
        .extracting(item -> item.path("eventType").asText())
        .containsExactlyInAnyOrder("PAYMENT_CLAIM_SUBMITTED", "PAYMENT_CLAIM_CONFIRMED");
    var posting =
        financeHistory(reviewer, "PAYMENT_ACTION", decision.path("activePostingId").asText());
    assertThat(posting.path("items").values())
        .extracting(item -> item.path("eventType").asText())
        .containsExactly("PAYMENT_POSTED");
    assertThat(posting.path("gaps")).isEmpty();
  }

  private JsonNode financeHistory(TestSessions.Session actor, String type, String ref)
      throws Exception {
    return data(
        read("/api/audit-history?domain=FINANCE&recordType=" + type + "&recordRef=" + ref, actor),
        200);
  }

  @Test
  @Tag("AC-S2-F17-002-04")
  void financeLinksRecheckTheOwnerAndTheAccountAndLeaveTheNoticeUnchanged() throws Exception {
    var reviewer = sessions.staff("f17-link-reviewer", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("f17-link-owner", "STUDYING");
    var other = approvedStudent("f17-link-other", "STUDYING");
    UUID invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    UUID confirmed = submit(owner, invoice, "40");
    data(
        confirm(
            reviewer,
            confirmed,
            UUID.randomUUID(),
            "FT-F17-" + UUID.randomUUID(),
            "40",
            pdf(),
            "application/pdf"),
        200);
    data(rejectClaim(reviewer, submit(owner, invoice, "10"), "Unmatched transfer"), 200);
    pollFinance();

    var routes =
        Map.of(
            "INVOICE_ISSUED", "/api/me/invoices/%s",
            "PAYMENT_CLAIM_CONFIRMED", "/api/me/payment-actions/%s/invoices",
            "PAYMENT_CLAIM_REJECTED", "/api/me/payment-claims/%s/evidence");
    for (var route : routes.entrySet()) {
      var notice = paymentNotices(owner, route.getKey()).getFirst();
      var target = data(openNotice(owner, notice), 200);
      assertThat(target.propertyNames()).containsExactlyInAnyOrder("recordType", "recordRef");
      String ref = target.path("recordRef").asText();
      String link = route.getValue().formatted(ref);
      assertThat(read(link, owner).getStatus()).as(link).isEqualTo(200);

      var foreign = read(link, other);
      var missing = read(route.getValue().formatted(UUID.randomUUID()), other);
      assertThat(foreign.getStatus()).as(link).isEqualTo(404);
      assertThat(foreign.getContentAsString())
          .isEqualTo(missing.getContentAsString())
          .doesNotContain(ref, invoice.toString(), owner.accountId().toString());
    }

    var stored = noticeRows(owner);
    new IdentityFixtures(jdbc).deactivate(owner.accountId());
    for (var row : stored) {
      var refused =
          mvc.perform(
                  post("/api/me/notices/" + row.get("id") + "/open")
                      .cookie(owner.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                      .header("X-XSRF-TOKEN", CSRF))
              .andReturn()
              .getResponse();
      assertThat(refused.getStatus()).isEqualTo(401);
      assertThat(refused.getContentAsString()).doesNotContain(row.get("record_ref").toString());
    }
    for (var row : stored) {
      String format = routes.get(row.get("kind").toString());
      var refused = read(format.formatted(row.get("record_ref")), owner);
      assertThat(refused.getStatus()).isEqualTo(401);
      assertThat(refused.getContentAsString())
          .doesNotContain(row.get("record_ref").toString(), invoice.toString());
    }
    assertThat(noticeRows(owner)).isEqualTo(stored).hasSize(3);
  }

  private void pollFinance() {
    while (notices.poll(NoticeSource.FINANCE, 100) == 100) {
      // Read the whole Finance feed.
    }
  }

  private long noticeCount() {
    return jdbc.queryForObject("SELECT count(*) FROM notice", Long.class);
  }

  private List<Map<String, Object>> noticeRows(TestSessions.Session owner) {
    return jdbc.queryForList(
        "SELECT * FROM notice WHERE recipient_account_id = ? ORDER BY id", owner.accountId());
  }

  private MockHttpServletResponse rejectClaim(TestSessions.Session actor, UUID claim, String reason)
      throws Exception {
    return mvc.perform(
            post(FINANCE_CLAIMS + "/" + claim + "/reject")
                .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                .header("X-XSRF-TOKEN", CSRF)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("requestId", UUID.randomUUID(), "reason", reason))))
        .andReturn()
        .getResponse();
  }

  private List<JsonNode> paymentNotices(TestSessions.Session owner, String kind) throws Exception {
    return data(read("/api/me/notices", owner), 200).path("items").values().stream()
        .filter(notice -> kind.equals(notice.path("kind").asText()))
        .toList();
  }

  private MockHttpServletResponse openNotice(TestSessions.Session actor, JsonNode notice)
      throws Exception {
    return mvc.perform(
            post("/api/me/notices/" + notice.path("id").asText() + "/open")
                .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                .header("X-XSRF-TOKEN", CSRF))
        .andReturn()
        .getResponse();
  }

  private JsonNode summary(TestSessions.Session owner, UUID invoice) throws Exception {
    return data(read(INVOICES, owner), 200).path("items").values().stream()
        .filter(item -> item.path("id").asText().equals(invoice.toString()))
        .findFirst()
        .orElseThrow();
  }

  private UUID submit(TestSessions.Session actor, UUID invoice, String amount) throws Exception {
    return submit(actor, invoice, amount, null);
  }

  private UUID submit(TestSessions.Session actor, UUID invoice, String amount, UUID priorClaim)
      throws Exception {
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
    if (priorClaim != null) request.part(text("priorClaimId", priorClaim.toString()));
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
    return confirm(actor, claim, requestId, bankId, amount, proof, mediaType, null);
  }

  private MockHttpServletResponse confirm(
      TestSessions.Session actor,
      UUID claim,
      UUID requestId,
      String bankId,
      String amount,
      byte[] proof,
      String mediaType,
      UUID exceptionId)
      throws Exception {
    return confirm(
        actor,
        claim,
        requestId,
        bankId,
        amount,
        proof,
        mediaType,
        exceptionId,
        ACCOUNT,
        clock.instant().minusSeconds(1));
  }

  private MockHttpServletResponse confirm(
      TestSessions.Session actor,
      UUID claim,
      UUID requestId,
      String bankId,
      String amount,
      byte[] proof,
      String mediaType,
      UUID exceptionId,
      UUID destination,
      Instant received)
      throws Exception {
    return confirm(
        actor,
        claim,
        requestId,
        bankId,
        amount,
        proof,
        mediaType,
        exceptionId,
        destination,
        received,
        "VND");
  }

  private MockHttpServletResponse observed(
      TestSessions.Session actor,
      UUID claim,
      UUID requestId,
      String bankId,
      String currency,
      Instant received)
      throws Exception {
    return confirm(
        actor,
        claim,
        requestId,
        bankId,
        "25",
        pdf(),
        "application/pdf",
        null,
        ACCOUNT,
        received,
        currency);
  }

  private MockHttpServletResponse confirm(
      TestSessions.Session actor,
      UUID claim,
      UUID requestId,
      String bankId,
      String amount,
      byte[] proof,
      String mediaType,
      UUID exceptionId,
      UUID destination,
      Instant received,
      String currency)
      throws Exception {
    var request =
        multipart(FINANCE_CLAIMS + "/" + claim + "/confirm")
            .part(
                file("bankExtract", "bank-proof.pdf", proof, mediaType),
                text("requestId", requestId.toString()),
                text("receivingAccountId", destination.toString()),
                text("canonicalBankId", bankId),
                text("receivedDate", LocalDate.ofInstant(received, BUSINESS_ZONE).toString()),
                text("receivedAt", received.toString()),
                text("creditedCurrency", currency),
                text("creditedAmountVnd", amount))
            .cookie(new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    if (actor != null) request.cookie(actor.cookie());
    if (exceptionId != null) request.part(text("exceptionId", exceptionId.toString()));
    return mvc.perform(request).andReturn().getResponse();
  }

  private MockHttpServletResponse registerException(
      TestSessions.Session actor, UUID request, String bankId, LocalDate date, byte[] proof)
      throws Exception {
    return registerException(actor, request, bankId, date, proof, "UNCLAIMED", "VND", "25");
  }

  private MockHttpServletResponse registerException(
      TestSessions.Session actor,
      UUID request,
      String bankId,
      LocalDate date,
      byte[] proof,
      String kind,
      String currency,
      String amount)
      throws Exception {
    var call =
        multipart(EXCEPTIONS)
            .part(
                file("bankExtract", "bank-proof.pdf", proof, "application/pdf"),
                text("requestId", request.toString()),
                text("kind", kind),
                text("reason", "No claim on arrival"),
                text("receivingAccountId", ACCOUNT.toString()),
                text("receivedDate", date.toString()),
                text("creditedCurrency", currency),
                text("creditedAmount", amount))
            .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    if (bankId != null) call.part(text("canonicalBankId", bankId));
    return mvc.perform(call).andReturn().getResponse();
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
