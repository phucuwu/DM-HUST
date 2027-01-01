package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
 * A late or corrected residency record after issuance, over the routes with the production
 * admission: Finance records it as the source of one student's month and only the difference is
 * posted.
 */
class FinanceResidencyCorrectionHttpIT extends ResidencyIT {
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
    var response = send(actor, path, body);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
    return json.readTree(response.getContentAsString()).get("data");
  }

  private MockHttpServletResponse send(TestSessions.Session actor, String path, Map<String, ?> body)
      throws Exception {
    return mvc.perform(
            MockMvcRequestBuilders.post("/api/finance" + path)
                .contentType("application/json")
                .content(json.writeValueAsString(body))
                .cookie(actor.cookie())
                .cookie(new Cookie("XSRF-TOKEN", "residency"))
                .header("X-XSRF-TOKEN", "residency"))
        .andReturn()
        .getResponse();
  }

  private static final AtomicInteger RUNS = new AtomicInteger();

  private record Month(
      TestSessions.Session finance,
      UUID room,
      UUID first,
      UUID second,
      UUID invoice,
      UUID electricity) {}

  private UUID twin() {
    return fixtures
        .housing()
        .room(
            building,
            "3",
            fixtures
                .housing()
                .roomType(HousingFixtures.unique("Twin"), 2, 3_100_000L, "ACTIVE", SINCE),
            SINCE);
  }

  /** March issued to two co-residents of one metered room, both resident all month. */
  private Month issuedMarch() throws Exception {
    var room = twin();
    UUID first = allocated(room), second = allocated(room);
    clock.set(ARRIVAL);
    checkIn(first, null);
    checkIn(second, null);
    var month = prepared(room, first, second);
    issue(month);
    return new Month(month.finance(), room, first, second, invoiceOf(first), month.electricity());
  }

  private String batchId;
  private String batchRevision;

  /** The metered room's March prepared, not issued. */
  private Month prepared(UUID room, UUID first, UUID second) throws Exception {
    // The ledger is read as of now, so the clock never goes back between the tests.
    clock.set(hanoi(APR_1.plusDays(RUNS.getAndIncrement()), 9));
    var electricity = metered(room, Meter.Utility.ELECTRICITY, "kWh", "1000", "1100", "3000");
    metered(room, Meter.Utility.WATER, "m3", "50", "60", "10000");
    var finance =
        new TestSessions(jdbc, signIn, codec)
            .staff(HousingFixtures.unique("f15-residency"), RoleCode.FINANCE_STAFF);
    prepare(finance, List.of(studentOf(first), studentOf(second)));
    return new Month(finance, room, first, second, null, electricity);
  }

  private void prepare(TestSessions.Session finance, List<UUID> students) throws Exception {
    var batch =
        post(
            finance,
            "/billing-batches",
            201,
            Map.of(
                "billingMonth", MAR_1.toString(),
                "studentAccountIds", students,
                "requestId", UUID.randomUUID()));
    batchId = batch.get("id").asText();
    batchRevision = batch.get("revision").asText();
  }

  private void issue(Month month) throws Exception {
    post(
        month.finance(),
        "/billing-batches/" + batchId + "/issue",
        200,
        Map.of(
            "expectedRevision",
            batchRevision,
            "dueDate",
            "2027-04-30",
            "requestId",
            UUID.randomUUID()));
    clock.set(clock.instant().plusSeconds(60));
  }

  private String state(UUID assignment) {
    return jdbc.queryForObject(
        "SELECT state FROM finance_month_result WHERE student_account_id=? AND billing_month=?",
        String.class,
        studentOf(assignment),
        MAR_1);
  }

  private long invoices(UUID assignment) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM finance_invoice i JOIN finance_month_result m"
            + " ON m.id=i.month_result_id WHERE m.student_account_id=?",
        Long.class,
        studentOf(assignment));
  }

  /** The invoice row and its lines, as stored. */
  private List<Map<String, Object>> stored(UUID invoice) {
    var rows =
        new ArrayList<>(
            jdbc.queryForList("SELECT i::text FROM finance_invoice i WHERE id=?", invoice));
    rows.addAll(
        jdbc.queryForList(
            "SELECT l::text FROM finance_invoice_line l WHERE invoice_id=? ORDER BY id", invoice));
    assertThat(rows).hasSizeGreaterThan(1);
    return rows;
  }

  private BigDecimal posted(UUID invoice) {
    return adjustments(invoice).stream().reduce(original(invoice), BigDecimal::add);
  }

  private UUID invoiceOf(UUID assignment) {
    return jdbc.queryForObject(
        "SELECT i.id FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id"
            + " WHERE m.student_account_id=? AND m.billing_month=?",
        UUID.class,
        studentOf(assignment),
        MAR_1);
  }

  private String path(UUID assignment) {
    return "/billing-results/"
        + jdbc.queryForObject(
            "SELECT id FROM finance_month_result WHERE student_account_id=? AND billing_month=?",
            UUID.class,
            studentOf(assignment),
            MAR_1)
        + "/residency-corrections";
  }

  private Map<String, Object> correction(UUID assignment) {
    var evidenceId = proof(FinanceEvidence.Kind.CORRECTION, clock.instant());
    clock.set(clock.instant().plusSeconds(60));
    return Map.of(
        "requestId",
        UUID.randomUUID(),
        "sourceCorrectionId",
        UUID.randomUUID(),
        "expectedRevision",
        jdbc.queryForObject(
            "SELECT revision::text FROM finance_month_result WHERE student_account_id=?",
            String.class,
            studentOf(assignment)),
        "evidenceReference",
        evidenceId,
        "reason",
        "Checkout recorded late");
  }

  private List<BigDecimal> adjustments(UUID invoice) {
    return jdbc.queryForList(
        "SELECT amount FROM finance_adjustment WHERE invoice_id=? ORDER BY posted_at",
        BigDecimal.class,
        invoice);
  }

  private BigDecimal original(UUID invoice) {
    return jdbc.queryForObject(
        "SELECT original_total FROM finance_invoice WHERE id=?", BigDecimal.class, invoice);
  }

  private long origins(UUID assignment) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM finance_source_correction c JOIN finance_month_result m"
            + " ON m.id=c.source_id WHERE c.source_kind='RESIDENCY' AND m.student_account_id=?",
        Long.class,
        studentOf(assignment));
  }

  private static BigDecimal total(JsonNode response) {
    return new BigDecimal(response.get("cases").get(0).get("totalVnd").asText());
  }

  @Test
  @Tag("AC-S2-F15-004-06")
  @Tag("AC-S2-F15-007-02")
  void aLateCheckoutIsPostedOnceAsTheDifferenceAgainstWhatIsAlreadyPosted() throws Exception {
    var month = issuedMarch();
    var invoice = month.invoice();
    assertThat(original(invoice)).isEqualByComparingTo("3300000");

    // Nothing changed in D's record: refused, and nothing is retained.
    post(month.finance(), path(month.first()), 409, correction(month.first()));
    assertThat(origins(month.first())).isZero();

    checkOut(month.first(), hanoi(LocalDate.of(2027, 3, 21), 9));
    var body = correction(month.first());
    var posted = post(month.finance(), path(month.first()), 200, body);
    // 20 of 31 nights: rent 2,000,000 and 20 of 51 room nights of 400,000 utility.
    assertThat(total(posted)).isBetween(new BigDecimal("2156860"), new BigDecimal("2156864"));
    assertThat(adjustments(invoice))
        .singleElement()
        .satisfies(
            a -> assertThat(a).isEqualByComparingTo(total(posted).subtract(original(invoice))));
    assertThat(original(invoice)).isEqualByComparingTo("3300000");
    assertThat(origins(month.first())).isOne();

    // A replay returns the original outcome; a repeat under another identity finds nothing new.
    assertThat(post(month.finance(), path(month.first()), 200, body)).isEqualTo(posted);
    post(month.finance(), path(month.first()), 409, correction(month.first()));
    assertThat(adjustments(invoice)).hasSize(1);

    // The co-resident's own facts did not move, but their share of the room utility did.
    var other = post(month.finance(), path(month.second()), 200, correction(month.second()));
    var otherInvoice = invoiceOf(month.second());
    assertThat(adjustments(otherInvoice))
        .singleElement()
        .satisfies(
            a -> assertThat(a).isEqualByComparingTo(total(other).subtract(original(otherInvoice))));

    // The late record is withdrawn: the facts equal the issued basis again, so what was posted
    // has to be taken back by a second linked adjustment.
    reverse(event(month.first(), "CHECKED_OUT"));
    clock.set(clock.instant().plusSeconds(60));
    var restored = post(month.finance(), path(month.first()), 200, correction(month.first()));
    assertThat(total(restored)).isEqualByComparingTo(original(invoice));
    assertThat(adjustments(invoice)).hasSize(2);
    assertThat(adjustments(invoice).stream().reduce(BigDecimal.ZERO, BigDecimal::add))
        .isEqualByComparingTo("0");
    assertThat(origins(month.first())).isEqualTo(2);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE event_type='CHARGE_ADJUSTED'"
                    + " AND reason='Checkout recorded late'",
                Long.class))
        .isGreaterThanOrEqualTo(3);
  }

  @Test
  @Tag("AC-S2-F15-007-02")
  void racingRequestsPostTheDifferenceOnce() throws Exception {
    var month = issuedMarch();
    checkOut(month.first(), hanoi(LocalDate.of(2027, 3, 21), 9));
    var path = path(month.first());
    var bodies = List.of(correction(month.first()), correction(month.first()));
    var start = new CyclicBarrier(2);
    var statuses = new ArrayList<Integer>();
    try (var pool = Executors.newFixedThreadPool(2)) {
      var calls =
          bodies.stream()
              .map(body ->
                  pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return send(month.finance(), path, body).getStatus();
                  }))
              .toList();
      for (var call : calls) statuses.add(call.get(60, TimeUnit.SECONDS));
    }
    assertThat(statuses).containsExactlyInAnyOrder(200, 409);
    assertThat(adjustments(month.invoice())).hasSize(1);
    assertThat(origins(month.first())).isOne();
  }

  @Test
  @Tag("AC-S2-F15-004-06")
  @Tag("AC-S2-F15-007-02")
  void aCorrectedCheckInIsAdjustedAndCorrectedAgainWithoutTouchingTheOriginal() throws Exception {
    var month = issuedMarch();
    var invoice = month.invoice();
    var before = stored(invoice);

    correct(event(month.first(), "CHECKED_IN"), hanoi(MAR_1.plusDays(10), 9));
    var once = post(month.finance(), path(month.first()), 200, correction(month.first()));
    // 21 of 31 nights: rent 2,100,000 and 21 of 52 room nights of 400,000 utility.
    assertThat(total(once)).isBetween(new BigDecimal("2261537"), new BigDecimal("2261540"));
    assertThat(posted(invoice)).isEqualByComparingTo(total(once));

    // The correction itself was wrong: another linked entry, for the difference from the first.
    correct(event(month.first(), "CHECKED_IN"), hanoi(MAR_1.plusDays(5), 9));
    var twice = post(month.finance(), path(month.first()), 200, correction(month.first()));
    assertThat(total(twice)).isGreaterThan(total(once)).isLessThan(original(invoice));
    assertThat(adjustments(invoice)).hasSize(2);
    assertThat(adjustments(invoice).getLast())
        .isEqualByComparingTo(total(twice).subtract(total(once)));
    assertThat(posted(invoice)).isEqualByComparingTo(total(twice));

    assertThat(stored(invoice)).isEqualTo(before);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT c.id) FROM finance_adjustment a"
                    + " JOIN finance_source_correction c ON c.id=a.source_correction_identity"
                    + " WHERE a.invoice_id=? AND c.source_kind='RESIDENCY'"
                    + " AND c.evidence_reference IS NOT NULL AND c.recorded_at IS NOT NULL",
                Long.class,
                invoice))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-004-06")
  void aLateTransferPostsTheDifferenceOfBothRooms() throws Exception {
    var month = issuedMarch();
    var other = twin();
    metered(other, Meter.Utility.ELECTRICITY, "kWh", "0", "10", "3000");
    metered(other, Meter.Utility.WATER, "m3", "0", "1", "10000");
    transfer(month.first(), other, hanoi(MAR_1.plusDays(15), 9));

    var moved = post(month.finance(), path(month.first()), 200, correction(month.first()));
    assertThat(adjustments(month.invoice())).hasSize(1);
    assertThat(posted(month.invoice())).isEqualByComparingTo(total(moved));
    assertThat(origins(month.first())).isOne();
  }

  @Test
  @Tag("AC-S2-F15-004-06")
  void aLateCheckInReopensTheNoChargeMonthInsteadOfAdjustingIt() throws Exception {
    var room = twin();
    UUID first = allocated(room), late = allocated(room);
    clock.set(ARRIVAL);
    checkIn(first, null);
    var month = prepared(room, first, late);
    issue(month);
    assertThat(state(late)).isEqualTo("NO_CHARGE");

    checkIn(late, hanoi(MAR_1.plusDays(10), 9));
    var reopened = post(month.finance(), path(late), 200, correction(late));
    assertThat(total(reopened)).isPositive();
    assertThat(state(late)).isEqualTo("PREVIEW");
    assertThat(invoices(late)).isZero();
    post(month.finance(), path(late), 409, correction(late));

    prepare(month.finance(), List.of(studentOf(late)));
    issue(month);
    assertThat(original(invoiceOf(late))).isEqualByComparingTo(total(reopened));
    assertThat(adjustments(invoiceOf(late))).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-004-06")
  void anUnissuedPreviewIsRecalculatedAndNothingIsPosted() throws Exception {
    var room = twin();
    UUID first = allocated(room), second = allocated(room);
    clock.set(ARRIVAL);
    checkIn(first, null);
    checkIn(second, null);
    var month = prepared(room, first, second);
    checkOut(first, hanoi(LocalDate.of(2027, 3, 21), 9));

    var body = correction(first);
    var saved = post(month.finance(), path(first), 200, body);
    assertThat(saved.get("revision").asText()).isNotEqualTo(body.get("expectedRevision"));
    assertThat(state(first)).isEqualTo("PREVIEW");
    assertThat(invoices(first)).isZero();
    assertThat(origins(first)).isOne();
    post(month.finance(), path(first), 409, correction(first));
  }

  @Test
  @Tag("AC-S2-F15-004-06")
  void aPassedExpectedEndDoesNotEndACheckedInStay() throws Exception {
    var room = twin();
    UUID overstaying = allocated(room, studying(), FEB_1, MAR_1.plusDays(9));
    UUID second = allocated(room);
    clock.set(ARRIVAL);
    checkIn(overstaying, null);
    checkIn(second, null);
    var month = prepared(room, overstaying, second);
    issue(month);
    var invoice = invoiceOf(overstaying);
    // All 31 nights, and the passed expected end is no residency change.
    assertThat(original(invoice)).isEqualByComparingTo("3300000");
    post(month.finance(), path(overstaying), 409, correction(overstaying));

    checkOut(overstaying, hanoi(LocalDate.of(2027, 3, 21), 9));
    var ended = post(month.finance(), path(overstaying), 200, correction(overstaying));
    assertThat(posted(invoice)).isEqualByComparingTo(total(ended));
    assertThat(total(ended)).isBetween(new BigDecimal("2156860"), new BigDecimal("2156864"));
  }

  @Test
  @Tag("AC-S2-F15-007-02")
  void aResidencyChangePostedByAReadingCorrectionCanBeTakenBack() throws Exception {
    var month = issuedMarch();
    var invoice = month.invoice();
    checkOut(month.first(), hanoi(LocalDate.of(2027, 3, 21), 9));
    var reading = new HashMap<String, Object>(correction(month.first()));
    reading.putAll(
        Map.of(
            "expectedRevision", "1",
            "registerValue", "1120",
            "observedAt", CLOSE.toString(),
            "unit", "kWh"));
    post(month.finance(), "/readings/" + month.electricity() + "/corrections", 201, reading);
    assertThat(adjustments(invoice)).hasSize(1);

    // The residency is back to the issued one, but the posted charges are not.
    reverse(event(month.first(), "CHECKED_OUT"));
    clock.set(clock.instant().plusSeconds(60));
    var back = post(month.finance(), path(month.first()), 200, correction(month.first()));
    assertThat(total(back)).isEqualByComparingTo("3330000");
    assertThat(posted(invoice)).isEqualByComparingTo("3330000");
    post(month.finance(), path(month.first()), 409, correction(month.first()));
    assertThat(adjustments(invoice)).hasSize(2);
  }
}
