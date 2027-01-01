package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/**
 * Real PostgreSQL and HTTP proof of the offered correction, adjustment and reopen writes (task list
 * §2.3), with real Finance persistence, guards, publication, audit and the real prepare/issue
 * handlers.
 *
 * <p><b>Fixture, not production:</b> the {@link MonthlyChargeAdmission} is replaced by {@link
 * StubbedUtilityAdmission}, which can also be made incomplete. {@code
 * FinanceCorrectionRealAdmissionHttpIT} covers the production admission. The stub prices one WATER
 * line from the room meter's current readings in the month (last minus first, 1,000 VND per unit,
 * split equally over the students the test registered in the room). It reads the corrected reading
 * revision in the same transaction, so the deltas below follow from the correction itself.
 */
@SpringBootTest(
    properties = {
      "dms.finance.reading-correction-api.enabled=true",
      "dms.finance.adjustment-write-api.enabled=true",
      "dms.finance.result-reopen-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import({MutableClockConfig.class, FinanceCorrectionWritesHttpIT.StubbedUtilityAdmission.class})
class FinanceCorrectionWritesHttpIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

  /** One clock for every test: months are in the past, the clock only moves forward. */
  private static final Instant BASE = Instant.parse("2027-01-10T03:00:00Z");

  private static final LocalDate DUE = LocalDate.of(2027, 1, 25);
  private static final AtomicLong TICKS = new AtomicLong();

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  /** Where a registered student lives, for the stubbed utility. */
  record Home(UUID roomId, UUID roomTypeId, UUID meterId) {}

  /**
   * Fixture admission (see class comment). Registered students get the stubbed WATER share;
   * unregistered ones a complete zero. {@code INCOMPLETE} makes every calculation incomplete, as
   * production utility is today; {@code EXTRA} adds a fixed amount, standing in for a corrected
   * source this fixture does not model.
   */
  @TestConfiguration(proxyBeanMethods = false)
  static class StubbedUtilityAdmission {
    static final Map<UUID, Home> HOMES = new ConcurrentHashMap<>();
    static final Map<UUID, BigInteger> EXTRA = new ConcurrentHashMap<>();
    static final AtomicBoolean INCOMPLETE = new AtomicBoolean();

    @Bean
    @Primary
    MonthlyChargeAdmission stubbedUtilityAdmission(
        java.time.Clock clock, ReadingDirectoryReadRepository readings) {
      return (month, selected, pending) -> {
        var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var out = new ArrayList<MonthlyChargeAdmission.Calculation>();
        for (var student : pending) {
          if (INCOMPLETE.get()) {
            out.add(
                new MonthlyChargeAdmission.Calculation(
                    student,
                    month,
                    at,
                    List.of(),
                    "{\"fixture\":\"stubbed-utility\",\"utility\":\"unavailable\"}",
                    "{\"complete\":false,\"reasons\":[\"UNAVAILABLE\"]}"));
            continue;
          }
          var home = HOMES.get(student);
          var lines = new ArrayList<BillingIssueRecord.Line>();
          var consumption = BigDecimal.ZERO;
          if (home != null) {
            var from = month.atStartOfDay(VIETNAM).toInstant();
            var to = month.plusMonths(1).atStartOfDay(VIETNAM).toInstant().minusNanos(1000);
            var items =
                readings
                    .page(
                        new ReadingDirectoryReadRepository.Query(
                            home.meterId(), from, to, 0, 100, "observedAt,asc"))
                    .items();
            if (items.size() > 1)
              consumption = items.getLast().value().subtract(items.getFirst().value());
            long sharers =
                HOMES.values().stream().filter(h -> h.roomId().equals(home.roomId())).count();
            var amount =
                consumption
                    .multiply(BigDecimal.valueOf(1000))
                    .divide(BigDecimal.valueOf(sharers), 0, RoundingMode.UNNECESSARY)
                    .toBigIntegerExact()
                    .add(EXTRA.getOrDefault(student, BigInteger.ZERO));
            if (amount.signum() > 0)
              lines.add(
                  new BillingIssueRecord.Line(
                      UUID.randomUUID(),
                      home.roomId(),
                      home.roomTypeId(),
                      month,
                      BillingIssueRecord.Kind.WATER,
                      YearMonth.from(month).lengthOfMonth(),
                      YearMonth.from(month).lengthOfMonth(),
                      consumption,
                      "{\"fixture\":\"stubbed-utility\",\"amount\":\"" + amount + "\"}",
                      amount,
                      "FIXTURE-STUBBED-UTILITY",
                      "fixture-assignment",
                      "{\"fixture\":\"stubbed-utility\"}",
                      null,
                      "fixture-reading",
                      "fixture-tariff"));
          }
          out.add(
              new MonthlyChargeAdmission.Calculation(
                  student,
                  month,
                  at,
                  lines,
                  "{\"fixture\":\"stubbed-utility\",\"consumption\":\""
                      + consumption.stripTrailingZeros().toPlainString()
                      + "\",\"extra\":\""
                      + EXTRA.getOrDefault(student, BigInteger.ZERO)
                      + "\"}",
                  "{\"complete\":true,\"reasons\":[]}"));
        }
        return out;
      };
    }
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired TransactionTemplate tx;
  @Autowired MutableClock clock;
  @Autowired MeterWriteRepository meters;
  @Autowired MeterAssignmentWriteRepository assignments;
  @Autowired EvidenceWriteRepository evidence;
  @Autowired ReadingWriteRepository readingWrites;
  @Autowired SourceCorrectionWriteRepository origins;
  @Autowired ManageBillingPrepareHandler prepare;
  @Autowired ManageBillingIssueHandler issue;

  private TestSessions.Session finance;
  private HousingFixtures housing;

  /** A room with one water meter and three accepted readings on days 5, 15 and 25 of a month. */
  private record Room(
      UUID roomId, UUID roomTypeId, UUID meterId, List<UUID> readings, List<Instant> times) {}

  @BeforeEach
  void setup() {
    tick();
    finance =
        new TestSessions(jdbc, signIn, codec)
            .staff("f15-correction-http-" + UUID.randomUUID(), RoleCode.FINANCE_STAFF);
    housing = new HousingFixtures(jdbc);
    StubbedUtilityAdmission.INCOMPLETE.set(false);
  }

  private Instant tick() {
    var at = BASE.plusSeconds(TICKS.incrementAndGet());
    clock.set(at);
    return at;
  }

  private Room room(LocalDate month, String... values) {
    return room(month, null, null, null, values);
  }

  /** As above; {@code closingEvidence}, when given, is the evidence of the last reading. */
  private Room room(
      LocalDate month, BigDecimal limit, UUID meterId, UUID closingEvidence, String... values) {
    var start = LocalDate.of(2025, 1, 1);
    var type = housing.roomType("Correction-" + UUID.randomUUID(), 4, 100, "ACTIVE", start);
    var roomId = housing.room(housing.building(1), "1", type, start);
    var meter = meterId == null ? UUID.randomUUID() : meterId;
    var source = UUID.randomUUID();
    var times =
        List.of(
            month.withDayOfMonth(5).atStartOfDay(ZoneOffset.UTC).toInstant(),
            month.withDayOfMonth(15).atStartOfDay(ZoneOffset.UTC).toInstant(),
            month.withDayOfMonth(25).atStartOfDay(ZoneOffset.UTC).toInstant());
    var at = tick();
    var ids =
        tx.execute(s -> {
          evidence.store(
              FinanceEvidence.create(
                  source,
                  FinanceEvidence.Kind.READING_SOURCE,
                  "text/plain",
                  "Synthetic readings".getBytes(StandardCharsets.UTF_8),
                  finance.accountId(),
                  times.getFirst()));
          meters.insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), limit));
          assignments.insert(
              UUID.randomUUID(),
              new MeterAssignmentPolicy.Assignment(
                  meter, roomId, Meter.Utility.WATER, times.getFirst().minusSeconds(86400), null),
              source,
              finance.accountId(),
              times.getFirst());
          var rows = new ArrayList<AcceptedReading>();
          for (int i = 0; i < times.size(); i++)
            rows.add(
                new AcceptedReading(
                    new MeterReadingPolicy.Reading(
                        meter, times.get(i), new BigDecimal(values[i]), "m3"),
                    i == times.size() - 1 && closingEvidence != null ? closingEvidence : source,
                    finance.accountId(),
                    at));
          return readingWrites.insertAll(rows);
        });
    return new Room(roomId, type.id(), meter, ids, times);
  }

  private UUID student(Room room) {
    var student = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic correction','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    StubbedUtilityAdmission.HOMES.put(
        student, new Home(room.roomId(), room.roomTypeId(), room.meterId()));
    return student;
  }

  /** Prepares every student of the month, then issues only {@code issued} through the issuer. */
  private void bill(LocalDate month, Set<UUID> students, Set<UUID> issued) {
    tick();
    var prepared =
        tx.execute(s -> prepare.prepare(finance.accountId(), UUID.randomUUID(), month, students));
    if (issued.isEmpty()) return;
    tick();
    var selected = new HashMap<UUID, UUID>();
    prepared.results().stream()
        .filter(r -> issued.contains(r.studentAccountId()))
        .forEach(r -> selected.put(r.studentAccountId(), r.currentRevisionId()));
    tx.executeWithoutResult(s -> {
      jdbc.queryForList(
          "SELECT id FROM user_account WHERE id=? FOR KEY SHARE", finance.accountId());
      issue.issue(
          finance.accountId(),
          UUID.randomUUID(),
          month,
          DUE,
          batchRevision(month, selected.keySet()),
          selected);
    });
  }

  @Autowired
  vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository
      selections;

  private String batchRevision(LocalDate month, Set<UUID> students) {
    return tx.execute(
        s -> ManageBillingIssueHandler.batchRevision(selections.read(month, students)));
  }

  private UUID correctionEvidence() {
    var id = UUID.randomUUID();
    var at = tick();
    tx.executeWithoutResult(s ->
        evidence.store(
            FinanceEvidence.create(
                id,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                "Synthetic misread meter".getBytes(StandardCharsets.UTF_8),
                finance.accountId(),
                at)));
    tick();
    return id;
  }

  private UUID origin() {
    var proof = correctionEvidence();
    var id = UUID.randomUUID();
    var at = tick();
    tx.executeWithoutResult(s ->
        origins.insert(
            new SourceCorrection(
                id,
                "TARIFF",
                UUID.randomUUID(),
                "1",
                "2",
                proof,
                "Synthetic retained tariff correction",
                finance.accountId(),
                at)));
    tick();
    return id;
  }

  private Map<String, Object> correction(
      UUID requestId, Room room, int index, long revision, String value, UUID proof) {
    var body = new LinkedHashMap<String, Object>();
    body.put("requestId", requestId.toString());
    body.put("sourceCorrectionId", UUID.randomUUID().toString());
    body.put("expectedRevision", Long.toString(revision));
    body.put("registerValue", value);
    body.put("observedAt", room.times().get(index).toString());
    body.put("unit", "m3");
    body.put("evidenceReference", proof.toString());
    body.put("reason", "Misread meter");
    return body;
  }

  private MockHttpServletResponse post(String path, TestSessions.Session actor, Object body)
      throws Exception {
    var request =
        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
            .cookie(new Cookie("XSRF-TOKEN", "correction-csrf"))
            .header("X-XSRF-TOKEN", "correction-csrf")
            .contentType("application/json")
            .content(body instanceof String text ? text : json.writeValueAsString(body));
    if (actor != null) request.cookie(actor.cookie());
    return mvc.perform(request).andReturn().getResponse();
  }

  private MockHttpServletResponse correct(Room room, int index, Map<String, Object> body)
      throws Exception {
    tick();
    return post(
        "/api/finance/readings/" + room.readings().get(index) + "/corrections", finance, body);
  }

  private JsonNode data(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).get("data");
  }

  private String code(MockHttpServletResponse response) throws Exception {
    return json.readTree(response.getContentAsString()).get("error").get("code").asText();
  }

  private long count(String sql, Object... args) {
    return jdbc.queryForObject(sql, Long.class, args);
  }

  private Map<String, Object> result(UUID student, LocalDate month) {
    return jdbc.queryForMap(
        "SELECT m.id,m.state,m.revision,r.source_correction_id,r.basis_json::text AS basis"
            + " FROM finance_month_result m JOIN finance_month_result_revision r ON r.id=m.current_revision_id"
            + " WHERE m.student_account_id=? AND m.billing_month=?",
        student,
        month);
  }

  private UUID invoice(UUID student, LocalDate month) {
    return jdbc.queryForObject(
        "SELECT i.id FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id WHERE m.student_account_id=? AND m.billing_month=?",
        UUID.class,
        student,
        month);
  }

  /** Row counts of every table a correction may write. */
  private Map<String, Long> effects() {
    var counts = new TreeMap<String, Long>();
    for (var table :
        List.of(
            "finance_request",
            "finance_source_correction",
            "finance_reading_revision",
            "finance_month_result_revision",
            "finance_adjustment",
            "finance_ledger_event",
            "finance_outcome",
            "finance_invoice",
            "audit_event")) counts.put(table, count("SELECT count(*) FROM " + table));
    return counts;
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("AC-S2-F15-009-02")
  @Tag("AC-S2-F15-010-01")
  void correctionAdjustsIssuedInvalidatesPreviewKeepsNoChargeAndReplaysOnlyTheOriginal()
      throws Exception {
    var month = LocalDate.of(2026, 1, 1);
    var shared = room(month, "10", "20", "30");
    var flat = room(month, "10", "10", "10");
    var issued = student(shared);
    var preview = student(shared);
    var zero = student(flat);
    bill(month, Set.of(issued, preview, zero), Set.of(issued, zero));
    var invoice = invoice(issued, month);
    assertThat(count("SELECT original_total FROM finance_invoice WHERE id=?", invoice))
        .isEqualTo(10000);
    var dueBefore =
        jdbc.queryForObject(
            "SELECT due_date FROM finance_invoice WHERE id=?", LocalDate.class, invoice);
    var previewBefore = result(preview, month);
    var zeroBefore = result(zero, month);
    assertThat(zeroBefore.get("state")).isEqualTo("NO_CHARGE");

    var proof = correctionEvidence();
    var request = UUID.randomUUID();
    var body = correction(request, shared, 2, 1, "40", proof);
    var first = correct(shared, 2, body);
    assertThat(first.getStatus()).as(first.getContentAsString()).isEqualTo(201);
    var data = data(first);
    var originId = UUID.fromString(body.get("sourceCorrectionId").toString());
    assertThat(data.get("readingId").asText()).isEqualTo(shared.readings().get(2).toString());
    assertThat(data.get("revision").asText()).isEqualTo("2");
    assertThat(data.get("supersedesRevision").asText()).isEqualTo("1");
    assertThat(data.get("registerValue").asText()).isEqualTo("40");
    assertThat(data.get("sourceCorrectionId").asText()).isEqualTo(originId.toString());
    assertThat(data.get("reason").asText()).isEqualTo("Misread meter");

    // ISSUED: 30 units shared by two = 15,000; the posted 10,000 gets exactly +5,000, once.
    assertThat(
            jdbc.queryForList(
                "SELECT amount FROM finance_adjustment WHERE invoice_id=? AND source_correction_identity=?",
                BigDecimal.class,
                invoice,
                originId))
        .usingElementComparator(BigDecimal::compareTo)
        .containsExactly(new BigDecimal("5000"));
    assertThat(count("SELECT original_total FROM finance_invoice WHERE id=?", invoice))
        .isEqualTo(10000);
    assertThat(
            jdbc.queryForObject(
                "SELECT due_date FROM finance_invoice WHERE id=?", LocalDate.class, invoice))
        .isEqualTo(dueBefore);
    assertThat(result(issued, month).get("state")).isEqualTo("ISSUED");
    // PREVIEW: invalidated by a new revision with the recalculated basis, linked to the origin.
    var previewAfter = result(preview, month);
    assertThat(previewAfter.get("state")).isEqualTo("PREVIEW");
    assertThat(((Number) previewAfter.get("revision")).longValue())
        .isEqualTo(((Number) previewBefore.get("revision")).longValue() + 1);
    assertThat(previewAfter.get("source_correction_id")).isEqualTo(originId);
    assertThat(json.readTree((String) previewAfter.get("basis")).get("totalVnd").asText())
        .isEqualTo("15000");
    // NO_CHARGE in another room: admitted, recalculated to zero, original revision kept.
    assertThat(result(zero, month)).isEqualTo(zeroBefore);
    // Outcomes: a charge-adjusted notice and readiness for the invoice, readiness for the preview.
    assertThat(
            jdbc.queryForList(
                "SELECT type FROM finance_outcome WHERE owner=? AND source_revision=? ORDER BY type",
                String.class,
                issued,
                originId.toString()))
        .containsExactly("CHARGE_ADJUSTED", "FINANCIAL_READINESS_CHANGED");
    assertThat(
            count(
                "SELECT count(*) FROM finance_outcome WHERE owner=? AND type='FINANCIAL_READINESS_CHANGED' AND record_type='MONTH_RESULT' AND source_revision=?",
                preview,
                previewAfter.get("revision").toString()))
        .isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type='READING_CORRECTED' AND target_id=?",
                shared.readings().get(2).toString()))
        .isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event a JOIN finance_adjustment f ON a.target_id=f.id::text WHERE a.event_type='CHARGE_ADJUSTED' AND f.invoice_id=?",
                invoice))
        .isEqualTo(1);

    // Replay returns the original response and writes nothing.
    var before = effects();
    var replay = correct(shared, 2, body);
    assertThat(replay.getStatus()).isEqualTo(201);
    assertThat(data(replay)).isEqualTo(data);
    assertThat(effects()).isEqualTo(before);
    // A changed payload under the same request identity conflicts.
    var changed = new LinkedHashMap<>(body);
    changed.put("registerValue", "41");
    var conflict = correct(shared, 2, changed);
    assertThat(conflict.getStatus()).as(conflict.getContentAsString()).isEqualTo(409);
    assertThat(code(conflict)).isEqualTo("IDEMPOTENCY_CONFLICT");
    // A new request at the superseded revision is stale.
    var stale = correct(shared, 2, correction(UUID.randomUUID(), shared, 2, 1, "41", proof));
    assertThat(stale.getStatus()).isEqualTo(409);
    assertThat(code(stale)).isEqualTo("REVISION_CONFLICT");
    assertThat(effects()).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void aCorrectionThatLeavesTheChargeUnchangedPostsNothing() throws Exception {
    var month = LocalDate.of(2026, 2, 1);
    var room = room(month, "10", "20", "30");
    var issued = student(room);
    bill(month, Set.of(issued), Set.of(issued));
    var invoice = invoice(issued, month);
    var resultBefore = result(issued, month);
    long outcomes = count("SELECT count(*) FROM finance_outcome WHERE owner=?", issued);
    // The middle observation does not change last-minus-first: zero delta, no posting.
    var response =
        correct(room, 1, correction(UUID.randomUUID(), room, 1, 1, "25", correctionEvidence()));
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    assertThat(count("SELECT count(*) FROM finance_adjustment WHERE invoice_id=?", invoice))
        .isZero();
    assertThat(count("SELECT count(*) FROM finance_outcome WHERE owner=?", issued))
        .isEqualTo(outcomes);
    assertThat(result(issued, month)).isEqualTo(resultBefore);
    assertThat(
            count(
                "SELECT count(*) FROM finance_reading_revision WHERE reading_id=?",
                room.readings().get(1)))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-009-02")
  @Tag("AC-S2-F15-010-01")
  @Tag("AC-S2-F15-007-05")
  void aNoChargeMonthThatBecomesPositiveIsReopenedForTheControlledFirstIssuance() throws Exception {
    var month = LocalDate.of(2026, 3, 1);
    var flat = room(month, "10", "10", "10");
    var student = student(flat);
    bill(month, Set.of(student), Set.of(student));
    var before = result(student, month);
    assertThat(before.get("state")).isEqualTo("NO_CHARGE");
    var body = correction(UUID.randomUUID(), flat, 2, 1, "14", correctionEvidence());
    var response = correct(flat, 2, body);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    var originId = UUID.fromString(body.get("sourceCorrectionId").toString());
    var after = result(student, month);
    assertThat(after.get("state")).isEqualTo("PREVIEW");
    assertThat(after.get("source_correction_id")).isEqualTo(originId);
    assertThat(json.readTree((String) after.get("basis")).get("totalVnd").asText())
        .isEqualTo("4000");
    // No invoice was created by the correction, and the original NO_CHARGE revision is retained.
    assertThat(
            count(
                "SELECT count(*) FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id WHERE m.student_account_id=?",
                student))
        .isZero();
    assertThat(
            count(
                "SELECT count(*) FROM finance_month_result_revision WHERE result_id=? AND state='NO_CHARGE'",
                after.get("id")))
        .isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type='MONTH_RESULT_REOPENED' AND target_id=?",
                after.get("id").toString()))
        .isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM finance_outcome WHERE owner=? AND type='FINANCIAL_READINESS_CHANGED' AND source_revision=?",
                student,
                after.get("revision").toString()))
        .isEqualTo(1);
    // The controlled first issuance: the real issuer issues exactly one original invoice.
    tick();
    var current = tx.execute(s -> selections.read(month, Set.of(student))).getFirst();
    tx.executeWithoutResult(s ->
        issue.issue(
            finance.accountId(),
            UUID.randomUUID(),
            month,
            DUE,
            batchRevision(month, Set.of(student)),
            Map.of(student, current.basisRevisionId())));
    assertThat(result(student, month).get("state")).isEqualTo("ISSUED");
    assertThat(
            count("SELECT original_total FROM finance_invoice WHERE id=?", invoice(student, month)))
        .isEqualTo(4000);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void anIncompleteRecalculationIsATypedRefusalWithoutAnyEffect() throws Exception {
    var month = LocalDate.of(2026, 4, 1);
    var room = room(month, "10", "20", "30");
    var issued = student(room);
    bill(month, Set.of(issued), Set.of(issued));
    var proof = correctionEvidence();
    var before = effects();
    StubbedUtilityAdmission.INCOMPLETE.set(true);
    try {
      var response = correct(room, 2, correction(UUID.randomUUID(), room, 2, 1, "40", proof));
      assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(409);
      assertThat(code(response)).isEqualTo("CORRECTION_CONFLICT");
      assertThat(response.getContentAsString()).doesNotContain("finance_", "Exception", "SQL");
    } finally {
      StubbedUtilityAdmission.INCOMPLETE.set(false);
    }
    assertThat(effects()).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-007-02")
  @Tag("AC-S2-F15-010-01")
  void anAuditFailureRollsBackTheWholeCorrectionAndTheSameRequestRetries() throws Exception {
    var month = LocalDate.of(2026, 5, 1);
    var room = room(month, "10", "20", "30");
    var issued = student(room);
    bill(month, Set.of(issued), Set.of(issued));
    var body = correction(UUID.randomUUID(), room, 2, 1, "40", correctionEvidence());
    var before = effects();
    jdbc.execute(
        "CREATE FUNCTION f15_correction_audit_fail() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.event_type='CHARGE_ADJUSTED' THEN RAISE EXCEPTION 'synthetic audit failure'; END IF; RETURN NEW; END $$");
    jdbc.execute(
        "CREATE TRIGGER f15_correction_audit_fail BEFORE INSERT ON audit_event FOR EACH ROW EXECUTE FUNCTION f15_correction_audit_fail()");
    try {
      var failed = correct(room, 2, body);
      assertThat(failed.getStatus()).isEqualTo(500);
      assertThat(failed.getContentAsString()).doesNotContain("synthetic audit failure");
      assertThat(effects()).isEqualTo(before);
    } finally {
      jdbc.execute("DROP TRIGGER f15_correction_audit_fail ON audit_event");
      jdbc.execute("DROP FUNCTION f15_correction_audit_fail()");
    }
    var retried = correct(room, 2, body);
    assertThat(retried.getStatus()).as(retried.getContentAsString()).isEqualTo(201);
    assertThat(
            jdbc.queryForObject(
                "SELECT amount FROM finance_adjustment WHERE invoice_id=?",
                BigDecimal.class,
                invoice(issued, month)))
        .isEqualByComparingTo("10000");
  }

  @Test
  @Tag("AC-S2-F15-007-02")
  @Tag("AC-S2-F15-006-05")
  void racingCorrectionsOfTheSameRevisionSerializeAndOnlyOneTakesEffect() throws Exception {
    var month = LocalDate.of(2026, 6, 1);
    var room = room(month, "10", "20", "30");
    var issued = student(room);
    bill(month, Set.of(issued), Set.of(issued));
    var proof = correctionEvidence();
    var a = correction(UUID.randomUUID(), room, 2, 1, "40", proof);
    var b = correction(UUID.randomUUID(), room, 2, 1, "50", proof);
    tick();
    var start = new CountDownLatch(1);
    var pool = Executors.newFixedThreadPool(2);
    try {
      var path = "/api/finance/readings/" + room.readings().get(2) + "/corrections";
      Callable<MockHttpServletResponse> first =
          () -> {
            start.await(10, TimeUnit.SECONDS);
            return post(path, finance, a);
          };
      Callable<MockHttpServletResponse> second =
          () -> {
            start.await(10, TimeUnit.SECONDS);
            return post(path, finance, b);
          };
      var fa = pool.submit(first);
      var fb = pool.submit(second);
      start.countDown();
      var ra = fa.get(60, TimeUnit.SECONDS);
      var rb = fb.get(60, TimeUnit.SECONDS);
      var statuses = List.of(ra.getStatus(), rb.getStatus());
      assertThat(statuses)
          .as(ra.getContentAsString() + rb.getContentAsString())
          .containsExactlyInAnyOrder(201, 409);
      var loser = ra.getStatus() == 409 ? ra : rb;
      assertThat(code(loser)).isIn("REVISION_CONFLICT", "CONCURRENT_RETRY");
    } finally {
      start.countDown();
      pool.shutdownNow();
    }
    assertThat(
            count(
                "SELECT count(*) FROM finance_reading_revision WHERE reading_id=?",
                room.readings().get(2)))
        .isEqualTo(2);
    assertThat(
            count(
                "SELECT count(*) FROM finance_adjustment WHERE invoice_id=?",
                invoice(issued, month)))
        .isEqualTo(1);
  }

  /** A retained v1 cycle proof for {@code from -> to} on a meter with register limit 100. */
  private UUID rolloverProof(UUID meter, Instant from, String opening, Instant to, String closing) {
    var id = UUID.randomUUID();
    var text =
        "{\"version\":\"v1\",\"meterId\":\""
            + meter
            + "\",\"registerLimit\":\"100\",\"cycleCount\":1,\"observations\":[{\"observedAt\":\""
            + from
            + "\",\"registerValue\":\""
            + opening
            + "\"},{\"observedAt\":\""
            + to
            + "\",\"registerValue\":\""
            + closing
            + "\"}],\"reason\":\"Synthetic retained cycle\"}";
    var at = tick();
    tx.executeWithoutResult(s ->
        evidence.store(
            FinanceEvidence.create(
                id,
                FinanceEvidence.Kind.ROLLOVER,
                "application/json",
                text.getBytes(StandardCharsets.UTF_8),
                finance.accountId(),
                at)));
    return id;
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void theClosingObservationOfARetainedRolloverIsCorrectedThroughHttpWithAReplacementProof()
      throws Exception {
    var month = LocalDate.of(2026, 7, 1);
    var meter = UUID.randomUUID();
    var times =
        List.of(
            month.withDayOfMonth(15).atStartOfDay(ZoneOffset.UTC).toInstant(),
            month.withDayOfMonth(25).atStartOfDay(ZoneOffset.UTC).toInstant());
    // Readings 1, 10, 20 with the 10 -> 20 full cycle (110 units) proven on the closing reading.
    var proof = rolloverProof(meter, times.get(0), "10", times.get(1), "20");
    var room = room(month, new BigDecimal("100"), meter, proof, "1", "10", "20");
    var correctionProof = correctionEvidence();
    // Without a replacement proof a changed closing value no longer matches the retained cycle.
    var refused =
        correct(room, 2, correction(UUID.randomUUID(), room, 2, 1, "25", correctionProof));
    assertThat(refused.getStatus()).as(refused.getContentAsString()).isEqualTo(409);
    assertThat(code(refused)).isEqualTo("CORRECTION_CONFLICT");
    // The misread 20 was really 25: the replacement proof documents 10 -> 25 (ROLL-1).
    var replacement = rolloverProof(meter, times.get(0), "10", times.get(1), "25");
    var body = correction(UUID.randomUUID(), room, 2, 1, "25", correctionProof);
    body.put("rolloverEvidenceReference", replacement.toString());
    var response = correct(room, 2, body);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    assertThat(
            jdbc.queryForObject(
                "SELECT evidence_reference FROM finance_reading_revision WHERE reading_id=? AND revision=2",
                UUID.class,
                room.readings().get(2)))
        .isEqualTo(replacement);
    assertThat(
            jdbc.queryForObject(
                "SELECT evidence_reference FROM finance_source_correction WHERE id=?",
                UUID.class,
                UUID.fromString(body.get("sourceCorrectionId").toString())))
        .isEqualTo(correctionProof);
  }

  private Map<String, Object> adjustment(
      UUID requestId, long revision, UUID origin, LocalDate month, String delta) {
    var body = new LinkedHashMap<String, Object>();
    body.put("expectedRevision", Long.toString(revision));
    body.put("sourceCorrectionReference", origin.toString());
    body.put("serviceMonth", month.toString());
    body.put("deltaVnd", delta);
    body.put("reason", "Corrected tariff");
    body.put("requestId", requestId.toString());
    return body;
  }

  private long invoiceRevision(UUID invoice) {
    return count(
        "SELECT max(ledger_revision) FROM finance_ledger_event WHERE invoice_id=?", invoice);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void theAdjustmentRoutePostsOnlyTheServerRecalculatedDifferenceOncePerOrigin() throws Exception {
    var month = LocalDate.of(2026, 8, 1);
    var room = room(month, "10", "20", "30");
    var student = student(room);
    bill(month, Set.of(student), Set.of(student));
    var invoice = invoice(student, month);
    var origin = origin();
    StubbedUtilityAdmission.EXTRA.put(student, BigInteger.valueOf(3000));
    var path = "/api/finance/invoices/" + invoice + "/adjustments";
    var revision = invoiceRevision(invoice);
    var before = effects();
    // A delta the server does not compute posts nothing.
    var wrong = post(path, finance, adjustment(UUID.randomUUID(), revision, origin, month, "2000"));
    assertThat(wrong.getStatus()).as(wrong.getContentAsString()).isEqualTo(409);
    assertThat(code(wrong)).isEqualTo("CORRECTION_CONFLICT");
    var zero = post(path, finance, adjustment(UUID.randomUUID(), revision, origin, month, "0"));
    assertThat(zero.getStatus()).isEqualTo(400);
    var otherMonth =
        post(
            path,
            finance,
            adjustment(UUID.randomUUID(), revision, origin, month.plusMonths(1), "3000"));
    assertThat(otherMonth.getStatus()).isEqualTo(400);
    assertThat(effects()).isEqualTo(before);

    var request = UUID.randomUUID();
    var body = adjustment(request, revision, origin, month, "3000");
    tick();
    var posted = post(path, finance, body);
    assertThat(posted.getStatus()).as(posted.getContentAsString()).isEqualTo(200);
    var data = data(posted);
    assertThat(data.get("invoiceId").asText()).isEqualTo(invoice.toString());
    assertThat(data.get("deltaVnd").asText()).isEqualTo("3000");
    assertThat(data.get("reason").asText()).isEqualTo("Corrected tariff");
    assertThat(data.get("revision").asLong()).isEqualTo(invoiceRevision(invoice));
    assertThat(count("SELECT original_total FROM finance_invoice WHERE id=?", invoice))
        .isEqualTo(20000);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type='CHARGE_ADJUSTED' AND target_id=?",
                data.get("id").asText()))
        .isEqualTo(1);
    var replay = post(path, finance, body);
    assertThat(replay.getStatus()).isEqualTo(200);
    assertThat(data(replay)).isEqualTo(data);
    var changed = new LinkedHashMap<>(body);
    changed.put("reason", "Other reason");
    var conflict = post(path, finance, changed);
    assertThat(conflict.getStatus()).isEqualTo(409);
    assertThat(code(conflict)).isEqualTo("IDEMPOTENCY_CONFLICT");
    // The client's revision predates the posting: stale.
    StubbedUtilityAdmission.EXTRA.put(student, BigInteger.valueOf(4000));
    var stale = post(path, finance, adjustment(UUID.randomUUID(), revision, origin, month, "1000"));
    assertThat(stale.getStatus()).isEqualTo(409);
    assertThat(code(stale)).isEqualTo("REVISION_CONFLICT");
    // The same origin cannot adjust the same invoice twice.
    var again =
        post(
            path,
            finance,
            adjustment(UUID.randomUUID(), invoiceRevision(invoice), origin, month, "1000"));
    assertThat(again.getStatus()).as(again.getContentAsString()).isEqualTo(409);
    assertThat(code(again)).isEqualTo("CORRECTION_CONFLICT");
    // A different retained origin posts the remaining exact difference.
    var next =
        post(
            path,
            finance,
            adjustment(UUID.randomUUID(), invoiceRevision(invoice), origin(), month, "1000"));
    assertThat(next.getStatus()).as(next.getContentAsString()).isEqualTo(200);
    assertThat(
            jdbc.queryForList(
                "SELECT amount FROM finance_adjustment WHERE invoice_id=? ORDER BY ledger_revision",
                BigDecimal.class,
                invoice))
        .usingElementComparator(BigDecimal::compareTo)
        .containsExactly(new BigDecimal("3000"), new BigDecimal("1000"));
    StubbedUtilityAdmission.EXTRA.remove(student);
  }

  private Map<String, Object> reopen(UUID requestId, long revision, UUID origin) {
    var body = new LinkedHashMap<String, Object>();
    body.put("expectedRevision", Long.toString(revision));
    body.put("sourceCorrectionReference", origin.toString());
    body.put("reason", "Disputed reading");
    body.put("requestId", requestId.toString());
    return body;
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-009-02")
  @Tag("AC-S2-F15-010-01")
  void theReopenRouteKeepsTheOriginalBasisAndInvoiceAndPublishesReadiness() throws Exception {
    var month = LocalDate.of(2026, 9, 1);
    var room = room(month, "10", "20", "30");
    var student = student(room);
    bill(month, Set.of(student), Set.of(student));
    var before = result(student, month);
    var invoice = invoice(student, month);
    var origin = origin();
    var path = "/api/finance/billing-results/" + before.get("id") + "/reopen";
    long revision = ((Number) before.get("revision")).longValue();
    var body = reopen(UUID.randomUUID(), revision, origin);
    tick();
    var response = post(path, finance, body);
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    var data = data(response);
    assertThat(data.get("id").asText()).isEqualTo(before.get("id").toString());
    assertThat(data.get("revision").asText()).isEqualTo(Long.toString(revision + 1));
    assertThat(data.get("ready").asBoolean()).isFalse();
    assertThat(data.get("cases")).hasSize(1);
    var only = data.get("cases").get(0);
    assertThat(only.get("studentAccountId").asText()).isEqualTo(student.toString());
    assertThat(only.get("complete").asBoolean()).isTrue();
    assertThat(only.get("totalVnd").asText()).isEqualTo("20000");
    var after = result(student, month);
    assertThat(after.get("state")).isEqualTo("PREVIEW");
    assertThat(after.get("source_correction_id")).isEqualTo(origin);
    assertThat(json.readTree((String) after.get("basis")))
        .isEqualTo(json.readTree((String) before.get("basis")));
    assertThat(invoice(student, month)).isEqualTo(invoice);
    assertThat(
            count(
                "SELECT count(*) FROM finance_outcome WHERE owner=? AND type='FINANCIAL_READINESS_CHANGED' AND record_type='MONTH_RESULT' AND source_revision=?",
                student,
                Long.toString(revision + 1)))
        .isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type='MONTH_RESULT_REOPENED' AND target_id=?",
                before.get("id").toString()))
        .isEqualTo(1);
    var effects = effects();
    var replay = post(path, finance, body);
    assertThat(replay.getStatus()).isEqualTo(200);
    assertThat(data(replay)).isEqualTo(data);
    assertThat(effects()).isEqualTo(effects);
    var stale = post(path, finance, reopen(UUID.randomUUID(), revision, origin));
    assertThat(stale.getStatus()).isEqualTo(409);
    assertThat(code(stale)).isEqualTo("REVISION_CONFLICT");
    var preview = post(path, finance, reopen(UUID.randomUUID(), revision + 1, origin));
    assertThat(preview.getStatus()).isEqualTo(409);
    assertThat(code(preview)).isEqualTo("CORRECTION_CONFLICT");
    var missing =
        post(
            "/api/finance/billing-results/" + UUID.randomUUID() + "/reopen",
            finance,
            reopen(UUID.randomUUID(), 1, origin));
    assertThat(missing.getStatus()).isEqualTo(404);
    assertThat(effects()).isEqualTo(effects);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-001-05")
  @Tag("BR-AUTH-03")
  void permissionAndCsrfPrecedeTheBodyAndTheOpenApiDocumentsTheStrictContracts() throws Exception {
    var student = new TestSessions(jdbc, signIn, codec).student("f15-correction-student");
    var housingManager =
        new TestSessions(jdbc, signIn, codec)
            .staff("f15-correction-housing", RoleCode.HOUSING_MANAGER);
    var id = UUID.randomUUID();
    var paths =
        List.of(
            "/api/finance/readings/" + id + "/corrections",
            "/api/finance/invoices/" + id + "/adjustments",
            "/api/finance/billing-results/" + id + "/reopen");
    var before = effects();
    for (var path : paths) {
      assertThat(post(path, null, "{}").getStatus()).as(path).isEqualTo(401);
      for (var denied : List.of(student, housingManager)) {
        var response = post(path, denied, "{broken");
        assertThat(response.getStatus()).as(path).isEqualTo(403);
        assertThat(response.getContentAsString()).doesNotContain("finance_", "Exception");
      }
      var noCsrf =
          mvc.perform(
                  org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                      .cookie(finance.cookie())
                      .contentType("application/json")
                      .content("{}"))
              .andReturn()
              .getResponse();
      assertThat(noCsrf.getStatus()).as(path).isEqualTo(403);
      // Authorized: unknown fields and malformed bodies are a safe 400.
      var unknown = post(path, finance, "{\"requestId\":\"" + id + "\",\"extra\":1}");
      assertThat(unknown.getStatus()).as(path).isEqualTo(400);
      assertThat(post(path, finance, "{broken").getStatus()).as(path).isEqualTo(400);
    }
    assertThat(post("/api/finance/readings/not-a-uuid/corrections", finance, "{}").getStatus())
        .isEqualTo(400);
    assertThat(effects()).isEqualTo(before);

    var api = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(api.getStatus()).isEqualTo(200);
    var document = json.readTree(api.getContentAsString());
    var correction =
        document.get("paths").get("/api/finance/readings/{readingId}/corrections").get("post");
    assertThat(correction.get("operationId").asText()).isEqualTo("correctFinanceReading");
    assertThat(correction.get("responses").get("201")).isNotNull();
    var adjustmentOperation =
        document.get("paths").get("/api/finance/invoices/{invoiceId}/adjustments").get("post");
    assertThat(adjustmentOperation.get("responses").get("200")).isNotNull();
    var reopenOperation =
        document.get("paths").get("/api/finance/billing-results/{resultId}/reopen").get("post");
    assertThat(reopenOperation.get("responses").get("200")).isNotNull();
    for (var operation : List.of(correction, adjustmentOperation, reopenOperation))
      for (var status : List.of("400", "401", "403", "404", "409", "500"))
        assertThat(operation.get("responses").get(status)).as(status).isNotNull();
    var schemas = document.get("components").get("schemas");
    for (var entry :
        Map.of(
                "FinanceReadingCorrectionCreate", 8,
                "FinanceAdjustmentCreate", 6,
                "FinanceResultReopenCreate", 4)
            .entrySet()) {
      var schema = schemas.get(entry.getKey());
      assertThat(schema).as(entry.getKey()).isNotNull();
      assertThat(schema.get("additionalProperties").asBoolean()).isFalse();
      assertThat(schema.get("required").size()).as(entry.getKey()).isEqualTo(entry.getValue());
    }
    assertThat(
            schemas
                .get("FinanceReadingCorrectionCreate")
                .get("properties")
                .has("rolloverEvidenceReference"))
        .isTrue();
    assertThat(schemas.get("FinanceResultReopenBatch").get("required").size()).isEqualTo(4);
  }
}
