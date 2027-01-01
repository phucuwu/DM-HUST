package vn.edu.hust.dmhust.modules.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import jakarta.servlet.http.Cookie;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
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
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.support.VerifiedReceiptFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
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
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StaticTransferInstructionsIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final String INVOICES = "/api/me/invoices";
  private static final String RECEIVING = "/api/finance/receiving-instructions";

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

  private static final String CSRF = "f16-static-qr-csrf";

  @Test
  @Order(1)
  @Tag("AC-S2-F16-002-02")
  @Tag("AC-S2-F16-002-03")
  @Tag("BR-S2-PAY-02")
  void fallsBackToReadableInstructionsWithoutAStoredQr() throws Exception {
    var writer = sessions.staff("qr-destination", RoleCode.FINANCE_STAFF);
    var student = approvedStudent("qr-owner", "STUDYING");
    var other = approvedStudent("qr-other", "STUDYING");
    var invoice = issue(student, LocalDate.of(2026, 11, 1), 100);
    var path = INVOICES + "/" + invoice + "/transfer-instructions";

    assertThat(read(path, null).getStatus()).isEqualTo(401);
    assertThat(read(path, other).getStatus()).isEqualTo(404);
    assertThat(data(read(path, student), 200).path("state").asText())
        .isEqualTo("DESTINATION_UNAVAILABLE");
    var destination = createDestination(writer);
    assertThat(destination.path("accountNumber").asText()).isEqualTo("0001");

    var evidence = new MockPart("evidence", "transfer.png", syntheticMbPng());
    evidence.getHeaders().setContentType(MediaType.IMAGE_PNG);
    var submission =
        multipart(INVOICES + "/" + invoice + "/payment-claims")
            .part(
                evidence,
                field("requestId", UUID.randomUUID().toString()),
                field("reportedDate", "2026-11-29"),
                field("reportedAmountVnd", "25"),
                field("reportedReference", "REPORTED-BEFORE-READING"))
            .cookie(student.cookie(), new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF);
    var claim = data(mvc.perform(submission).andReturn().getResponse(), 200);

    var first = data(read(path, student), 200);
    assertThat(first.path("state").asText()).isEqualTo("TEXT_ONLY");
    var fields = first.path("fields");
    assertThat(fields.path("bank").asText()).isEqualTo("MB");
    assertThat(fields.path("accountNumber").asText()).isEqualTo("0001");
    assertThat(fields.path("beneficiary").asText()).isEqualTo("SYNTHETIC DORMITORY");
    assertThat(fields.path("suggestedVnd").asText()).isEqualTo("100");
    assertThat(fields.path("currency").asText()).isEqualTo("VND");
    assertThat(fields.path("invoiceReference").asText()).isNotBlank();
    assertThat(first.hasNonNull("qrPngBase64")).isFalse();
    assertThat(data(read(path, student), 200)).isEqualTo(first);
    assertThat(
            data(read(INVOICES, student), 200).path("items").get(0).path("outstandingVnd").asText())
        .isEqualTo("100");
    assertThat(data(read(INVOICES + "/" + invoice, student), 200).path("claims").values())
        .singleElement()
        .satisfies(kept -> {
          assertThat(kept.path("id")).isEqualTo(claim.path("id"));
          assertThat(kept.path("status").asText()).isEqualTo("PENDING");
        });
  }

  @Test
  @Order(2)
  @Tag("AC-S2-F16-002-03")
  @Tag("BR-S2-PAY-02")
  void protectsQrUploadAndRejectsInvalidContent() throws Exception {
    var financeActor = sessions.staff("qr-finance", RoleCode.FINANCE_STAFF);
    var admin = sessions.staff("qr-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    var student = approvedStudent("qr-upload-owner", "STUDYING");
    var invoice = issue(student, LocalDate.of(2026, 11, 1), 100);
    var destination = data(read(RECEIVING, financeActor), 200).path("items");
    var version = destination.isEmpty() ? createDestination(financeActor) : destination.get(0);
    var path = RECEIVING + "/" + version.path("id").asText() + "/qr";

    assertThat(upload(path, null, true).getStatus()).isEqualTo(401);
    assertThat(upload(path, admin, true).getStatus()).isEqualTo(403);
    assertThat(upload(path, student, true).getStatus()).isEqualTo(403);
    assertThat(upload(path, financeActor, false).getStatus()).isEqualTo(403);
    assertThat(upload(path, financeActor, true).getStatus()).isEqualTo(400);
    assertThat(
            data(read(INVOICES + "/" + invoice + "/transfer-instructions", student), 200)
                .path("state")
                .asText())
        .isEqualTo("TEXT_ONLY");
  }

  private static MockPart field(String name, String value) {
    return new MockPart(name, value.getBytes(StandardCharsets.UTF_8));
  }

  private JsonNode createDestination(TestSessions.Session actor) throws Exception {
    return changeDestination(actor, "0001", clock.instant(), null);
  }

  private JsonNode changeDestination(
      TestSessions.Session actor, String number, Instant effective, String expectedVersion)
      throws Exception {
    var body =
        json.valueToTree(
            Map.of(
                "requestId",
                UUID.randomUUID(),
                "bank",
                "MB",
                "beneficiary",
                "SYNTHETIC DORMITORY",
                "accountNumber",
                number,
                "effectiveFrom",
                effective,
                "reason",
                "Synthetic QR test destination"));
    ((tools.jackson.databind.node.ObjectNode) body)
        .put("expectedCurrentVersionId", expectedVersion);
    return data(
        mvc.perform(
                post(RECEIVING)
                    .cookie(actor.cookie(), new Cookie("XSRF-TOKEN", CSRF))
                    .header("X-XSRF-TOKEN", CSRF)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body)))
            .andReturn()
            .getResponse(),
        200);
  }

  @Test
  @Order(3)
  @Tag("AC-S2-F16-002-02")
  @Tag("AC-S2-F16-002-03")
  @Tag("BR-S2-PAY-02")
  void servesOneVerifiedQrAndKeepsInvoiceTextIndependent() throws Exception {
    var operator = sessions.staff("qr-upload-finance", RoleCode.FINANCE_STAFF);
    var owner = approvedStudent("qr-two-invoices", "STUDYING");
    var invoice = issue(owner, LocalDate.of(2026, 11, 1), 100);
    var another = issue(owner, LocalDate.of(2026, 12, 1), 200);
    var versions = data(read(RECEIVING, operator), 200).path("items");
    var account = versions.isEmpty() ? createDestination(operator) : versions.get(0);
    String uploadPath = RECEIVING + "/" + account.path("id").asText() + "/qr";
    UUID requestId = UUID.randomUUID();
    byte[] qr = syntheticMbPng();
    var saved = data(upload(uploadPath, operator, true, requestId, qr), 200);
    assertThat(data(upload(uploadPath, operator, true, requestId, qr), 200)).isEqualTo(saved);
    assertThat(upload(uploadPath, operator, true, UUID.randomUUID(), qr).getStatus())
        .isEqualTo(409);
    assertThat(upload(uploadPath, operator, true).getStatus()).isEqualTo(400);

    String firstPath = INVOICES + "/" + invoice + "/transfer-instructions";
    var first = data(read(firstPath, owner), 200);
    var second = data(read(INVOICES + "/" + another + "/transfer-instructions", owner), 200);
    assertThat(first.path("state").asText()).isEqualTo("AVAILABLE");
    assertThat(second.path("state").asText()).isEqualTo("AVAILABLE");
    assertThat(first.path("qrPngBase64").asText()).isNotBlank();
    assertThat(second.path("qrPngBase64")).isEqualTo(first.path("qrPngBase64"));
    assertThat(first.at("/fields/suggestedVnd").asText()).isEqualTo("100");
    assertThat(second.at("/fields/suggestedVnd").asText()).isEqualTo("200");
    assertThat(second.at("/fields/invoiceReference"))
        .isNotEqualTo(first.at("/fields/invoiceReference"));

    receive(owner, invoice, 40, issuedAt.plusSeconds(1));
    var after = data(read(firstPath, owner), 200);
    assertThat(after.at("/fields/suggestedVnd").asText()).isEqualTo("60");
    assertThat(after.at("/fields/invoiceReference"))
        .isEqualTo(first.at("/fields/invoiceReference"));
    assertThat(after.path("qrPngBase64")).isEqualTo(first.path("qrPngBase64"));

    receive(owner, invoice, 60, issuedAt.plusSeconds(2));
    var settled = data(read(firstPath, owner), 200);
    assertThat(settled.path("state").asText()).isEqualTo("SETTLED");
    assertThat(settled.has("fields")).isFalse();
    assertThat(settled.has("qrPngBase64")).isFalse();

    var oldVersion = UUID.fromString(account.path("id").asText());
    assertThatThrownBy(
            () -> jdbc.update("DELETE FROM finance_receiving_qr WHERE version_id=?", oldVersion))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("Finance history is append-only");
    assertThatThrownBy(() ->
            jdbc.update(
                """
                INSERT INTO finance_receiving_qr(version_id,png,recorded_by,recorded_at) VALUES (?,?,?,?)
                """,
                UUID.randomUUID(),
                qr,
                finance,
                Timestamp.from(clock.instant())))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("finance_receiving_qr_version_id_fkey");

    var activates = clock.instant().plusSeconds(1);
    changeDestination(operator, "0002", activates, oldVersion.toString());
    var anotherPath = INVOICES + "/" + another + "/transfer-instructions";
    assertThat(data(read(anotherPath, owner), 200).path("qrPngBase64"))
        .isEqualTo(second.path("qrPngBase64"));
    clock.set(activates);
    var rotated = data(read(anotherPath, owner), 200);
    assertThat(rotated.path("state").asText()).isEqualTo("TEXT_ONLY");
    assertThat(rotated.at("/fields/accountNumber").asText()).isEqualTo("0002");
    assertThat(rotated.has("qrPngBase64")).isFalse();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_receiving_qr WHERE version_id=?",
                Long.class,
                oldVersion))
        .isEqualTo(1L);
  }

  private void receive(TestSessions.Session owner, UUID invoice, int amount, Instant at) {
    tx.executeWithoutResult(ignored -> {
      guards.lock(Set.of(owner.accountId()));
      jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
      UUID leg = UUID.randomUUID();
      publication.publish(
          List.of(
              new PublicationWriteRepository.Posting(
                  leg,
                  invoice,
                  PublicationWriteRepository.Kind.RECEIPT,
                  BigInteger.valueOf(-amount),
                  UUID.randomUUID(),
                  finance)),
          List.of(),
          at);
      VerifiedReceiptFixtures.retain(jdbc, leg);
    });
  }

  private static byte[] syntheticMbPng() throws Exception {
    String account = "000697042201040001";
    String napas = "0010A000000727" + "01" + account.length() + account + "0208QRIBFTTA";
    String payload =
        "00020101021138" + napas.length() + napas + "53037045802VN5919SYNTHETIC DORMITORY6304";
    int crc = 0xffff;
    for (char character : payload.toCharArray()) {
      crc ^= character << 8;
      for (int bit = 0; bit < 8; bit++) {
        crc = ((crc << 1) ^ ((crc & 0x8000) != 0 ? 0x1021 : 0)) & 0xffff;
      }
    }
    var matrix =
        new QRCodeWriter()
            .encode(
                payload + HexFormat.of().withUpperCase().toHexDigits((short) crc),
                BarcodeFormat.QR_CODE,
                256,
                256);
    var image = new BufferedImage(256, 256, BufferedImage.TYPE_BYTE_BINARY);
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        image.setRGB(x, y, matrix.get(x, y) ? 0xff000000 : 0xffffffff);
      }
    }
    var out = new ByteArrayOutputStream();
    assertThat(ImageIO.write(image, "png", out)).isTrue();
    return out.toByteArray();
  }

  private MockHttpServletResponse upload(String path, TestSessions.Session actor, boolean csrf)
      throws Exception {
    return upload(path, actor, csrf, UUID.randomUUID(), new byte[] {1, 2, 3});
  }

  private MockHttpServletResponse upload(
      String path, TestSessions.Session actor, boolean csrf, UUID requestId, byte[] bytes)
      throws Exception {
    var qr = new MockPart("qr", "synthetic.png", bytes);
    qr.getHeaders().setContentType(MediaType.IMAGE_PNG);
    var request =
        multipart(HttpMethod.PUT, path)
            .part(
                qr,
                new MockPart("requestId", requestId.toString().getBytes(StandardCharsets.UTF_8)));
    if (actor != null) request.cookie(actor.cookie());
    if (csrf) request.cookie(new Cookie("XSRF-TOKEN", CSRF)).header("X-XSRF-TOKEN", CSRF);
    return mvc.perform(request).andReturn().getResponse();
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
