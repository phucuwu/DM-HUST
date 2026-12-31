package vn.edu.hust.dmhust.modules.finance.acceptance;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.function.Consumer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageAdjustmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterAssignmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PostedBalanceReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ManageTariffHandler;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.support.*;

/**
 * Finance mutation audit through the real platform recorder and PostgreSQL (S2-F15 T129/T133/T241,
 * record 29 AU-1 to AU-7): one FINANCE success entry per committed effect in the command's
 * transaction, none for a replay or a refusal, and an audit failure rolls the command back. The
 * entries are read back through A's audit-history review.
 */
@SpringBootTest(
    properties = {
      "dms.finance.reference-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceAuditEmissionIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final LocalDate MONTH = LocalDate.of(2026, 12, 1);
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired MutableClock clock;
  @Autowired PlatformTransactionManager manager;
  @Autowired TransactionTemplate tx;
  @Autowired AuditRecorder recorder;
  @Autowired FinanceBillingGuard guards;
  @Autowired BillingIssueWriteRepository issues;
  @Autowired PublicationWriteRepository publication;
  @Autowired RequestWriteRepository requests;
  @Autowired EvidenceWriteRepository evidence;
  @Autowired SourceCorrectionWriteRepository origins;
  @Autowired PostedBalanceReadRepository balances;
  @Autowired AdjustmentWriteRepository adjustments;

  private TestSessions.Session finance;
  private Instant base;

  @BeforeEach
  void setup() {
    var previous =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1", Timestamp.class);
    base =
        previous == null
            ? Instant.parse("2027-01-01T00:00:00Z")
            : previous.toInstant().plusSeconds(1000);
    clock.set(base.plusSeconds(60));
    finance = new TestSessions(jdbc, signIn, codec).staff("f15-audit", RoleCode.FINANCE_STAFF);
  }

  private Consumer<AuditEntry> real() {
    return recorder::record;
  }

  private static Consumer<AuditEntry> failing() {
    return entry -> {
      throw new IllegalStateException("Synthetic audit store failure");
    };
  }

  private List<Map<String, Object>> entries(String targetType, Object targetId) {
    return jdbc.queryForList(
        "SELECT event_type, outcome, domain, actor_role, actor_account_id, effective_at, reason,"
            + " old_values::text AS old_values, new_values::text AS new_values, corrects_event_id"
            + " FROM audit_event WHERE target_type=? AND target_id=? ORDER BY occurred_at, id",
        targetType,
        targetId.toString());
  }

  private JsonNode values(Map<String, Object> row, String column) throws Exception {
    return json.readTree((String) row.get(column));
  }

  private void assertFinanceEntry(Map<String, Object> row, String eventType, Instant effectiveAt) {
    assertThat(row.get("event_type")).isEqualTo(eventType);
    assertThat(row.get("outcome")).isEqualTo("SUCCESS");
    assertThat(row.get("domain")).isEqualTo("FINANCE");
    assertThat(row.get("actor_role")).isEqualTo("FINANCE_STAFF");
    assertThat(row.get("actor_account_id")).isEqualTo(finance.accountId());
    assertThat(row.get("corrects_event_id")).isNull();
    if (effectiveAt == null) assertThat(row.get("effective_at")).isNull();
    else assertThat(((Timestamp) row.get("effective_at")).toInstant()).isEqualTo(effectiveAt);
  }

  private int count(String sql, Object... args) {
    return jdbc.queryForObject(sql, Integer.class, args);
  }

  private <T> T write(java.util.function.Supplier<T> work) {
    return tx.execute(status -> work.get());
  }

  // ---- meters ------------------------------------------------------------------------------

  private ManageMeterHandler meters(Consumer<AuditEntry> audit) {
    return new ManageMeterHandler(
        manager,
        Clock.fixed(base, ZoneOffset.UTC),
        requests,
        new MeterWriteRepositoryAdapter(jdbcNamed()),
        json,
        audit);
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void meterCreationAndAssignmentWriteOneEntryEachReplayAndRefusalWriteNone() throws Exception {
    var request = UUID.randomUUID();
    var label = "AUD-" + UUID.randomUUID();
    var created =
        write(() ->
            meters(real())
                .create(
                    finance.accountId(),
                    request,
                    Meter.Utility.WATER,
                    "m3",
                    label,
                    new BigDecimal("99999.000000")));
    var replay =
        write(() ->
            meters(real())
                .create(
                    finance.accountId(),
                    request,
                    Meter.Utility.WATER,
                    "m3",
                    label,
                    new BigDecimal("99999")));
    assertThat(replay).isEqualTo(created);
    assertThatThrownBy(() ->
            write(() ->
                meters(real())
                    .create(
                        finance.accountId(),
                        UUID.randomUUID(),
                        Meter.Utility.WATER,
                        "kWh",
                        "AUD-refused",
                        null)))
        .isInstanceOf(IllegalArgumentException.class);

    var rows = entries("METER", created.id());
    assertThat(rows).hasSize(1);
    assertFinanceEntry(rows.get(0), "METER_CREATED", null);
    assertThat(rows.get(0).get("reason")).isNull();
    var after = values(rows.get(0), "new_values");
    assertThat(after.get("utility").asText()).isEqualTo("WATER");
    assertThat(after.get("unit").asText()).isEqualTo("m3");
    assertThat(after.get("identifier").asText()).isEqualTo(label);
    assertThat(after.get("registerLimit").asText()).isEqualTo("99999.000000");
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type='METER_CREATED' AND new_values->>'identifier'='AUD-refused'"))
        .isZero();

    var room = room();
    var proof = evidence(FinanceEvidence.Kind.REPLACEMENT, "assignment proof");
    var from = Instant.parse("2026-11-30T17:00:00Z");
    var assignment =
        new MeterAssignmentPolicy.Assignment(created.id(), room, Meter.Utility.WATER, from, null);
    var assignRequest = UUID.randomUUID();
    var assigned =
        write(() ->
            assignments(real()).assign(finance.accountId(), assignRequest, assignment, proof));
    assertThat(
            write(() ->
                    assignments(real())
                        .assign(finance.accountId(), assignRequest, assignment, proof))
                .assignmentId())
        .isEqualTo(assigned.assignmentId());

    rows = entries("METER", created.id());
    assertThat(rows)
        .extracting(r -> r.get("event_type"))
        .containsExactly("METER_CREATED", "METER_ASSIGNED");
    assertFinanceEntry(rows.get(1), "METER_ASSIGNED", from);
    var linked = values(rows.get(1), "new_values");
    assertThat(linked.get("assignmentId").asText()).isEqualTo(assigned.assignmentId().toString());
    assertThat(linked.get("roomId").asText()).isEqualTo(room.toString());
    assertThat(linked.get("evidenceId").asText()).isEqualTo(proof.toString());
    assertThat(linked.get("to").isNull()).isTrue();
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void anAuditFailureRollsBackTheMeterAndItsRequestAndARetryRecordsOnce() {
    var request = UUID.randomUUID();
    var label = "AUD-FAIL-" + UUID.randomUUID();
    assertThatThrownBy(() ->
            write(() ->
                meters(failing())
                    .create(
                        finance.accountId(),
                        request,
                        Meter.Utility.ELECTRICITY,
                        "kWh",
                        label,
                        null)))
        .hasMessageContaining("Synthetic audit store failure");
    assertThat(count("SELECT count(*) FROM finance_meter WHERE register_identity=?", label))
        .isZero();
    assertThat(count("SELECT count(*) FROM finance_request WHERE request_id=?", request)).isZero();

    var created =
        write(() ->
            meters(real())
                .create(
                    finance.accountId(), request, Meter.Utility.ELECTRICITY, "kWh", label, null));
    assertThat(entries("METER", created.id())).hasSize(1);
  }

  private ManageMeterAssignmentHandler assignments(Consumer<AuditEntry> audit) {
    return new ManageMeterAssignmentHandler(
        manager,
        Clock.fixed(base, ZoneOffset.UTC),
        requests,
        new MeterAssignmentWriteRepositoryAdapter(jdbcNamed()),
        json,
        audit);
  }

  // ---- tariffs -----------------------------------------------------------------------------

  private ManageTariffHandler tariffs(Consumer<AuditEntry> audit) {
    var n = jdbcNamed();
    return new ManageTariffHandler(
        manager,
        Clock.fixed(Instant.parse("2026-12-12T00:00:00Z"), ZoneOffset.UTC),
        VN,
        requests,
        new MeterAssignmentReadRepositoryAdapter(n),
        new MeterWriteRepositoryAdapter(n),
        new TariffReadRepositoryAdapter(n),
        new TariffProtectedBasisRepositoryAdapter(n),
        new TariffWriteRepositoryAdapter(n),
        new SourceCorrectionWriteRepositoryAdapter(n),
        json,
        audit);
  }

  private record Assigned(UUID assignment, String revision) {}

  private Assigned waterAssignment() {
    var n = jdbcNamed();
    var meter = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    var source = evidence(FinanceEvidence.Kind.READING_SOURCE, "meter source");
    var room = room();
    tx.executeWithoutResult(s -> {
      new MeterWriteRepositoryAdapter(n)
          .insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      new MeterAssignmentWriteRepositoryAdapter(n)
          .insert(
              assignment,
              new MeterAssignmentPolicy.Assignment(
                  meter, room, Meter.Utility.WATER, Instant.parse("2026-12-01T00:00:00Z"), null),
              source,
              finance.accountId(),
              Instant.parse("2026-12-10T00:00:00Z"));
    });
    var revision =
        new MeterAssignmentReadRepositoryAdapter(n)
            .find(assignment)
            .orElseThrow()
            .revision()
            .id()
            .toString();
    return new Assigned(assignment, revision);
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void tariffScheduleAmendAndCancelAreSourceLinkedAndVisibleInTheAuditReview() throws Exception {
    var a = waterAssignment();
    var month = LocalDate.of(2027, 1, 1);
    var schedule = UUID.randomUUID();
    var first =
        write(() ->
            tariffs(real())
                .schedule(
                    finance.accountId(),
                    schedule,
                    a.assignment(),
                    a.revision(),
                    Meter.Utility.WATER,
                    month,
                    new BigDecimal("10.000000")));
    write(() ->
        tariffs(real())
            .schedule(
                finance.accountId(),
                schedule,
                a.assignment(),
                a.revision(),
                Meter.Utility.WATER,
                month,
                BigDecimal.TEN));
    var proof = evidence(FinanceEvidence.Kind.CORRECTION, "tariff amendment");
    var amendOrigin = UUID.randomUUID();
    var amendRequest = UUID.randomUUID();
    // The longest valid reason, with supplementary characters, survives into the entry (AU-5).
    var reason = "\uD83D\uDCA7".repeat(500) + "x".repeat(500);
    write(() ->
        tariffs(real())
            .amendFuture(
                finance.accountId(),
                amendRequest,
                first.tariffId(),
                1,
                amendOrigin,
                false,
                new BigDecimal("11.000000"),
                proof,
                reason));
    write(() ->
        tariffs(real())
            .amendFuture(
                finance.accountId(),
                amendRequest,
                first.tariffId(),
                1,
                amendOrigin,
                false,
                BigDecimal.valueOf(11),
                proof,
                reason));
    assertThatThrownBy(() ->
            write(() ->
                tariffs(real())
                    .amendFuture(
                        finance.accountId(),
                        UUID.randomUUID(),
                        first.tariffId(),
                        1,
                        UUID.randomUUID(),
                        true,
                        null,
                        proof,
                        "Stale cancellation")))
        .hasMessageContaining("Stale tariff revision");
    var cancelOrigin = UUID.randomUUID();
    write(() ->
        tariffs(real())
            .amendFuture(
                finance.accountId(),
                UUID.randomUUID(),
                first.tariffId(),
                2,
                cancelOrigin,
                true,
                null,
                proof,
                "  Cancel the future rate  "));

    var rows = entries("TARIFF", first.tariffId());
    var effective = month.atStartOfDay(VN).toInstant();
    assertThat(rows)
        .extracting(r -> r.get("event_type"))
        .containsExactly("TARIFF_SCHEDULED", "TARIFF_AMENDED", "TARIFF_CANCELLED");
    assertFinanceEntry(rows.get(0), "TARIFF_SCHEDULED", effective);
    var scheduled = values(rows.get(0), "new_values");
    assertThat(scheduled.get("assignmentId").asText()).isEqualTo(a.assignment().toString());
    assertThat(scheduled.get("effectiveMonth").asText()).isEqualTo("2027-01-01");
    assertThat(scheduled.get("unitPrice").asText()).isEqualTo("10.000000");
    assertThat(scheduled.get("revision").asLong()).isEqualTo(1);

    assertFinanceEntry(rows.get(1), "TARIFF_AMENDED", effective);
    assertThat(rows.get(1).get("reason")).isEqualTo(reason);
    assertThat(values(rows.get(1), "old_values").get("revision").asLong()).isEqualTo(1);
    var amended = values(rows.get(1), "new_values");
    assertThat(amended.get("unitPrice").asText()).isEqualTo("11.000000");
    assertThat(amended.get("revision").asLong()).isEqualTo(2);
    assertThat(amended.get("correctionOriginId").asText()).isEqualTo(amendOrigin.toString());
    assertThat(amended.get("evidenceId").asText()).isEqualTo(proof.toString());

    assertFinanceEntry(rows.get(2), "TARIFF_CANCELLED", effective);
    // AuditEntry strips surrounding whitespace; Finance keeps the reason verbatim (AU-5).
    assertThat(rows.get(2).get("reason")).isEqualTo("Cancel the future rate");
    var cancelled = values(rows.get(2), "new_values");
    assertThat(cancelled.get("cancelled").asBoolean()).isTrue();
    assertThat(cancelled.get("correctionOriginId").asText()).isEqualTo(cancelOrigin.toString());

    var review =
        mvc.perform(
                get("/api/audit-history?domain=FINANCE&recordType=TARIFF&recordRef="
                        + first.tariffId())
                    .cookie(finance.cookie()))
            .andReturn()
            .getResponse();
    assertThat(review.getStatus()).as(review.getContentAsString()).isEqualTo(200);
    var items = json.readTree(review.getContentAsString()).get("data").get("items");
    assertThat(items).hasSize(3);
    assertThat(items)
        .extracting(i -> i.get("eventType").asText())
        .containsExactlyInAnyOrder("TARIFF_SCHEDULED", "TARIFF_AMENDED", "TARIFF_CANCELLED");
    assertThat(items)
        .allSatisfy(i -> {
          assertThat(i.get("domain").asText()).isEqualTo("FINANCE");
          assertThat(i.get("actorRole").asText()).isEqualTo("FINANCE_STAFF");
          assertThat(i.get("actorId").asText()).isEqualTo(finance.accountId().toString());
        });
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void anAuditFailureRollsBackTheTariffAmendmentAndItsOrigin() {
    var a = waterAssignment();
    var first =
        write(() ->
            tariffs(real())
                .schedule(
                    finance.accountId(),
                    UUID.randomUUID(),
                    a.assignment(),
                    a.revision(),
                    Meter.Utility.WATER,
                    LocalDate.of(2027, 1, 1),
                    BigDecimal.TEN));
    var proof = evidence(FinanceEvidence.Kind.CORRECTION, "tariff amendment");
    var origin = UUID.randomUUID();
    var request = UUID.randomUUID();
    assertThatThrownBy(() ->
            write(() ->
                tariffs(failing())
                    .amendFuture(
                        finance.accountId(),
                        request,
                        first.tariffId(),
                        1,
                        origin,
                        false,
                        BigDecimal.ONE,
                        proof,
                        "Rate correction")))
        .hasMessageContaining("Synthetic audit store failure");
    assertThat(
            new TariffReadRepositoryAdapter(jdbcNamed())
                .find(first.tariffId())
                .orElseThrow()
                .revision())
        .isEqualTo(1);
    assertThat(count("SELECT count(*) FROM finance_source_correction WHERE id=?", origin)).isZero();
    assertThat(count("SELECT count(*) FROM finance_request WHERE request_id=?", request)).isZero();
    assertThat(entries("TARIFF", first.tariffId()))
        .extracting(r -> r.get("event_type"))
        .containsExactly("TARIFF_SCHEDULED");
  }

  // ---- adjustments -------------------------------------------------------------------------

  private record Issued(UUID invoice, UUID student) {}

  private Issued issuedInvoice() {
    var student = UUID.randomUUID();
    var invoice = UUID.randomUUID();
    var result = UUID.randomUUID();
    var basis = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic audit','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    var housing = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = housing.building(1);
    var type = housing.roomType("Synthetic-" + invoice, 1, 100, "ACTIVE", date);
    var room = housing.room(building, "1", type, date);
    var line =
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            type.id(),
            MONTH,
            BillingIssueRecord.Kind.RENT,
            1,
            31,
            BigDecimal.ONE,
            "{\"synthetic\":true}",
            BigInteger.valueOf(100),
            "S2-F15-VND-HALFUP-LR-UUID-BYTE-V1",
            "synthetic-assignment",
            "{\"synthetic\":true}",
            "synthetic-rent",
            null,
            null);
    tx.executeWithoutResult(status -> {
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          result,
          student,
          MONTH,
          basis);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{}','{\"complete\":true}',?,?)",
          basis,
          result,
          Timestamp.from(base.minusSeconds(1)),
          finance.accountId());
      guards.lock(Set.of(student));
      issues.issue(
          List.of(
              new BillingIssueRecord(
                  invoice,
                  result,
                  basis,
                  student,
                  MONTH,
                  LocalDate.of(2027, 1, 31),
                  BigInteger.valueOf(100),
                  List.of(line))),
          List.of(),
          finance.accountId(),
          base);
    });
    return new Issued(invoice, student);
  }

  private int sequence;

  private UUID origin(UUID invoice) {
    var revision = ++sequence;
    var id = UUID.randomUUID();
    var proof = UUID.randomUUID();
    tx.executeWithoutResult(status -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "Synthetic admitted corrected target".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              base.plusSeconds(1)));
      origins.insert(
          new SourceCorrection(
              id,
              "SYNTHETIC_TARGET",
              invoice,
              Integer.toString(revision),
              Integer.toString(revision + 1),
              proof,
              "Synthetic admitted target",
              finance.accountId(),
              base.plusSeconds(2)));
    });
    return id;
  }

  private ManageAdjustmentHandler adjuster(Consumer<AuditEntry> audit) {
    var n = jdbcNamed();
    return new ManageAdjustmentHandler(
        manager,
        Clock.fixed(base.plusSeconds(30), ZoneOffset.UTC),
        requests,
        new SourceCorrectionReadRepositoryAdapter(n),
        new InvoiceReadRepositoryAdapter(n),
        guards,
        new InvoiceWriteRepositoryAdapter(n),
        balances,
        publication,
        adjustments,
        json,
        audit);
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void aPostedAdjustmentWritesOneLinkedEntryAndReplayZeroDeltaAndRefusalWriteNone()
      throws Exception {
    var issued = issuedInvoice();
    var origin = origin(issued.invoice());
    var request = UUID.randomUUID();
    var outcome =
        write(() ->
            adjuster(real())
                .adjust(
                    finance.accountId(),
                    request,
                    issued.invoice(),
                    origin,
                    BigInteger.valueOf(90),
                    "Corrected rent"));
    var replay =
        write(() ->
            adjuster(real())
                .adjust(
                    finance.accountId(),
                    request,
                    issued.invoice(),
                    origin,
                    BigInteger.valueOf(90),
                    "Corrected rent"));
    assertThat(replay.adjustments()).isEqualTo(outcome.adjustments());
    var zeroDelta =
        write(() ->
            adjuster(real())
                .adjust(
                    finance.accountId(),
                    UUID.randomUUID(),
                    issued.invoice(),
                    origin(issued.invoice()),
                    BigInteger.valueOf(90),
                    "No change"));
    assertThat(zeroDelta.adjustments()).isEmpty();
    assertThatThrownBy(() ->
            write(() ->
                adjuster(real())
                    .adjust(
                        finance.accountId(),
                        UUID.randomUUID(),
                        issued.invoice(),
                        UUID.randomUUID(),
                        BigInteger.valueOf(80),
                        "Unknown origin")))
        .hasMessageContaining("Unknown source correction");

    var adjustment = outcome.adjustments().getFirst();
    var rows = entries("ADJUSTMENT", adjustment.id());
    assertThat(rows).hasSize(1);
    assertFinanceEntry(rows.get(0), "CHARGE_ADJUSTED", MONTH.atStartOfDay(VN).toInstant());
    assertThat(rows.get(0).get("reason")).isEqualTo("Corrected rent");
    var before = values(rows.get(0), "old_values");
    assertThat(before.get("invoiceId").asText()).isEqualTo(issued.invoice().toString());
    assertThat(before.get("adjustedBefore").asText()).isEqualTo("100");
    var after = values(rows.get(0), "new_values");
    assertThat(after.get("delta").asText()).isEqualTo("-10");
    assertThat(after.get("adjustedAfter").asText()).isEqualTo("90");
    assertThat(after.get("sourceCorrectionId").asText()).isEqualTo(origin.toString());
    assertThat(after.get("ledgerRevision").asLong()).isEqualTo(outcome.ledgerRevision());
    assertThat(
            count(
                "SELECT count(*) FROM audit_event a JOIN finance_adjustment f ON a.target_id = f.id::text"
                    + " WHERE a.event_type='CHARGE_ADJUSTED' AND f.invoice_id=?",
                issued.invoice()))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void anAuditFailureRollsBackTheAdjustmentItsPublicationAndRequest() {
    var issued = issuedInvoice();
    var origin = origin(issued.invoice());
    var request = UUID.randomUUID();
    var ledger = count("SELECT ledger_revision FROM finance_publication_fence WHERE id=1");
    assertThatThrownBy(() ->
            write(() ->
                adjuster(failing())
                    .adjust(
                        finance.accountId(),
                        request,
                        issued.invoice(),
                        origin,
                        BigInteger.valueOf(70),
                        "Corrected rent")))
        .hasMessageContaining("Synthetic audit store failure");
    assertThat(
            count("SELECT count(*) FROM finance_adjustment WHERE invoice_id=?", issued.invoice()))
        .isZero();
    assertThat(count("SELECT count(*) FROM finance_request WHERE request_id=?", request)).isZero();
    assertThat(count("SELECT ledger_revision FROM finance_publication_fence WHERE id=1"))
        .isEqualTo(ledger);
    assertThat(
            count(
                "SELECT count(*) FROM finance_outcome WHERE type='CHARGE_ADJUSTED' AND source_revision=?",
                origin.toString()))
        .isZero();

    var retried =
        write(() ->
            adjuster(real())
                .adjust(
                    finance.accountId(),
                    request,
                    issued.invoice(),
                    origin,
                    BigInteger.valueOf(70),
                    "Corrected rent"));
    assertThat(entries("ADJUSTMENT", retried.adjustments().getFirst().id())).hasSize(1);
  }

  // ---- fixtures ----------------------------------------------------------------------------

  private org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate jdbcNamed() {
    return new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc);
  }

  private UUID room() {
    var housing = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = housing.building(1);
    var type = housing.roomType(1, date);
    return housing.room(building, "1", type, date);
  }

  private UUID evidence(FinanceEvidence.Kind kind, String text) {
    var id = UUID.randomUUID();
    tx.executeWithoutResult(s ->
        evidence.store(
            FinanceEvidence.create(
                id,
                kind,
                "text/plain",
                (text + " " + id).getBytes(StandardCharsets.UTF_8),
                finance.accountId(),
                Instant.parse("2026-11-01T00:00:00Z"))));
    return id;
  }
}
