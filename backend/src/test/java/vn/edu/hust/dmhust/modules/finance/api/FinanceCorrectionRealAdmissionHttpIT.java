package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.EvidenceWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterAssignmentWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.TariffWriteRepository;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * A reading correction over the routes as {@code application.yml} switches them on, with the
 * production {@code MonthlyChargeAdmission} (real residency, rent, readings and tariffs). {@code
 * FinanceCorrectionWritesHttpIT} covers the other cases with a fixture admission.
 */
class FinanceCorrectionRealAdmissionHttpIT extends ResidencyIT {
  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);
  private static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);
  private static final Instant OPEN = hanoi(MAR_1, 0);
  private static final Instant CLOSE = hanoi(APR_1, 0);

  /**
   * Its own database: a correction recalculates every open preview of the month, so previews left
   * by other tests on the shared one would refuse it.
   */
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/test-fixtures.xml");

  @DynamicPropertySource
  static void ownDatabase(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", () -> URL);
  }

  @Autowired private ManageSessionHandler signIn;
  @Autowired private DmsJwtCodec codec;
  @Autowired private EvidenceWriteRepository evidence;
  @Autowired private MeterWriteRepository meters;
  @Autowired private MeterAssignmentWriteRepository assignments;
  @Autowired private TariffWriteRepository tariffs;
  @Autowired private ReadingWriteRepository readings;

  private UUID proof(FinanceEvidence.Kind kind, Instant at) {
    var id = UUID.randomUUID();
    new TransactionTemplate(transactions)
        .executeWithoutResult(s ->
            evidence.store(
                FinanceEvidence.create(
                    id,
                    kind,
                    "text/plain",
                    "Synthetic register values".getBytes(StandardCharsets.UTF_8),
                    staff,
                    at)));
    return id;
  }

  /** A March meter of the room; returns its closing reading. */
  private UUID metered(
      UUID room, Meter.Utility utility, String unit, String opening, String closing, String price) {
    var source = proof(FinanceEvidence.Kind.READING_SOURCE, OPEN.minusSeconds(3600));
    var meter = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    return new TransactionTemplate(transactions)
        .execute(s -> {
          meters.insert(Meter.create(meter, utility, unit, meter.toString(), null));
          assignments.insert(
              assignment,
              new MeterAssignmentPolicy.Assignment(
                  meter, room, utility, OPEN.minusSeconds(86_400), null),
              source,
              staff,
              OPEN);
          tariffs.insert(
              UUID.randomUUID(),
              new UtilityTariff.Rate(assignment, utility, MAR_1, new BigDecimal(price), 1, false),
              staff,
              OPEN);
          return readings
              .insertAll(
                  List.of(
                      reading(meter, OPEN, opening, unit, source),
                      reading(meter, CLOSE, closing, unit, source)))
              .getLast();
        });
  }

  private AcceptedReading reading(UUID meter, Instant at, String value, String unit, UUID source) {
    return new AcceptedReading(
        new MeterReadingPolicy.Reading(meter, at, new BigDecimal(value), unit),
        source,
        staff,
        CLOSE.plusSeconds(3600));
  }

  private JsonNode post(TestSessions.Session actor, String path, int status, Map<String, ?> body)
      throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                MockMvcRequestBuilders.post("/api/finance" + path)
                    .contentType("application/json")
                    .content(json.writeValueAsString(body))
                    .cookie(actor.cookie())
                    .cookie(new Cookie("XSRF-TOKEN", "real-admission"))
                    .header("X-XSRF-TOKEN", "real-admission"))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
    return json.readTree(response.getContentAsString()).get("data");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void aCorrectedReadingAdjustsEveryIssuedCoResidentThroughTheProductionAdmission()
      throws Exception {
    assertThat(jdbc.queryForObject("SELECT current_database()", String.class))
        .as("not the shared database")
        .isEqualTo(URL.replaceAll(".*/([^/?]+).*", "$1"));
    var room =
        fixtures
            .housing()
            .room(
                building,
                "3",
                fixtures
                    .housing()
                    .roomType(HousingFixtures.unique("Twin"), 2, 3_100_000L, "ACTIVE", SINCE),
                SINCE);
    UUID first = allocated(room), second = allocated(room);
    clock.set(ARRIVAL);
    checkIn(first, null);
    checkIn(second, null);
    clock.set(hanoi(APR_1, 9));
    // 100 kWh at 3,000 is 300,000: 150,000 each. 10 m3 at 10,000 is 100,000: 50,000 each.
    var closing = metered(room, Meter.Utility.ELECTRICITY, "kWh", "1000", "1100", "3000");
    metered(room, Meter.Utility.WATER, "m3", "50", "60", "10000");
    var students = List.of(studentOf(first), studentOf(second));
    var finance =
        new TestSessions(jdbc, signIn, codec).staff("f15-real-admission", RoleCode.FINANCE_STAFF);

    var batch =
        post(
            finance,
            "/billing-batches",
            201,
            Map.of(
                "billingMonth", MAR_1.toString(),
                "studentAccountIds", students,
                "requestId", UUID.randomUUID()));
    var issued =
        post(
            finance,
            "/billing-batches/" + batch.get("id").asText() + "/issue",
            200,
            Map.of(
                "expectedRevision", batch.get("revision").asText(),
                "dueDate", "2027-04-30",
                "requestId", UUID.randomUUID()));
    assertThat(issued.get("invoiceIds")).hasSize(2);

    clock.set(clock.instant().plusSeconds(60));
    var correctionProof = proof(FinanceEvidence.Kind.CORRECTION, clock.instant());
    clock.set(clock.instant().plusSeconds(60));
    var body =
        Map.of(
            "requestId",
            UUID.randomUUID(),
            "sourceCorrectionId",
            UUID.randomUUID(),
            "expectedRevision",
            "1",
            "registerValue",
            "1120",
            "observedAt",
            CLOSE.toString(),
            "unit",
            "kWh",
            "evidenceReference",
            correctionProof,
            "reason",
            "Misread meter");
    var corrected = post(finance, "/readings/" + closing + "/corrections", 201, body);
    assertThat(corrected.get("revision").asText()).isEqualTo("2");
    // The replay returns the original outcome and posts nothing more.
    assertThat(post(finance, "/readings/" + closing + "/corrections", 201, body))
        .isEqualTo(corrected);

    // 120 kWh is 360,000: 30,000 more for each co-resident; the originals are untouched.
    for (var invoice : issued.get("invoiceIds")) {
      var id = UUID.fromString(invoice.asText());
      assertThat(
              jdbc.queryForObject(
                  "SELECT original_total FROM finance_invoice WHERE id=?", BigDecimal.class, id))
          .isEqualByComparingTo("3300000");
      assertThat(
              jdbc.queryForList(
                  "SELECT amount FROM finance_adjustment WHERE invoice_id=?", BigDecimal.class, id))
          .singleElement()
          .satisfies(amount -> assertThat(amount).isEqualByComparingTo("30000"));
    }
  }
}
