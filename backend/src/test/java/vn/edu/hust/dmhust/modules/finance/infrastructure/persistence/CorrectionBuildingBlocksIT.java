package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageAdjustmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler.*;
import vn.edu.hust.dmhust.modules.finance.application.metering.ManageReadingCorrectionHandler;
import vn.edu.hust.dmhust.modules.finance.application.metering.ManageReadingCorrectionHandler.*;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadReadingCorrectionSourceHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * Real PostgreSQL proof of the internal Finance correction building blocks: admitted result
 * discovery, the reading-correction command boundary and linked adjustments from admitted targets.
 * Synthetic fixtures; no residency producer, recalculation or HTTP route participates.
 */
class CorrectionBuildingBlocksIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
  private static final LocalDate MONTH = LocalDate.of(2026, 11, 1);
  private static final LocalDate NEXT = MONTH.plusMonths(1);
  private static final LocalDate DUE = LocalDate.of(2026, 12, 15);
  private static final Instant T0 = Instant.parse("2026-11-05T00:00:00Z");
  private static final Instant T1 = Instant.parse("2026-11-15T00:00:00Z");
  private static final Instant T2 = Instant.parse("2026-11-25T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      NamedParameterJdbcTemplate named,
      DataSourceTransactionManager manager,
      TransactionTemplate tx,
      JsonMapper json,
      UUID actor,
      UUID room,
      UUID otherRoom,
      UUID roomType,
      UUID meter,
      List<UUID> readings,
      UUID correctionEvidence,
      UUID sourceEvidence,
      PublicationWriteRepositoryAdapter publication,
      ReadCorrectionResultScopeHandler scopes,
      ManageReadingCorrectionHandler command,
      List<AuditEntry> audit,
      java.util.concurrent.atomic.AtomicBoolean failAudit) {}

  private Fixture fixture(boolean rollover) throws Exception {
    return fixture(
        rollover,
        List.of(T0, T1, T2),
        rollover ? List.of("1", "10", "20") : List.of("10", "20", "30"));
  }

  /** Readings at the given ascending instants; the retained cycle applies to the default ones. */
  private Fixture fixture(boolean rollover, List<Instant> times, List<String> values)
      throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    var json = JsonMapper.builder().build();
    UUID actor = UUID.randomUUID(),
        meter = UUID.randomUUID(),
        source = UUID.randomUUID(),
        correction = UUID.randomUUID(),
        proof = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var housing = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var type = housing.roomType("Synthetic-" + actor, 1, 100, "ACTIVE", date);
    var building = housing.building(1);
    var room = housing.room(building, "101", type, date);
    var otherRoom = housing.room(building, "102", type, date);
    var evidence = new EvidenceWriteRepositoryAdapter(named);
    var readingWrites = new ReadingWriteRepositoryAdapter(named);
    var ids =
        tx.execute(s -> {
          evidence.store(
              FinanceEvidence.create(
                  source,
                  FinanceEvidence.Kind.READING_SOURCE,
                  "text/plain",
                  "Synthetic original readings".getBytes(StandardCharsets.UTF_8),
                  actor,
                  times.getFirst()));
          evidence.store(
              FinanceEvidence.create(
                  correction,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic corrected observation".getBytes(StandardCharsets.UTF_8),
                  actor,
                  AT.minusSeconds(3600)));
          new MeterWriteRepositoryAdapter(named)
              .insert(
                  Meter.create(
                      meter, Meter.Utility.WATER, "m3", meter.toString(), new BigDecimal("100")));
          new MeterAssignmentWriteRepositoryAdapter(named)
              .insert(
                  UUID.randomUUID(),
                  new MeterAssignmentPolicy.Assignment(
                      meter, room, Meter.Utility.WATER, times.getFirst().minusSeconds(86400), null),
                  source,
                  actor,
                  times.getFirst());
          UUID last = source;
          if (rollover) {
            var text =
                "{\"version\":\"v1\",\"meterId\":\""
                    + meter
                    + "\",\"registerLimit\":\"100\",\"cycleCount\":1,\"observations\":[{\"observedAt\":\""
                    + T1
                    + "\",\"registerValue\":\"10\"},{\"observedAt\":\""
                    + T2
                    + "\",\"registerValue\":\"20\"}],\"reason\":\"Synthetic retained cycle\"}";
            evidence.store(
                FinanceEvidence.create(
                    proof,
                    FinanceEvidence.Kind.ROLLOVER,
                    "application/json",
                    text.getBytes(StandardCharsets.UTF_8),
                    actor,
                    T2));
            last = proof;
          }
          var accepted = times.getLast().plusSeconds(3600);
          var rows = new ArrayList<AcceptedReading>();
          for (int i = 0; i < times.size(); i++)
            rows.add(
                new AcceptedReading(
                    reading(meter, times.get(i), values.get(i)),
                    i == times.size() - 1 ? last : source,
                    actor,
                    accepted));
          return readingWrites.insertAll(rows);
        });
    var clock = Clock.fixed(AT, ZoneOffset.UTC);
    var scopes =
        new ReadCorrectionResultScopeHandler(
            new BillingIssueSelectionReadRepositoryAdapter(named),
            new UtilityCorrectionTargetReadRepositoryAdapter(named),
            new UnissuedUtilityCorrectionTargetReadRepositoryAdapter(named));
    var readingReads = new ReadingReadRepositoryAdapter(named);
    var audit = new java.util.concurrent.CopyOnWriteArrayList<AuditEntry>();
    var failAudit = new java.util.concurrent.atomic.AtomicBoolean();
    var command =
        new ManageReadingCorrectionHandler(
            manager,
            clock,
            new RequestWriteRepositoryAdapter(named, json),
            new FinanceBillingGuardAdapter(named),
            new MeterWriteRepositoryAdapter(named),
            readingReads,
            new ReadReadingCorrectionSourceHandler(
                readingReads,
                new EvidenceReadRepositoryAdapter(named),
                new ReadingSnapshotReadRepositoryAdapter(named, json),
                clock),
            scopes,
            new SourceCorrectionWriteRepositoryAdapter(named),
            readingWrites,
            json,
            entry -> {
              if (failAudit.get()) throw new IllegalStateException("Synthetic audit store failure");
              audit.add(entry);
            });
    return new Fixture(
        jdbc,
        named,
        manager,
        tx,
        json,
        actor,
        room,
        otherRoom,
        type.id(),
        meter,
        ids,
        correction,
        source,
        new PublicationWriteRepositoryAdapter(named),
        scopes,
        command,
        audit,
        failAudit);
  }

  private static MeterReadingPolicy.Reading reading(UUID meter, Instant at, String value) {
    return new MeterReadingPolicy.Reading(meter, at, new BigDecimal(value), "m3");
  }

  private UUID student(Fixture f) {
    var student = UUID.randomUUID();
    f.jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    f.jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic correction','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    return student;
  }

  private MonthResultWriteRepositoryAdapter results(Fixture f) {
    return new MonthResultWriteRepositoryAdapter(f.named, f.publication);
  }

  /** Current PREVIEW identity of a new student result. */
  private record Preview(UUID student, UUID result, UUID basis) {}

  private Preview preview(Fixture f) {
    var student = student(f);
    var saved =
        f.tx.execute(s -> {
          new FinanceBillingGuardAdapter(f.named).lock(Set.of(student));
          return results(f)
              .savePreview(
                  student,
                  MONTH,
                  "{\"synthetic\":true}",
                  "{\"complete\":true}",
                  null,
                  f.actor,
                  AT.minus(Duration.ofDays(10)));
        });
    return new Preview(student, saved.resultId(), saved.currentRevisionId());
  }

  private BillingIssueRecord invoice(Fixture f, Preview p, long total) {
    return new BillingIssueRecord(
        UUID.randomUUID(),
        p.result(),
        p.basis(),
        p.student(),
        MONTH,
        DUE,
        BigInteger.valueOf(total),
        List.of(
            new BillingIssueRecord.Line(
                UUID.randomUUID(),
                f.room,
                f.roomType,
                MONTH,
                BillingIssueRecord.Kind.WATER,
                30,
                30,
                BigDecimal.TEN,
                "{\"numerator\":" + total + "}",
                BigInteger.valueOf(total),
                "F15-VND-HALF-UP-LARGEST-REMAINDER-v1",
                "synthetic-assignment-revision",
                "{\"source\":\"synthetic\"}",
                null,
                "synthetic-reading",
                "synthetic-tariff")));
  }

  private void issue(Fixture f, List<BillingIssueRecord> positive, List<Preview> zero) {
    var students = new HashSet<UUID>();
    positive.forEach(r -> students.add(r.studentAccountId()));
    zero.forEach(z -> students.add(z.student()));
    f.tx.executeWithoutResult(s -> {
      f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
      new FinanceBillingGuardAdapter(f.named).lock(students);
      new BillingIssueWriteRepositoryAdapter(f.named, f.publication)
          .issue(
              positive,
              zero.stream()
                  .map(z ->
                      new BillingIssueWriteRepository.ZeroResult(
                          z.result(), z.basis(), z.student(), MONTH))
                  .toList(),
              f.actor,
              AT.minus(Duration.ofDays(9)));
    });
  }

  private UUID tariffOrigin(Fixture f, String previous, String corrected, Instant at) {
    var id = UUID.randomUUID();
    f.tx.executeWithoutResult(s ->
        new SourceCorrectionWriteRepositoryAdapter(f.named)
            .insert(
                new SourceCorrection(
                    id,
                    "TARIFF",
                    UUID.randomUUID(),
                    previous,
                    corrected,
                    f.correctionEvidence,
                    "Synthetic earlier correction",
                    f.actor,
                    at)));
    return id;
  }

  private ReadCorrectionResultScopeHandler.Request request(
      Fixture f, Set<UUID> rooms, Set<UUID> students) {
    var keys = new HashSet<Key>();
    students.forEach(s -> keys.add(new Key(s, MONTH)));
    return new ReadCorrectionResultScopeHandler.Request(
        rooms, Meter.Utility.WATER, MONTH, NEXT, keys);
  }

  private Scope discover(Fixture f, ReadCorrectionResultScopeHandler.Request request) {
    return f.tx.execute(s -> {
      new FinanceBillingGuardAdapter(f.named)
          .lock(
              request.admitted().stream()
                  .map(Key::studentAccountId)
                  .collect(java.util.stream.Collectors.toSet()));
      return f.scopes.discover(request);
    });
  }

  private ScopeRefusedException refusedScope(
      Fixture f, ReadCorrectionResultScopeHandler.Request r) {
    var thrown = catchThrowable(() -> discover(f, r));
    assertThat(thrown).isInstanceOf(ScopeRefusedException.class);
    return (ScopeRefusedException) thrown;
  }

  private Command move(
      Fixture f,
      UUID request,
      Instant observed,
      String value,
      ReadCorrectionResultScopeHandler.Request scope,
      String token) {
    return new Command(
        f.actor,
        request,
        f.readings.get(1),
        1,
        observed,
        new BigDecimal(value),
        f.correctionEvidence,
        "Synthetic misread meter",
        scope,
        token);
  }

  private Command first(Fixture f, ReadCorrectionResultScopeHandler.Request scope, String token) {
    return new Command(
        f.actor,
        UUID.randomUUID(),
        f.readings.get(0),
        1,
        T0,
        new BigDecimal("3"),
        f.correctionEvidence,
        "Synthetic first point",
        scope,
        token);
  }

  private static final Instant SEP_VN = Instant.parse("2026-08-31T17:00:00Z");
  private static final Instant OCT_VN = Instant.parse("2026-09-30T17:00:00Z");
  private static final Instant OCT_15_VN = Instant.parse("2026-10-14T17:00:00Z");
  private static final Instant NOV_VN = Instant.parse("2026-10-31T17:00:00Z");

  private ReadCorrectionResultScopeHandler.Request window(
      Set<UUID> rooms, LocalDate from, LocalDate until) {
    return new ReadCorrectionResultScopeHandler.Request(
        rooms, Meter.Utility.WATER, from, until, Set.of());
  }

  private Command correctOne(
      Fixture f,
      int index,
      Instant observed,
      String value,
      ReadCorrectionResultScopeHandler.Request scope,
      String token) {
    return new Command(
        f.actor,
        UUID.randomUUID(),
        f.readings.get(index),
        1,
        observed,
        new BigDecimal(value),
        f.correctionEvidence,
        "Synthetic dependency scope",
        scope,
        token);
  }

  private CorrectionRefusedException refusedCorrection(Fixture f, Command command) {
    var thrown = catchThrowable(() -> f.tx.execute(s -> f.command.correct(command, null)));
    assertThat(thrown).isInstanceOf(CorrectionRefusedException.class);
    return (CorrectionRefusedException) thrown;
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void movingAnEndpointPastItsNeighbourStillRequiresTheVacatedIntervalMonth() throws Exception {
    var f = fixture(false, List.of(SEP_VN, OCT_VN, NOV_VN), List.of("10", "20", "30"));
    // Sep 1 moves to Oct 15: the September interval disappears and must still be admitted.
    var withoutSeptember =
        window(Set.of(f.room), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 1));
    var refused =
        refusedCorrection(
            f,
            correctOne(
                f, 0, OCT_15_VN, "25", withoutSeptember, discover(f, withoutSeptember).token()));
    assertThat(refused.reason()).isEqualTo(Reason.SCOPE_MISMATCH);
    assertThat(refused.detail()).contains("MONTH");
    assertThat(count(f, "SELECT count(*) FROM finance_source_correction")).isZero();
    var withSeptember = window(Set.of(f.room), LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 1));
    var outcome =
        f.tx.execute(s ->
            f.command.correct(
                correctOne(
                    f, 0, OCT_15_VN, "25", withSeptember, discover(f, withSeptember).token()),
                null));
    assertThat(outcome.intervals())
        .extracting(Interval::from, Interval::to)
        .containsExactly(tuple(OCT_VN, OCT_15_VN), tuple(OCT_15_VN, NOV_VN));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void anIntervalClosingAtTheNextVietnamMonthStartDoesNotRequireThatMonth() throws Exception {
    var f = fixture(false, List.of(SEP_VN, OCT_VN, NOV_VN), List.of("10", "20", "30"));
    var septemberAndOctober =
        window(Set.of(f.room), LocalDate.of(2026, 9, 1), LocalDate.of(2026, 11, 1));
    var outcome =
        f.tx.execute(s ->
            f.command.correct(
                correctOne(
                    f,
                    1,
                    OCT_VN,
                    "21",
                    septemberAndOctober,
                    discover(f, septemberAndOctober).token()),
                null));
    assertThat(outcome.intervals())
        .extracting(Interval::from, Interval::to, Interval::quantity)
        .containsExactly(tuple(SEP_VN, OCT_VN, "11.000000"), tuple(OCT_VN, NOV_VN, "9.000000"));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void aMetersOnlyObservationIsScopedByTheAssignmentCoveringIt() throws Exception {
    var only = Instant.parse("2026-10-10T00:00:00Z");
    var f = fixture(false, List.of(only), List.of("10"));
    var october = LocalDate.of(2026, 10, 1);
    var otherRoom = window(Set.of(f.otherRoom), october, october.plusMonths(1));
    var refused =
        refusedCorrection(
            f, correctOne(f, 0, only, "12", otherRoom, discover(f, otherRoom).token()));
    assertThat(refused.reason()).isEqualTo(Reason.SCOPE_MISMATCH);
    var room = window(Set.of(f.room), october, october.plusMonths(1));
    var outcome =
        f.tx.execute(s ->
            f.command.correct(correctOne(f, 0, only, "12", room, discover(f, room).token()), null));
    assertThat(outcome.intervals()).isEmpty();
    assertThat(outcome.correctedRevision()).isEqualTo(2);
  }

  /** A retained v1 cycle proof for {@code from -> to} on the fixture meter (limit 100). */
  private UUID storeProof(
      Fixture f, Instant from, String opening, Instant to, String closing, String content) {
    var id = UUID.randomUUID();
    var text =
        content != null
            ? content
            : "{\"version\":\"v1\",\"meterId\":\""
                + f.meter
                + "\",\"registerLimit\":\"100\",\"cycleCount\":1,\"observations\":[{\"observedAt\":\""
                + from
                + "\",\"registerValue\":\""
                + opening
                + "\"},{\"observedAt\":\""
                + to
                + "\",\"registerValue\":\""
                + closing
                + "\"}],\"reason\":\"Synthetic corrected cycle\"}";
    f.tx.executeWithoutResult(s ->
        new EvidenceWriteRepositoryAdapter(f.named)
            .store(
                FinanceEvidence.create(
                    id,
                    FinanceEvidence.Kind.ROLLOVER,
                    "application/json",
                    text.getBytes(StandardCharsets.UTF_8),
                    f.actor,
                    AT.minusSeconds(1800))));
    return id;
  }

  private Command closeWith(
      Fixture f,
      long revision,
      Instant observed,
      String value,
      UUID rollover,
      ReadCorrectionResultScopeHandler.Request scope) {
    return new Command(
        f.actor,
        UUID.randomUUID(),
        f.readings.get(2),
        revision,
        observed,
        new BigDecimal(value),
        f.correctionEvidence,
        "Synthetic closing correction",
        scope,
        discover(f, scope).token(),
        rollover);
  }

  /**
   * The billing source's quantity from {@code from} to {@code to}, as RoomUtilityCharge prices it.
   */
  private BigDecimal billedQuantity(Fixture f, Instant from, Instant to) {
    var open = billed(f, from);
    var close = billed(f, to);
    return new MeterReadingPolicy()
        .consumption(
            open.value(), close.value(), new BigDecimal("100"), close.rolloverEvidence() != null);
  }

  private UUID revisionEvidence(Fixture f, int index, long revision) {
    return f.jdbc.queryForObject(
        "SELECT evidence_reference FROM finance_reading_revision WHERE reading_id=? AND revision=?",
        UUID.class,
        f.readings.get(index),
        revision);
  }

  private void assertNoNewCorrection(Fixture f, int origins, int revisions) {
    assertThat(count(f, "SELECT count(*) FROM finance_source_correction")).isEqualTo(origins);
    assertThat(count(f, "SELECT count(*) FROM finance_reading_revision")).isEqualTo(revisions);
    assertThat(
            count(
                f,
                "SELECT count(*) FROM finance_request WHERE operation=?",
                ManageReadingCorrectionHandler.OPERATION))
        .isEqualTo(origins);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void correctingTheClosingObservationOfARetainedRolloverKeepsTheProofAndBillsTheFullCycle()
      throws Exception {
    var f = fixture(true);
    var november = window(Set.of(f.room), MONTH, NEXT);
    var proof = revisionEvidence(f, 2, 1);
    // T2 closes the documented 10 -> 20 full cycle (limit 100, 110 units). Re-recording it keeps
    // the ROLLOVER proof on the corrected revision and the CORRECTION evidence on its origin.
    var command = closeWith(f, 1, T2, "20", null, november);
    var outcome = f.tx.execute(s -> f.command.correct(command, null));
    assertThat(outcome.correctedRevision()).isEqualTo(2);
    assertThat(outcome.intervals())
        .extracting(Interval::from, Interval::to, Interval::quantity, Interval::rolloverEvidence)
        .containsExactly(tuple(T1, T2, "110.000000", proof));
    assertThat(revisionEvidence(f, 2, 2)).isEqualTo(proof);
    assertThat(
            f.jdbc.queryForObject(
                """
                SELECT c.evidence_reference FROM finance_reading_revision r
                JOIN finance_source_correction c ON c.id=r.source_correction_id
                WHERE r.reading_id=? AND r.revision=2
                """,
                UUID.class,
                f.readings.get(2)))
        .isEqualTo(f.correctionEvidence);
    assertThat(billed(f, T2).rolloverEvidence()).isEqualTo(proof);
    assertThat(billedQuantity(f, T1, T2)).isEqualByComparingTo("110");
    // The reading directory accepts the two evidence links of the corrected revision.
    var directory = new ReadingDirectoryReadRepositoryAdapter(f.named);
    assertThat(directory.history(f.readings.get(2), 0, 10).orElseThrow().items())
        .extracting(
            ReadingDirectoryReadRepository.Revision::revision,
            ReadingDirectoryReadRepository.Revision::sourceCorrectionId)
        .containsExactly(tuple(1L, null), tuple(2L, outcome.sourceCorrectionId()));
    assertThat(
            directory
                .page(
                    new ReadingDirectoryReadRepository.Query(
                        f.meter, null, null, 0, 10, "observedAt,asc"))
                .items())
        .hasSize(3);
    // Replay returns the stored outcome and writes nothing.
    Outcome replay = f.tx.execute(s -> f.command.correct(command, null));
    assertThat(replay).isEqualTo(outcome);
    assertNoNewCorrection(f, 1, 4);

    // A correction of the correction inherits the same proof again.
    var again =
        f.tx.execute(s -> f.command.correct(closeWith(f, 2, T2, "20", null, november), null));
    assertThat(again.correctedRevision()).isEqualTo(3);
    assertThat(again.intervals())
        .extracting(Interval::quantity, Interval::rolloverEvidence)
        .containsExactly(tuple("110.000000", proof));
    assertThat(revisionEvidence(f, 2, 3)).isEqualTo(proof);
    assertThat(billedQuantity(f, T1, T2)).isEqualByComparingTo("110");

    // Without a replacement proof, a changed closing value or time no longer matches the retained
    // cycle and is refused before any write; so is a value that would drop the wrap.
    for (var broken :
        List.of(
            closeWith(f, 3, T2, "25", null, november),
            closeWith(f, 3, T2, "5", null, november),
            closeWith(f, 3, T2.minusSeconds(3600), "20", null, november))) {
      var refused = refusedCorrection(f, broken);
      assertThat(refused.reason()).isEqualTo(Reason.SOURCE_REFUSED);
      assertThat(refused.detail()).contains("ROLLOVER_BASIS_MISMATCH");
    }
    // The writer itself refuses to keep the current proof for a changed observation, and refuses a
    // revision evidence that is neither the origin's CORRECTION evidence nor a ROLLOVER proof.
    for (var forged : List.of(proof, f.sourceEvidence))
      assertThatIllegalArgumentException()
          .isThrownBy(() ->
              f.tx.executeWithoutResult(s -> {
                var origin =
                    new SourceCorrection(
                        UUID.randomUUID(),
                        "READING",
                        f.readings.get(2),
                        "3",
                        "4",
                        f.correctionEvidence,
                        "Synthetic forged lineage",
                        f.actor,
                        AT);
                new SourceCorrectionWriteRepositoryAdapter(f.named).insert(origin);
                new ReadingWriteRepositoryAdapter(f.named)
                    .correct(f.readings.get(2), 3, reading(f.meter, T2, "25"), origin, forged);
              }))
          .withMessageContaining("unmatched retained correction origin");
    assertNoNewCorrection(f, 2, 5);
    assertThat(billed(f, T2).rolloverEvidence()).isEqualTo(proof);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void aClosingValueCorrectionOfARetainedRolloverNamesAValidatedReplacementProof()
      throws Exception {
    var f = fixture(true);
    var november = window(Set.of(f.room), MONTH, NEXT);
    var original = revisionEvidence(f, 2, 1);
    // A replacement proof that does not match the corrected interval, or an evidence of the
    // wrong purpose, or an undecodable ROLLOVER file, is refused before any write.
    var wrongValue = storeProof(f, T1, "10", T2, "26", null);
    var mismatch = refusedCorrection(f, closeWith(f, 1, T2, "25", wrongValue, november));
    assertThat(mismatch.reason()).isEqualTo(Reason.SOURCE_REFUSED);
    assertThat(mismatch.detail()).contains("ROLLOVER_BASIS_MISMATCH");
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s ->
                f.command.correct(closeWith(f, 1, T2, "25", f.sourceEvidence, november), null)))
        .withMessageContaining("Rollover evidence purpose");
    var corrupt = storeProof(f, T1, "10", T2, "25", "{\"version\":\"v1\"}");
    assertThatThrownBy(() ->
            f.tx.execute(
                s -> f.command.correct(closeWith(f, 1, T2, "25", corrupt, november), null)))
        .isInstanceOfSatisfying(
            ReadingSnapshotReadRepository.CorrectionContextUnavailableException.class,
            e ->
                assertThat(e.problem())
                    .isEqualTo(
                        ReadingSnapshotReadRepository.CorrectionContextProblem
                            .ROLLOVER_PROOF_UNAVAILABLE));
    assertNoNewCorrection(f, 0, 3);

    // The misread closing value 20 was really 25: the replacement proof documents 10 -> 25.
    var replacement = storeProof(f, T1, "10", T2, "25", null);
    var outcome =
        f.tx.execute(
            s -> f.command.correct(closeWith(f, 1, T2, "25", replacement, november), null));
    assertThat(outcome.intervals())
        .extracting(Interval::from, Interval::to, Interval::quantity, Interval::rolloverEvidence)
        .containsExactly(tuple(T1, T2, "115.000000", replacement));
    assertThat(revisionEvidence(f, 2, 2)).isEqualTo(replacement);
    assertThat(revisionEvidence(f, 2, 1)).isEqualTo(original);
    assertThat(billed(f, T2).rolloverEvidence()).isEqualTo(replacement);
    assertThat(billedQuantity(f, T1, T2)).isEqualByComparingTo("115");
    // The corrected revision can be corrected again and keeps the replacement proof.
    var again =
        f.tx.execute(s -> f.command.correct(closeWith(f, 2, T2, "25", null, november), null));
    assertThat(again.intervals())
        .extracting(Interval::quantity, Interval::rolloverEvidence)
        .containsExactly(tuple("115.000000", replacement));
    assertThat(billedQuantity(f, T1, T2)).isEqualByComparingTo("115");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void aReplacementProofForAnIntervalTheCorrectionDoesNotCloseIsRefused() throws Exception {
    var f = fixture(false);
    var november = window(Set.of(f.room), MONTH, NEXT);
    // T1 is corrected, but the named proof documents T1 -> T2, which the successor closes. Its
    // revision is not written by this command, so billing could never see the proof.
    var successor = storeProof(f, T1, "20", T2, "30", null);
    var refused =
        refusedCorrection(
            f,
            new Command(
                f.actor,
                UUID.randomUUID(),
                f.readings.get(1),
                1,
                T1,
                new BigDecimal("20"),
                f.correctionEvidence,
                "Synthetic foreign interval proof",
                november,
                discover(f, november).token(),
                successor));
    assertThat(refused.reason()).isEqualTo(Reason.ROLLOVER_LINEAGE_UNSUPPORTED);
    assertUntouched(f);
    assertThat(billed(f, T2).rolloverEvidence()).isNull();
  }

  private Command correctAt(
      Fixture f,
      int index,
      long revision,
      Instant observed,
      String value,
      ReadCorrectionResultScopeHandler.Request scope,
      String token) {
    return new Command(
        f.actor,
        UUID.randomUUID(),
        f.readings.get(index),
        revision,
        observed,
        new BigDecimal(value),
        f.correctionEvidence,
        "Synthetic repeated correction",
        scope,
        token);
  }

  private RoomUtilityCharge.Observation billed(Fixture f, Instant at) {
    var source =
        new RoomUtilitySourceReadRepositoryAdapter(f.named, f.json)
            .read(f.room, Meter.Utility.WATER, YearMonth.from(MONTH), AT);
    return source.segments().getFirst().observations().stream()
        .filter(o -> o.at().equals(at))
        .findFirst()
        .orElseThrow();
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void aCorrectedReadingCanBeCorrectedAgainAtItsNewRevision() throws Exception {
    var f = fixture(false);
    var november = window(Set.of(f.room), MONTH, NEXT);
    f.tx.execute(s ->
        f.command.correct(
            correctAt(f, 1, 1, T1, "21", november, discover(f, november).token()), null));
    var second =
        f.tx.execute(s ->
            f.command.correct(
                correctAt(f, 1, 2, T1, "22", november, discover(f, november).token()), null));
    assertThat(second.correctedRevision()).isEqualTo(3);
    assertThat(second.intervals())
        .extracting(Interval::quantity)
        .containsExactly("12.000000", "8.000000");
    // The billing source reads the CORRECTION-evidenced current revision as an ordinary value.
    assertThat(billed(f, T1))
        .satisfies(o -> {
          assertThat(o.value()).isEqualByComparingTo("22");
          assertThat(o.rolloverEvidence()).isNull();
        });
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void thePredecessorOfACorrectedReadingCanStillBeCorrected() throws Exception {
    var f = fixture(false);
    var november = window(Set.of(f.room), MONTH, NEXT);
    f.tx.execute(s ->
        f.command.correct(
            correctAt(f, 2, 1, T2, "31", november, discover(f, november).token()), null));
    var predecessor =
        f.tx.execute(s ->
            f.command.correct(
                correctAt(f, 1, 1, T1, "21", november, discover(f, november).token()), null));
    assertThat(predecessor.intervals())
        .extracting(Interval::from, Interval::to, Interval::quantity)
        .containsExactly(tuple(T0, T1, "11.000000"), tuple(T1, T2, "10.000000"));
    assertThat(billed(f, T2))
        .satisfies(o -> {
          assertThat(o.value()).isEqualByComparingTo("31");
          assertThat(o.rolloverEvidence()).isNull();
        });
  }

  private int count(Fixture f, String sql, Object... args) {
    return f.jdbc.queryForObject(sql, Integer.class, args);
  }

  private void assertUntouched(Fixture f) {
    assertThat(
            f.jdbc.queryForObject(
                "SELECT source_revision FROM finance_reading WHERE id=?",
                Long.class,
                f.readings.get(1)))
        .isOne();
    assertThat(count(f, "SELECT count(*) FROM finance_reading_revision")).isEqualTo(3);
    assertThat(
            count(f, "SELECT count(*) FROM finance_source_correction WHERE source_kind='READING'"))
        .isZero();
    assertThat(
            count(
                f,
                "SELECT count(*) FROM finance_request WHERE operation=?",
                ManageReadingCorrectionHandler.OPERATION))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void discoveryReadsIssuedPreviewNoChargeReopenedAndAbsentAdmittedResults() throws Exception {
    var f = fixture(false);
    var issued = preview(f);
    var zero = preview(f);
    var pending = preview(f);
    var reopened = preview(f);
    var absent = student(f);
    var issuedInvoice = invoice(f, issued, 100);
    var reopenedInvoice = invoice(f, reopened, 120);
    issue(f, List.of(issuedInvoice, reopenedInvoice), List.of(zero));
    var origin = tariffOrigin(f, "1", "2", AT.minusSeconds(1800));
    f.tx.executeWithoutResult(s -> {
      new FinanceBillingGuardAdapter(f.named).lock(Set.of(reopened.student()));
      results(f)
          .reopen(
              reopened.result(),
              2,
              origin,
              "{\"reopened\":true}",
              "{\"complete\":false}",
              f.actor,
              AT.minusSeconds(1800));
    });
    var request =
        request(
            f,
            Set.of(f.room),
            Set.of(
                issued.student(), zero.student(), pending.student(), reopened.student(), absent));
    var scope = discover(f, request);
    assertThat(scope.empty()).isFalse();
    assertThat(scope.results()).hasSize(5);
    var byStudent = new HashMap<UUID, Result>();
    scope.results().forEach(r -> byStudent.put(r.key().studentAccountId(), r));
    assertThat(byStudent.get(issued.student()))
        .satisfies(r -> {
          assertThat(r.state()).isEqualTo(State.ISSUED);
          assertThat(r.originalInvoiceId()).isEqualTo(issuedInvoice.invoiceId());
          assertThat(r.resultId()).isEqualTo(issued.result());
        });
    assertThat(byStudent.get(zero.student()))
        .satisfies(r -> {
          assertThat(r.state()).isEqualTo(State.NO_CHARGE);
          assertThat(r.originalInvoiceId()).isNull();
        });
    assertThat(byStudent.get(pending.student()))
        .satisfies(r -> {
          assertThat(r.state()).isEqualTo(State.PREVIEW);
          assertThat(r.reopened()).isFalse();
          assertThat(r.revision()).isOne();
        });
    assertThat(byStudent.get(reopened.student()))
        .satisfies(r -> {
          assertThat(r.state()).isEqualTo(State.PREVIEW);
          assertThat(r.reopened()).isTrue();
          assertThat(r.originalInvoiceId()).isEqualTo(reopenedInvoice.invoiceId());
          assertThat(r.revision()).isEqualTo(3);
        });
    assertThat(byStudent.get(absent).state()).isEqualTo(State.ABSENT);
    assertThat(scope.generated()).hasSize(4);
    assertThat(discover(f, request).token()).isEqualTo(scope.token());
    // Another month window with no result anywhere is explicitly empty, not refused.
    var empty =
        discover(
            f,
            new ReadCorrectionResultScopeHandler.Request(
                Set.of(f.room), Meter.Utility.WATER, NEXT, NEXT.plusMonths(1), Set.of()));
    assertThat(empty.empty()).isTrue();
    assertThat(empty.generated()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void discoveryRefusesUnknownStaleAndOversizedScopeWithTypedReasons() throws Exception {
    var f = fixture(false);
    var issued = preview(f);
    var pending = preview(f);
    issue(f, List.of(invoice(f, issued, 100)), List.of());
    // An issued room invoice outside the admitted keys is unknown scope.
    var missingIssued = refusedScope(f, request(f, Set.of(f.room), Set.of(pending.student())));
    assertThat(missingIssued.refusal()).isEqualTo(Refusal.UNKNOWN_SCOPE);
    assertThat(missingIssued.sample()).containsExactly(new Key(issued.student(), MONTH));
    // A current PREVIEW in the window keeps the persisted room scope unknown unless admitted,
    // even for a room that has no invoice line at all.
    var missingPreview = refusedScope(f, request(f, Set.of(f.otherRoom), Set.of(issued.student())));
    assertThat(missingPreview.refusal()).isEqualTo(Refusal.UNKNOWN_SCOPE);
    assertThat(missingPreview.sample()).containsExactly(new Key(pending.student(), MONTH));

    var admitted = request(f, Set.of(f.room), Set.of(issued.student(), pending.student()));
    var scope = discover(f, admitted);
    f.tx.executeWithoutResult(s -> {
      new FinanceBillingGuardAdapter(f.named).lock(Set.of(pending.student()));
      results(f)
          .savePreview(
              pending.student(),
              MONTH,
              "{\"synthetic\":2}",
              "{\"complete\":true}",
              null,
              f.actor,
              AT.minus(Duration.ofDays(8)));
    });
    var stale = catchThrowable(() -> f.tx.execute(s -> f.scopes.recheck(admitted, scope.token())));
    assertThat(stale).isInstanceOf(ScopeRefusedException.class);
    assertThat(((ScopeRefusedException) stale).refusal()).isEqualTo(Refusal.STALE);

    var tooMany = new HashSet<UUID>();
    for (int i = 0; i < 251; i++) tooMany.add(UUID.randomUUID());
    var oversized =
        catchThrowable(
            () -> f.tx.execute(s -> f.scopes.discover(request(f, Set.of(f.room), tooMany))));
    assertThat(oversized).isInstanceOf(ScopeRefusedException.class);
    assertThat(((ScopeRefusedException) oversized).refusal()).isEqualTo(Refusal.TOO_LARGE);
    assertThatIllegalStateException()
        .isThrownBy(() -> f.scopes.discover(admitted))
        .withMessageContaining("write transaction");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  @Tag("AC-S2-F15-010-01")
  void correctionMovesObservationAppendsHistoryAndReplaysOnlyTheOriginalOutcome() throws Exception {
    var f = fixture(false);
    var scopeRequest = request(f, Set.of(f.room), Set.of());
    var token = discover(f, scopeRequest).token();
    var requestId = UUID.randomUUID();
    var moved = T1.plus(Duration.ofDays(5));
    // An audit failure rolls back the origin, the reading revision and the request.
    f.failAudit().set(true);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.execute(
                s -> f.command.correct(move(f, requestId, moved, "22", scopeRequest, token), null)))
        .withMessage("Synthetic audit store failure");
    assertThat(count(f, "SELECT count(*) FROM finance_source_correction")).isZero();
    assertThat(count(f, "SELECT count(*) FROM finance_reading_revision")).isEqualTo(3);
    assertThat(count(f, "SELECT count(*) FROM finance_request")).isZero();
    f.failAudit().set(false);
    var outcome =
        f.tx.execute(
            s -> f.command.correct(move(f, requestId, moved, "22", scopeRequest, token), null));
    assertThat(outcome.previousRevision()).isOne();
    assertThat(outcome.correctedRevision()).isEqualTo(2);
    assertThat(outcome.results()).isEmpty();
    assertThat(outcome.intervals())
        .extracting(Interval::from, Interval::to, Interval::quantity)
        .containsExactly(tuple(T0, moved, "12.000000"), tuple(moved, T2, "8.000000"));
    assertThat(
            f.jdbc.queryForMap(
                "SELECT observed_at,register_value,source_revision FROM finance_reading WHERE id=?",
                f.readings.get(1)))
        .satisfies(row -> {
          assertThat(((Timestamp) row.get("observed_at")).toInstant()).isEqualTo(moved);
          assertThat((BigDecimal) row.get("register_value")).isEqualByComparingTo("22");
          assertThat(row.get("source_revision")).isEqualTo(2L);
        });
    assertThat(
            f.jdbc.queryForObject(
                "SELECT register_value FROM finance_reading_revision WHERE reading_id=? AND revision=1",
                BigDecimal.class,
                f.readings.get(1)))
        .isEqualByComparingTo("20");
    assertThat(
            f.jdbc.queryForObject(
                "SELECT source_correction_id FROM finance_reading_revision WHERE reading_id=? AND revision=2",
                UUID.class,
                f.readings.get(1)))
        .isEqualTo(outcome.sourceCorrectionId());

    var replay =
        f.tx.execute(
            s -> f.command.correct(move(f, requestId, moved, "22", scopeRequest, token), null));
    assertThat(replay).isEqualTo(outcome);
    assertThat(count(f, "SELECT count(*) FROM finance_source_correction")).isOne();
    assertThat(count(f, "SELECT count(*) FROM finance_reading_revision")).isEqualTo(4);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(
                s -> f.command.correct(move(f, requestId, moved, "23", scopeRequest, token), null)))
        .withMessage("IDEMPOTENCY_CONFLICT");
    var stale =
        catchThrowable(() ->
            f.tx.execute(s ->
                f.command.correct(
                    move(f, UUID.randomUUID(), moved, "23", scopeRequest, token), null)));
    assertThat(stale).isInstanceOf(CorrectionRefusedException.class);
    assertThat(((CorrectionRefusedException) stale).reason()).isEqualTo(Reason.STALE_REVISION);
    assertThat(count(f, "SELECT count(*) FROM finance_reading_revision")).isEqualTo(4);
    // One entry for the committed correction; the replay, conflict and refusal add none.
    assertThat(f.audit()).hasSize(1);
    var entry = f.audit().getFirst();
    assertThat(entry.eventType()).isEqualTo("READING_CORRECTED");
    assertThat(entry.targetType()).isEqualTo("READING");
    assertThat(entry.targetId()).isEqualTo(f.readings().get(1).toString());
    assertThat(entry.actorAccountId()).isEqualTo(f.actor());
    assertThat(entry.reason()).isEqualTo("Synthetic misread meter");
    assertThat(entry.context().domain()).isEqualTo("FINANCE");
    assertThat(entry.context().actorRole()).isEqualTo("FINANCE_STAFF");
    assertThat(entry.context().effectiveAt()).isEqualTo(moved);
    assertThat(entry.context().correctsEventId()).isNull();
    assertThat(entry.oldValues())
        .containsEntry("revision", 1L)
        .containsEntry("observedAt", T1.toString());
    assertThat(new BigDecimal((String) entry.oldValues().get("value"))).isEqualByComparingTo("20");
    assertThat(entry.newValues())
        .containsEntry("revision", 2L)
        .containsEntry("observedAt", moved.toString())
        .containsEntry("value", "22")
        .containsEntry("sourceCorrectionId", outcome.sourceCorrectionId().toString())
        .containsEntry("evidenceId", f.correctionEvidence().toString());
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void evidencePurposeTimeRolloverAndScopeRefusalsLeaveNoRequestOriginOrHistory() throws Exception {
    var f = fixture(true);
    var scopeRequest = request(f, Set.of(f.room), Set.of());
    var token = discover(f, scopeRequest).token();
    // The retained full-cycle proof closes at T2 with opening 10: changing T1 to 12 is refused.
    var rollover =
        catchThrowable(() ->
            f.tx.execute(s ->
                f.command.correct(
                    move(f, UUID.randomUUID(), T1, "12", scopeRequest, token), null)));
    assertThat(rollover).isInstanceOf(CorrectionRefusedException.class);
    assertThat(((CorrectionRefusedException) rollover).detail())
        .contains("ROLLOVER_BASIS_MISMATCH");
    assertUntouched(f);
    // Wrong evidence purpose (the original reading source) and evidence after the clock.
    var wrongPurpose =
        new Command(
            f.actor,
            UUID.randomUUID(),
            f.readings.get(1),
            1,
            T1,
            new BigDecimal("11"),
            f.sourceEvidence,
            "Synthetic wrong purpose",
            scopeRequest,
            token);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.tx.execute(s -> f.command.correct(wrongPurpose, null)))
        .withMessageContaining("purpose or time");
    var future = UUID.randomUUID();
    f.tx.executeWithoutResult(s ->
        new EvidenceWriteRepositoryAdapter(f.named)
            .store(
                FinanceEvidence.create(
                    future,
                    FinanceEvidence.Kind.CORRECTION,
                    "text/plain",
                    "Synthetic later evidence".getBytes(StandardCharsets.UTF_8),
                    f.actor,
                    AT.plusSeconds(60))));
    var late =
        new Command(
            f.actor,
            UUID.randomUUID(),
            f.readings.get(1),
            1,
            T1,
            new BigDecimal("11"),
            future,
            "Synthetic later evidence",
            scopeRequest,
            token);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.tx.execute(s -> f.command.correct(late, null)))
        .withMessageContaining("purpose or time");
    // Admitted rooms or months that do not contain the touched intervals are refused.
    var otherRoom = request(f, Set.of(f.otherRoom), Set.of());
    var otherToken = discover(f, otherRoom).token();
    var room =
        catchThrowable(
            () -> f.tx.execute(s -> f.command.correct(first(f, otherRoom, otherToken), null)));
    assertThat(((CorrectionRefusedException) room).reason()).isEqualTo(Reason.SCOPE_MISMATCH);
    var december =
        new ReadCorrectionResultScopeHandler.Request(
            Set.of(f.room), Meter.Utility.WATER, NEXT, NEXT.plusMonths(1), Set.of());
    var decemberToken = discover(f, december).token();
    var month =
        catchThrowable(
            () -> f.tx.execute(s -> f.command.correct(first(f, december, decemberToken), null)));
    assertThat(((CorrectionRefusedException) month).reason()).isEqualTo(Reason.SCOPE_MISMATCH);
    assertUntouched(f);
    // Correcting the first point touches only its own interval; the retained cycle stays valid.
    var first =
        new Command(
            f.actor,
            UUID.randomUUID(),
            f.readings.get(0),
            1,
            T0,
            new BigDecimal("3"),
            f.correctionEvidence,
            "Synthetic first point",
            scopeRequest,
            token);
    var outcome = f.tx.execute(s -> f.command.correct(first, null));
    assertThat(outcome.intervals())
        .extracting(Interval::from, Interval::to, Interval::quantity)
        .containsExactly(tuple(T0, T1, "7.000000"));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void generatedResultsNeedAdmittedEffectAndFailedEffectRollsBackThenRetrySucceeds()
      throws Exception {
    var f = fixture(false);
    var issued = preview(f);
    var invoice = invoice(f, issued, 100);
    issue(f, List.of(invoice), List.of());
    // Unknown scope: the issued room invoice is not admitted.
    var unadmitted = request(f, Set.of(f.room), Set.of());
    var unknown =
        catchThrowable(() ->
            f.tx.execute(s ->
                f.command.correct(
                    move(f, UUID.randomUUID(), T1, "21", unadmitted, "0".repeat(64)), null)));
    assertThat(((ScopeRefusedException) unknown).refusal()).isEqualTo(Refusal.UNKNOWN_SCOPE);
    // Overflow is refused before any guard is taken.
    var tooMany = new HashSet<UUID>();
    for (int i = 0; i < 251; i++) tooMany.add(UUID.randomUUID());
    var overflow =
        catchThrowable(() ->
            f.tx.execute(s ->
                f.command.correct(
                    move(
                        f,
                        UUID.randomUUID(),
                        T1,
                        "21",
                        request(f, Set.of(f.room), tooMany),
                        "0".repeat(64)),
                    null)));
    assertThat(((ScopeRefusedException) overflow).refusal()).isEqualTo(Refusal.TOO_LARGE);
    assertThat(count(f, "SELECT count(*) FROM finance_student_guard")).isOne();

    var admitted = request(f, Set.of(f.room), Set.of(issued.student()));
    var token = discover(f, admitted).token();
    var requestId = UUID.randomUUID();
    var noEffect =
        catchThrowable(() ->
            f.tx.execute(
                s -> f.command.correct(move(f, requestId, T1, "21", admitted, token), null)));
    assertThat(((CorrectionRefusedException) noEffect).reason())
        .isEqualTo(Reason.FINANCIAL_EFFECT_REQUIRED);
    assertUntouched(f);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.execute(s ->
                f.command.correct(
                    move(f, requestId, T1, "21", admitted, token),
                    admittedFacts -> {
                      throw new IllegalStateException("Injected financial effect failure");
                    })))
        .withMessage("Injected financial effect failure");
    assertUntouched(f);

    var calls = new AtomicInteger();
    ManageReadingCorrectionHandler.FinancialEffect reopen =
        admittedFacts -> {
          calls.incrementAndGet();
          var target = admittedFacts.scope().generated().getFirst();
          results(f)
              .reopen(
                  target.resultId(),
                  target.revision(),
                  admittedFacts.origin().id(),
                  "{\"reopenedBy\":\"reading-correction\"}",
                  "{\"complete\":false}",
                  f.actor,
                  admittedFacts.origin().recordedAt());
        };
    var outcome =
        f.tx.execute(s -> f.command.correct(move(f, requestId, T1, "21", admitted, token), reopen));
    assertThat(calls).hasValue(1);
    assertThat(outcome.results())
        .singleElement()
        .satisfies(r -> {
          assertThat(r.state()).isEqualTo("ISSUED");
          assertThat(r.originalInvoiceId()).isEqualTo(invoice.invoiceId());
        });
    assertThat(
            f.jdbc.queryForMap(
                "SELECT m.state,m.revision,r.source_correction_id FROM finance_month_result m JOIN finance_month_result_revision r ON r.id=m.current_revision_id WHERE m.id=?",
                issued.result()))
        .containsEntry("state", "PREVIEW")
        .containsEntry("revision", 3L)
        .containsEntry("source_correction_id", outcome.sourceCorrectionId());
    assertThat(
            f.jdbc.queryForObject(
                "SELECT original_total FROM finance_invoice WHERE id=?",
                BigDecimal.class,
                invoice.invoiceId()))
        .isEqualByComparingTo("100");
    var replay =
        f.tx.execute(s -> f.command.correct(move(f, requestId, T1, "21", admitted, token), reopen));
    assertThat(replay).isEqualTo(outcome);
    assertThat(calls).hasValue(1);
    // The reopened preview with its retained invoice is now the admitted current identity.
    var after = discover(f, admitted);
    assertThat(after.results()).singleElement().satisfies(r -> assertThat(r.reopened()).isTrue());
    assertThat(after.token()).isNotEqualTo(token);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-007-02")
  void competingSameRevisionCorrectionsSerializeOnTheGuardAndTheLaterOneIsStale() throws Exception {
    var f = fixture(false);
    var scopeRequest = request(f, Set.of(f.room), Set.of());
    var token = discover(f, scopeRequest).token();
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  f.command.correct(
                      move(f, UUID.randomUUID(), T1, "21", scopeRequest, token), null);
                  held.countDown();
                  try {
                    if (!release.await(15, TimeUnit.SECONDS))
                      throw new IllegalStateException("Release timed out");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }));
        assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
        var second =
            pool.submit(() ->
                f.tx.execute(s ->
                    f.command.correct(
                        move(f, UUID.randomUUID(), T1, "22", scopeRequest, token), null)));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(second).isNotDone();
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> second.get(10, TimeUnit.SECONDS))
            .cause()
            .isInstanceOfSatisfying(
                CorrectionRefusedException.class,
                e -> assertThat(e.reason()).isEqualTo(Reason.STALE_REVISION));
      } finally {
        release.countDown();
      }
    }
    assertThat(count(f, "SELECT count(*) FROM finance_reading_revision")).isEqualTo(4);
    assertThat(count(f, "SELECT count(*) FROM finance_source_correction")).isOne();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT register_value FROM finance_reading WHERE id=?",
                BigDecimal.class,
                f.readings.get(1)))
        .isEqualByComparingTo("21");
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void adjustmentFromAdmittedTargetsPostsExactDeltasOncePerInvoiceAndOrigin() throws Exception {
    var f = fixture(false);
    var raised = preview(f);
    var unchanged = preview(f);
    var raisedInvoice = invoice(f, raised, 100);
    var unchangedInvoice = invoice(f, unchanged, 100);
    issue(f, List.of(raisedInvoice, unchangedInvoice), List.of());
    var admitted = request(f, Set.of(f.room), Set.of(raised.student(), unchanged.student()));
    var token = discover(f, admitted).token();
    var balances =
        new PostedBalanceReadRepositoryAdapter(
            f.named, Clock.fixed(AT.plusSeconds(300), ZoneOffset.UTC));
    var adjustments =
        new ManageAdjustmentHandler(
            f.manager,
            Clock.fixed(AT.plusSeconds(30), ZoneOffset.UTC),
            new RequestWriteRepositoryAdapter(f.named, f.json),
            new SourceCorrectionReadRepositoryAdapter(f.named),
            new InvoiceReadRepositoryAdapter(f.named),
            new FinanceBillingGuardAdapter(f.named),
            new InvoiceWriteRepositoryAdapter(f.named),
            balances,
            f.publication,
            new AdjustmentWriteRepositoryAdapter(f.named),
            f.json,
            entry -> {});
    var adjustmentRequest = UUID.randomUUID();
    var posted = new AtomicReference<ManageAdjustmentHandler.Outcome>();
    ManageReadingCorrectionHandler.FinancialEffect adjust =
        facts -> {
          // Corrected totals are trusted caller inputs for exactly the admitted issued targets.
          var targets = new ArrayList<ManageAdjustmentHandler.Target>();
          for (var r : facts.scope().generated())
            targets.add(
                new ManageAdjustmentHandler.Target(
                    r.originalInvoiceId(),
                    BigInteger.valueOf(
                        r.originalInvoiceId().equals(raisedInvoice.invoiceId()) ? 130 : 100)));
          posted.set(
              adjustments.apply(
                  f.actor, adjustmentRequest, facts.origin().id(), targets, "Corrected water"));
        };
    var correctionRequest = UUID.randomUUID();
    var outcome =
        f.tx.execute(
            s -> f.command.correct(move(f, correctionRequest, T1, "21", admitted, token), adjust));
    assertThat(posted.get().sourceCorrectionId()).isEqualTo(outcome.sourceCorrectionId());
    assertThat(posted.get().adjustments())
        .singleElement()
        .satisfies(a -> {
          assertThat(a.invoiceId()).isEqualTo(raisedInvoice.invoiceId());
          assertThat(a.amount()).isEqualTo(BigInteger.valueOf(30));
        });
    assertThat(posted.get().zeroDeltaInvoices()).containsExactly(unchangedInvoice.invoiceId());
    assertThat(count(f, "SELECT count(*) FROM finance_adjustment")).isOne();
    assertThat(
            count(
                f,
                "SELECT count(*) FROM finance_ledger_event WHERE kind='ADJUSTMENT' AND invoice_id=?",
                unchangedInvoice.invoiceId()))
        .isZero();
    // Replaying the correction returns its original outcome without a second effect.
    var replay =
        f.tx.execute(
            s -> f.command.correct(move(f, correctionRequest, T1, "21", admitted, token), adjust));
    assertThat(replay).isEqualTo(outcome);
    assertThat(count(f, "SELECT count(*) FROM finance_adjustment")).isOne();
    // A second effect for the same invoice and origin under a new request is rejected and the
    // whole attempt (request, publication, adjustment) rolls back.
    var ledgerBefore = count(f, "SELECT count(*) FROM finance_ledger_event");
    assertThatThrownBy(() ->
            f.tx.execute(s ->
                adjustments.adjust(
                    f.actor,
                    UUID.randomUUID(),
                    raisedInvoice.invoiceId(),
                    outcome.sourceCorrectionId(),
                    BigInteger.valueOf(150),
                    "Second effect")))
        .isInstanceOf(RuntimeException.class);
    assertThat(count(f, "SELECT count(*) FROM finance_adjustment")).isOne();
    assertThat(count(f, "SELECT count(*) FROM finance_ledger_event")).isEqualTo(ledgerBefore);
    // Historical cut keeps the original charge; the current cut shows the exact delta.
    var before =
        balances.read(
            balances.capture(AT.minusSeconds(60)),
            BalanceFilter.all(),
            Optional.empty(),
            100,
            Optional.empty());
    var now =
        balances.read(
            balances.capture(AT.plusSeconds(300)),
            BalanceFilter.all(),
            Optional.empty(),
            100,
            Optional.empty());
    assertThat(before.rows())
        .allSatisfy(r -> assertThat(r.adjustedCharges()).isEqualTo(BigInteger.valueOf(100)));
    assertThat(now.rows())
        .filteredOn(r -> r.invoiceId().equals(raisedInvoice.invoiceId()))
        .singleElement()
        .satisfies(r -> assertThat(r.adjustedCharges()).isEqualTo(BigInteger.valueOf(130)));
    assertThat(now.rows())
        .filteredOn(r -> r.invoiceId().equals(unchangedInvoice.invoiceId()))
        .singleElement()
        .satisfies(r -> assertThat(r.adjustedCharges()).isEqualTo(BigInteger.valueOf(100)));
    assertThat(
            f.jdbc.queryForObject(
                "SELECT due_date FROM finance_invoice WHERE id=?",
                LocalDate.class,
                raisedInvoice.invoiceId()))
        .isEqualTo(DUE);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void failedCorrectionRollsBackItsLinkedAdjustmentAndRetryPostsExactlyOnce() throws Exception {
    var f = fixture(false);
    var target = preview(f);
    var original = invoice(f, target, 100);
    issue(f, List.of(original), List.of());
    var admitted = request(f, Set.of(f.room), Set.of(target.student()));
    var token = discover(f, admitted).token();
    var adjustments =
        new ManageAdjustmentHandler(
            f.manager,
            Clock.fixed(AT.plusSeconds(30), ZoneOffset.UTC),
            new RequestWriteRepositoryAdapter(f.named, f.json),
            new SourceCorrectionReadRepositoryAdapter(f.named),
            new InvoiceReadRepositoryAdapter(f.named),
            new FinanceBillingGuardAdapter(f.named),
            new InvoiceWriteRepositoryAdapter(f.named),
            new PostedBalanceReadRepositoryAdapter(
                f.named, Clock.fixed(AT.plusSeconds(300), ZoneOffset.UTC)),
            f.publication,
            new AdjustmentWriteRepositoryAdapter(f.named),
            f.json,
            entry -> {});
    var correctionRequest = UUID.randomUUID();
    var adjustmentRequest = UUID.randomUUID();
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              f.command.correct(
                  move(f, correctionRequest, T1, "18", admitted, token),
                  facts ->
                      adjustments.adjust(
                          f.actor,
                          adjustmentRequest,
                          original.invoiceId(),
                          facts.origin().id(),
                          BigInteger.valueOf(80),
                          "Corrected water"));
              throw new IllegalStateException("Injected caller failure after posting");
            }));
    assertUntouched(f);
    assertThat(count(f, "SELECT count(*) FROM finance_adjustment")).isZero();
    assertThat(count(f, "SELECT count(*) FROM finance_ledger_event WHERE kind='ADJUSTMENT'"))
        .isZero();
    assertThat(count(f, "SELECT count(*) FROM finance_request")).isZero();
    var retried = new AtomicReference<ManageAdjustmentHandler.Outcome>();
    f.tx.execute(s ->
        f.command.correct(
            move(f, correctionRequest, T1, "18", admitted, token),
            facts ->
                retried.set(
                    adjustments.adjust(
                        f.actor,
                        adjustmentRequest,
                        original.invoiceId(),
                        facts.origin().id(),
                        BigInteger.valueOf(80),
                        "Corrected water"))));
    assertThat(retried.get().adjustments())
        .singleElement()
        .satisfies(a -> assertThat(a.amount()).isEqualTo(BigInteger.valueOf(-20)));
    assertThat(count(f, "SELECT count(*) FROM finance_adjustment")).isOne();
    assertThat(count(f, "SELECT count(*) FROM finance_request")).isEqualTo(2);
  }
}
