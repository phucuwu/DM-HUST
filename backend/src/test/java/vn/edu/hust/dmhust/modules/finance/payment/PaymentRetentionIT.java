package vn.edu.hust.dmhust.modules.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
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
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.contract.FinancialOutcomeFeed;
import vn.edu.hust.dmhust.modules.housing.support.FinanceObligationFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.dmhust.support.TestSessions;

@SpringBootTest(
    properties = "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml")
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class PaymentRetentionIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String CSRF = "retention-fixture";
  private static final Instant CREDITED_AT = Instant.parse("2027-02-03T00:00:00Z");
  private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final byte[] STUDENT_IMAGE =
      Base64.getDecoder()
          .decode(
              "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4//8/AAX+Av4N70a4AAAAAElFTkSuQmCC");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry properties) {
    properties.add("DB_URL", () -> URL);
    properties.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    properties.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired PlatformTransactionManager transactions;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired MutableClock clock;
  @Autowired FinancialOutcomeFeed outcomes;

  @Test
  @Tag("AC-S2-F16-006-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-S2-NOT-02")
  void retainsFinancialEvidenceAcrossHolds() throws Exception {
    clock.set(CREDITED_AT.plusSeconds(120));
    var sessions = new TestSessions(jdbc, signIn, codec);
    var verifier = sessions.staff("retention-verifier", RoleCode.FINANCE_STAFF);
    var profileReviewer = sessions.staff("retention-profile", RoleCode.ACCOMMODATION_STAFF);
    var email = IdentityFixtures.email("retention-owner");
    var owner = new IdentityFixtures(jdbc).student(email, TestSessions.PASSWORD);
    approve(owner, profileReviewer.accountId());
    UUID invoice = issue(owner);

    var account = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO finance_receiving_account(id, bank, account_number) VALUES (?, 'MB', '000610')",
        account);
    jdbc.update(
        """
        INSERT INTO finance_receiving_instruction_version
          (id, account_id, beneficiary, effective_from, reason, recorded_by, recorded_at)
        VALUES (?, ?, 'Synthetic dormitory', ?, 'Test destination', ?, ?)
        """,
        UUID.randomUUID(),
        account,
        Timestamp.from(CREDITED_AT.minusSeconds(1)),
        verifier.accountId(),
        Timestamp.from(CREDITED_AT.minusSeconds(1)));

    String receivedDate = LocalDate.ofInstant(CREDITED_AT, BUSINESS_ZONE).toString();
    String claim =
        success(
                mvc.perform(
                        multipart("/api/me/invoices/" + invoice + "/payment-claims")
                            .part(
                                file("evidence", "student.png", "image/png", STUDENT_IMAGE),
                                text("requestId", UUID.randomUUID().toString()),
                                text("reportedDate", receivedDate),
                                text("reportedAmountVnd", "40"),
                                text("reportedReference", "Synthetic student transfer"))
                            .cookie(ownerCookie(email), new Cookie("XSRF-TOKEN", CSRF))
                            .header("X-XSRF-TOKEN", CSRF))
                    .andReturn()
                    .getResponse())
            .path("id")
            .asText();

    String proofMarker = "BANK-EXTRACT-" + UUID.randomUUID();
    String bankCode = "FT-RETENTION-" + UUID.randomUUID();
    byte[] proof = bankPdf(proofMarker);
    var confirmed =
        success(
            mvc.perform(
                    multipart("/api/finance/payment-claims/" + claim + "/confirm")
                        .part(
                            file("bankExtract", "extract.pdf", "application/pdf", proof),
                            text("requestId", UUID.randomUUID().toString()),
                            text("receivingAccountId", account.toString()),
                            text("canonicalBankId", bankCode),
                            text("receivedDate", receivedDate),
                            text("receivedAt", CREDITED_AT.toString()),
                            text("creditedCurrency", "VND"),
                            text("creditedAmountVnd", "40"))
                        .cookie(verifier.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                        .header("X-XSRF-TOKEN", CSRF))
                .andReturn()
                .getResponse());

    String action = confirmed.path("activePostingId").asText();
    String receipt = confirmed.path("receiptId").asText();
    String reason = "Unresolved wrong invoice";
    var correction =
        success(
            mvc.perform(
                    post("/api/finance/postings/" + action + "/correct")
                        .cookie(verifier.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                        .header("X-XSRF-TOKEN", CSRF)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            json.writeValueAsString(
                                Map.of("requestId", UUID.randomUUID(), "reason", reason))))
                .andReturn()
                .getResponse());
    String exception = correction.path("exceptionId").asText();
    String reversal =
        jdbc.queryForObject(
            "SELECT source_id::text FROM finance_ledger_event WHERE id=? AND kind='REVERSAL'",
            String.class,
            UUID.fromString(correction.path("reversalPostingId").asText()));

    // Finance still needs the evidence for an unresolved reversal after the accounting-year floor.
    // Reauthenticate at the new instant to exercise retention independently of session expiry.
    clock.set(
        LocalDate.of(2027, 12, 31)
            .plusYears(10)
            .plusDays(2)
            .atStartOfDay(BUSINESS_ZONE)
            .toInstant());
    var currentFinance = sessions.staff("retention-current-finance", RoleCode.FINANCE_STAFF);
    var admin = sessions.staff("retention-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    var currentReviewer = sessions.staff("retention-current-profile", RoleCode.ACCOMMODATION_STAFF);
    var strangerEmail = IdentityFixtures.email("retention-stranger");
    var stranger = new IdentityFixtures(jdbc).student(strangerEmail, TestSessions.PASSWORD);
    approve(stranger, currentReviewer.accountId());

    var ownerSession = ownerCookie(email);
    String extractUrl = "/api/finance/receipts/" + receipt + "/bank-evidence";
    String studentFile = "/api/me/payment-claims/" + claim + "/evidence";
    assertThat(read(extractUrl, ownerSession).getStatus()).isEqualTo(403);
    assertThat(read(extractUrl, admin.cookie()).getStatus()).isEqualTo(403);
    assertThat(read(extractUrl, verifier.cookie()).getStatus()).isEqualTo(401);
    assertThat(read(studentFile, ownerCookie(strangerEmail)).getStatus()).isEqualTo(404);
    var studentEvidence = read(studentFile, ownerSession);
    assertThat(studentEvidence.getStatus()).isEqualTo(200);
    assertThat(studentEvidence.getContentAsByteArray()).isEqualTo(STUDENT_IMAGE);
    var extract = read(extractUrl, currentFinance.cookie());
    assertThat(extract.getStatus()).isEqualTo(200);
    assertThat(extract.getHeader("Cache-Control")).contains("no-store");
    assertThat(extract.getContentAsByteArray()).isEqualTo(proof);
    assertThat(
            success(read("/api/finance/receipt-exceptions", currentFinance.cookie()))
                .path("items")
                .values())
        .singleElement()
        .satisfies(item -> {
          assertThat(item.path("id").asText()).isEqualTo(exception);
          assertThat(item.path("receiptId").asText()).isEqualTo(receipt);
          assertThat(item.path("kind").asText()).isEqualTo("REVERSED");
          assertThat(item.path("reason").asText()).isEqualTo(reason);
        });

    var audit =
        jdbc.queryForList(
            """
            SELECT event_type, actor_account_id, occurred_at,
                   new_values->>'receiptId' AS receipt, new_values->>'correctsActionId' AS corrected,
                   row_to_json(audit_event)::text AS payload
            FROM audit_event WHERE target_type='PAYMENT_ACTION' AND target_id IN (?,?)
            ORDER BY CASE WHEN target_id=? THEN 0 ELSE 1 END
            """,
            action,
            reversal,
            action);
    assertThat(audit).hasSize(2);
    assertThat(audit.getFirst())
        .containsEntry("event_type", "PAYMENT_POSTED")
        .containsEntry("actor_account_id", verifier.accountId())
        .containsEntry("receipt", receipt);
    assertThat(audit.getLast())
        .containsEntry("event_type", "PAYMENT_POSTING_CORRECTED")
        .containsEntry("actor_account_id", verifier.accountId())
        .containsEntry("receipt", receipt)
        .containsEntry("corrected", action);
    var base64 = Base64.getEncoder();
    assertThat(audit)
        .allSatisfy(event -> {
          assertThat(event.get("occurred_at")).isNotNull();
          assertThat(event.get("payload").toString())
              .doesNotContain(
                  proofMarker,
                  bankCode,
                  base64.encodeToString(proof),
                  base64.encodeToString(STUDENT_IMAGE));
        });
    var events = outcomes.readAfter(0, 100).events();
    assertThat(events)
        .extracting(event -> event.kind())
        .containsExactly("PAYMENT_CLAIM_CONFIRMED", "PAYMENT_POSTING_CORRECTED");
    assertThat(events).allSatisfy(event -> assertThat(event.studentAccountId()).isEqualTo(owner));
    assertThat(json.writeValueAsString(events))
        .doesNotContain(
            proofMarker,
            bankCode,
            base64.encodeToString(proof),
            base64.encodeToString(STUDENT_IMAGE));
  }

  private void approve(UUID account, UUID reviewer) {
    jdbc.update(
        """
        INSERT INTO student(account_id,student_id,full_name,profile_status,enrollment_status,
          submitted_at,reviewed_at,reviewed_by,reviewed_by_role,created_at,updated_at)
        VALUES (?,?,'Synthetic owner','APPROVED','STUDYING',now(),now(),?,
          'ACCOMMODATION_STAFF',now(),now())
        """,
        account,
        account.toString().substring(0, 20),
        reviewer);
  }

  private UUID issue(UUID account) {
    var housing = new HousingFixtures(jdbc);
    var from = LocalDate.of(2027, 1, 1);
    var type = housing.roomType(1, from);
    var room = housing.room(housing.building(1), "1", type, from);
    return new FinanceObligationFixtures(jdbc, transactions).issue(account, from, room, type.id());
  }

  private Cookie ownerCookie(String email) {
    var session = signIn.signIn(email, TestSessions.PASSWORD);
    return new Cookie(AuthCookies.ACCESS, codec.encode(session.accountId(), session.sessionId()));
  }

  private MockHttpServletResponse read(String url, Cookie cookie) throws Exception {
    return mvc.perform(get(url).cookie(cookie)).andReturn().getResponse();
  }

  private JsonNode success(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return json.readTree(response.getContentAsString()).path("data");
  }

  private static MockPart file(String name, String filename, String mediaType, byte[] content) {
    var part = new MockPart(name, filename, content);
    part.getHeaders().setContentType(MediaType.parseMediaType(mediaType));
    return part;
  }

  private static MockPart text(String name, String value) {
    return new MockPart(name, value.getBytes(StandardCharsets.UTF_8));
  }

  private static byte[] bankPdf(String marker) throws Exception {
    try (var doc = new PDDocument();
        var output = new ByteArrayOutputStream()) {
      doc.addPage(new PDPage());
      doc.getDocumentInformation().setTitle(marker);
      doc.save(output);
      return output.toByteArray();
    }
  }
}
