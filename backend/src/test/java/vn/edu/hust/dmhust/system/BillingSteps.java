package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.system.Actor.Reply;
import vn.edu.hust.dmhust.system.JourneySupport.Route;

/**
 * The Finance steps both journeys need (tasks T009, T010, T014), each one a request to a public
 * route by the signed-in Finance actor or the student: meters, assignments, tariffs, readings, the
 * month's batch, the receiving account, the payment claim and its receipt. Nothing here writes to
 * the database or calls a handler.
 */
final class BillingSteps {

  /** The S2-F15 routes that give a room its metered charge. */
  static final Route[] METERING =
      new Route[] {
        new Route("POST", "/api/finance/evidence"),
        new Route("POST", "/api/finance/meters"),
        new Route("POST", "/api/finance/meters/{meterId}/assignments"),
        new Route("POST", "/api/finance/utility-tariffs"),
        new Route("POST", "/api/finance/meter-imports"),
        new Route("POST", "/api/finance/meter-imports/{importId}/accept")
      };

  /** The S2-F15 billing-batch routes (contracts/http-api.md of 015). */
  static final Route[] BILLING =
      new Route[] {
        new Route("POST", "/api/finance/billing-batches"),
        new Route("GET", "/api/finance/billing-batches/{batchId}"),
        new Route("POST", "/api/finance/billing-batches/{batchId}/issue"),
        new Route("GET", "/api/finance/invoices/{invoiceId}")
      };

  /** The S2-F16 routes a student pays with (016 http-handoff). */
  static final Route[] CLAIM =
      new Route[] {
        new Route("GET", "/api/me/invoices/{id}"),
        new Route("POST", "/api/me/invoices/{id}/payment-claims")
      };

  /** The S2-F16 Finance routes of a receipt. */
  static final Route[] RECEIPT =
      new Route[] {
        new Route("GET", "/api/finance/receiving-instructions"),
        new Route("POST", "/api/finance/receiving-instructions"),
        new Route("POST", "/api/finance/payment-claims/{id}/confirm")
      };

  /** One meter of a room, with its unit, monthly register values and price per unit. */
  record MeterPlan(String utility, String unit, String opening, String closing, String price) {}

  /** A meter put on a room, with the plan it follows. */
  record RoomMeter(UUID meter, MeterPlan plan) {}

  private final Actor finance;
  private final ObjectMapper json;

  BillingSteps(Actor finance, ObjectMapper json) {
    this.finance = finance;
    this.json = json;
  }

  static Route[] concat(Route[]... groups) {
    List<Route> all = new ArrayList<>();
    for (Route[] group : groups) {
      all.addAll(List.of(group));
    }
    return all.toArray(Route[]::new);
  }

  /** A document a PDF reader opens; the claim and receipt routes parse what they are given. */
  static byte[] pdf() {
    try (var document = new PDDocument();
        var output = new ByteArrayOutputStream()) {
      document.addPage(new PDPage());
      document.save(output);
      return output.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String id() {
    return UUID.randomUUID().toString();
  }

  private static Reply expect(int status, Reply reply) {
    assertThat(reply.status()).as(reply.toString()).isEqualTo(status);
    return reply;
  }

  private UUID evidence(String kind, MediaType type, String content) {
    Reply stored =
        finance.postRaw(
            "/api/finance/evidence?kind=" + kind + "&requestId=" + id(),
            type,
            content.getBytes(StandardCharsets.UTF_8));
    return expect(201, stored).id("id");
  }

  /**
   * Creates one meter per plan, assigns it to {@code room} from {@code from} and schedules its
   * tariff from {@code firstMonth}. A tariff is scheduled before its month starts (S2-F15 003-01).
   */
  List<RoomMeter> equip(UUID room, Instant from, YearMonth firstMonth, List<MeterPlan> plans) {
    List<RoomMeter> meters = new ArrayList<>();
    for (MeterPlan plan : plans) {
      Reply meter =
          expect(
              201,
              finance.post(
                  "/api/finance/meters",
                  Map.of(
                      "requestId", id(),
                      "utility", plan.utility(),
                      "unit", plan.unit(),
                      "identifier", SystemIT.code("CT"))));
      Map<String, Object> assignment = new LinkedHashMap<>();
      assignment.put("requestId", id());
      assignment.put("roomId", room.toString());
      assignment.put("effectiveFrom", from.toString());
      assignment.put("effectiveTo", null);
      assignment.put(
          "evidenceReference",
          evidence("REPLACEMENT", MediaType.TEXT_PLAIN, "Biên bản lắp công tơ " + plan.utility())
              .toString());
      assignment.put("expectedRevision", meter.data().get("revision").asText());
      Reply assigned =
          expect(
              200,
              finance.post("/api/finance/meters/" + meter.id("id") + "/assignments", assignment));
      assertThat(assigned.data().get("roomId").asText()).isEqualTo(room.toString());
      Reply tariff =
          expect(
              201,
              finance.post(
                  "/api/finance/utility-tariffs",
                  Map.of(
                      "requestId", id(),
                      "meterAssignmentId", assigned.id("id").toString(),
                      "expectedRevision", assigned.data().get("revision").asText(),
                      "utility", plan.utility(),
                      "effectiveMonth", firstMonth.atDay(1).toString(),
                      "unitPrice", plan.price())));
      assertThat(tariff.data().get("unitPrice").asText()).isEqualTo(plan.price());
      meters.add(new RoomMeter(meter.id("id"), plan));
    }
    return meters;
  }

  /** Imports and accepts the opening and closing reading of {@code month} for each meter. */
  void recordMonth(YearMonth month, List<RoomMeter> meters) {
    UUID proof = evidence("READING_SOURCE", MediaType.TEXT_PLAIN, "Ảnh chụp công tơ " + month);
    List<Map<String, String>> rows = new ArrayList<>();
    for (RoomMeter meter : meters) {
      rows.add(row(meter, monthStart(month), meter.plan().opening(), proof));
      rows.add(row(meter, monthStart(month.plusMonths(1)), meter.plan().closing(), proof));
    }
    importRows(rows);
  }

  /** Imports and accepts one register value per meter, observed at the start of {@code month}. */
  void recordStartOf(YearMonth month, List<RoomMeter> meters, List<String> values) {
    UUID proof = evidence("READING_SOURCE", MediaType.TEXT_PLAIN, "Ảnh chụp công tơ " + month);
    List<Map<String, String>> rows = new ArrayList<>();
    for (int i = 0; i < meters.size(); i++) {
      rows.add(row(meters.get(i), monthStart(month), values.get(i), proof));
    }
    importRows(rows);
  }

  /**
   * Corrects the register value {@code meter} had at the start of {@code month}. Finance then
   * adjusts the issued invoices the value was used for.
   */
  void correctStartOf(YearMonth month, RoomMeter meter, String value) {
    JsonNode reading = null;
    for (JsonNode item :
        expect(200, finance.get("/api/finance/readings?size=100&meterId=" + meter.meter()))
            .data()
            .get("items")) {
      if (Instant.parse(item.get("observedAt").asText()).equals(monthStart(month))) {
        reading = item;
      }
    }
    assertThat(reading).as("the reading of %s", month).isNotNull();
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("requestId", id());
    body.put("sourceCorrectionId", id());
    body.put("expectedRevision", reading.get("revision").asText());
    body.put("registerValue", value);
    body.put("observedAt", monthStart(month).toString());
    body.put("unit", meter.plan().unit());
    body.put(
        "evidenceReference",
        evidence("CORRECTION", MediaType.TEXT_PLAIN, "Biên bản đọc lại công tơ").toString());
    body.put("reason", "Đọc nhầm chỉ số công tơ");
    expect(
        201,
        finance.post(
            "/api/finance/readings/" + reading.get("readingId").asText() + "/corrections", body));
  }

  private void importRows(List<Map<String, String>> rows) {
    // The retained source is the submitted rows themselves (S2-F15 002-02).
    UUID source =
        evidence("READING_SOURCE", MediaType.APPLICATION_JSON, json.writeValueAsString(rows));
    Reply staged =
        expect(
            201,
            finance.post(
                "/api/finance/meter-imports",
                Map.of("requestId", id(), "sourceReference", source.toString(), "rows", rows)));
    assertThat(staged.data().get("validRows").asInt()).as(staged.toString()).isEqualTo(rows.size());
    Reply accepted =
        expect(
            200,
            finance.post(
                "/api/finance/meter-imports/" + staged.id("id") + "/accept",
                Map.of(
                    "requestId", id(),
                    "expectedRevision", staged.data().get("revision").asText())));
    assertThat(accepted.data().get("accepted").asBoolean()).isTrue();
  }

  private static Map<String, String> row(RoomMeter meter, Instant at, String value, UUID proof) {
    Map<String, String> row = new LinkedHashMap<>();
    row.put("meterId", meter.meter().toString());
    row.put("observedAt", at.toString());
    row.put("registerValue", value);
    row.put("unit", meter.plan().unit());
    row.put("evidenceReference", proof.toString());
    return row;
  }

  static Instant monthStart(YearMonth month) {
    return JourneySupport.vietnam(month.atDay(1).atStartOfDay());
  }

  /** Prepares {@code month} for one student, reads the batch back and issues it: one invoice. */
  UUID bill(YearMonth month, UUID student) {
    return bill(month, student, month.plusMonths(1).atEndOfMonth());
  }

  /** As {@link #bill(YearMonth, UUID)}, due on {@code due}. */
  UUID bill(YearMonth month, UUID student, LocalDate due) {
    Reply prepared =
        expect(
            201,
            finance.post(
                "/api/finance/billing-batches",
                Map.of(
                    "billingMonth", month.atDay(1).toString(),
                    "studentAccountIds", List.of(student.toString()),
                    "requestId", id())));
    UUID batch = prepared.id("id");
    assertThat(prepared.data().get("billingMonth").asText()).isEqualTo(month.atDay(1).toString());
    JsonNode read = expect(200, finance.get("/api/finance/billing-batches/" + batch)).data();
    assertThat(read.get("revision").asText()).isEqualTo(prepared.data().get("revision").asText());
    assertThat(read.get("cases")).hasSize(1);
    JsonNode only = read.get("cases").get(0);
    assertThat(only.get("studentAccountId").asText()).isEqualTo(student.toString());
    assertThat(only.get("complete").asBoolean()).as(only.toString()).isTrue();
    assertThat(read.get("ready").asBoolean()).as(read.toString()).isTrue();
    Reply issued =
        expect(
            200,
            finance.post(
                "/api/finance/billing-batches/" + batch + "/issue",
                Map.of(
                    "expectedRevision", read.get("revision").asText(),
                    "dueDate", due.toString(),
                    "requestId", id())));
    assertThat(issued.data().get("invoiceIds")).hasSize(1);
    return UUID.fromString(issued.data().get("invoiceIds").get(0).asText());
  }

  /** The invoice as Finance reads it. */
  JsonNode invoice(UUID invoice) {
    return expect(200, finance.get("/api/finance/invoices/" + invoice)).data();
  }

  /** Sets a receiving account valid from {@code at}; returns the account's id. */
  UUID receivingAccount(LocalDateTime at) {
    JsonNode current =
        expect(200, finance.get("/api/finance/receiving-instructions")).data().get("items");
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("requestId", id());
    body.put("bank", "Ngân hàng kiểm thử");
    body.put("beneficiary", "Ký túc xá kiểm thử");
    body.put("accountNumber", SystemIT.code("99"));
    body.put("effectiveFrom", JourneySupport.vietnam(at).toString());
    body.put("reason", "Tài khoản nhận tiền của học kỳ");
    body.put(
        "expectedCurrentVersionId", current.isEmpty() ? null : current.get(0).get("id").asText());
    return expect(200, finance.post("/api/finance/receiving-instructions", body)).id("accountId");
  }

  /** The fields of a claim, without the evidence file. */
  static Map<String, String> claimFields(LocalDate paidOn, String amountVnd) {
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("requestId", id());
    fields.put("reportedDate", paidOn.toString());
    fields.put("reportedAmountVnd", amountVnd);
    fields.put("reportedReference", "Chuyển khoản tiền phòng");
    return fields;
  }

  /** {@code student} reports a transfer for {@code invoice} with evidence; the claim is pending. */
  static UUID claim(Actor student, UUID invoice, LocalDate paidOn, String amountVnd) {
    Reply claimed =
        expect(
            200,
            student.submitForm(
                "/api/me/invoices/" + invoice + "/payment-claims",
                "evidence",
                pdf(),
                claimFields(paidOn, amountVnd)));
    assertThat(claimed.data().get("invoiceId").asText()).isEqualTo(invoice.toString());
    assertThat(claimed.data().get("status").asText()).isEqualTo("PENDING");
    return claimed.id("id");
  }

  /** Finance confirms {@code claim} against a bank extract; returns the receipt's posting. */
  UUID confirm(UUID claim, UUID account, LocalDate receivedOn, String amountVnd) {
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("requestId", id());
    fields.put("receivingAccountId", account.toString());
    fields.put("canonicalBankId", SystemIT.code("FT"));
    fields.put("receivedDate", receivedOn.toString());
    fields.put("creditedCurrency", "VND");
    fields.put("creditedAmountVnd", amountVnd);
    JsonNode decision =
        expect(
                200,
                finance.submitForm(
                    "/api/finance/payment-claims/" + claim + "/confirm",
                    "bankExtract",
                    pdf(),
                    fields))
            .data();
    assertThat(decision.get("claim").get("status").asText()).isEqualTo("CONFIRMED");
    assertThat(decision.get("receiptId").isNull()).isFalse();
    assertThat(decision.get("activePostingId").isNull()).isFalse();
    return UUID.fromString(decision.get("activePostingId").asText());
  }
}
