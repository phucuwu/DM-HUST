package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.meter.ManageMeterReplacementHandler;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.support.*;

/**
 * Internal command integration; synthetic source facts, real Finance persistence, no HTTP claim.
 */
class MeterReplacementCommandIT {
  private static final Instant AT = Instant.parse("2027-01-15T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      ManageMeterReplacementHandler handler,
      MeterAssignmentReadRepositoryAdapter reads,
      UUID actor,
      UUID old,
      UUID next,
      UUID room,
      UUID assignment,
      UUID proof,
      String revision,
      List<AuditEntry> audit,
      java.util.concurrent.atomic.AtomicBoolean failAudit) {}

  private Fixture fixture() throws Exception {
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
    var actor = UUID.randomUUID();
    var old = UUID.randomUUID();
    var next = UUID.randomUUID();
    var proof = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var housing = new HousingFixtures(jdbc);
    var start = LocalDate.of(2026, 1, 1);
    var type = housing.roomType("Replacement-" + actor, 1, 100, "ACTIVE", start);
    var room = housing.room(housing.building(1), "101", type, start);
    var assignment = UUID.randomUUID();
    var assignments = new MeterAssignmentWriteRepositoryAdapter(named);
    var writes = new MeterWriteRepositoryAdapter(named);
    var bytes =
        ("""
        {"version":"v1","oldMeterId":"%s","newMeterId":"%s","effectiveBoundary":"%s",
        "observations":[{"meterId":"%s","observedAt":"%s","registerValue":"20","unit":"m3"},
        {"meterId":"%s","observedAt":"%s","registerValue":"3","unit":"m3"}],"reason":"Replacement"}
        """)
            .formatted(old, next, AT, old, AT, next, AT)
            .getBytes(StandardCharsets.UTF_8);
    tx.executeWithoutResult(s -> {
      writes.insert(Meter.create(old, Meter.Utility.WATER, "m3", old.toString(), null));
      writes.insert(Meter.create(next, Meter.Utility.WATER, "m3", next.toString(), null));
      new EvidenceWriteRepositoryAdapter(named)
          .store(
              FinanceEvidence.create(
                  proof, FinanceEvidence.Kind.REPLACEMENT, "application/json", bytes, actor, AT));
      assignments.insert(
          assignment,
          new MeterAssignmentPolicy.Assignment(
              old, room, Meter.Utility.WATER, AT.minusSeconds(100), AT.plusSeconds(100)),
          proof,
          actor,
          AT);
    });
    var reads = new MeterAssignmentReadRepositoryAdapter(named);
    var audit = new CopyOnWriteArrayList<AuditEntry>();
    var failAudit = new java.util.concurrent.atomic.AtomicBoolean();
    var handler =
        new ManageMeterReplacementHandler(
            manager,
            Clock.fixed(AT, ZoneOffset.UTC),
            ZoneId.of("Asia/Ho_Chi_Minh"),
            new RequestWriteRepositoryAdapter(named, json),
            assignments,
            writes,
            new MeterReadRepositoryAdapter(named),
            reads,
            new MeterReplacementReadRepositoryAdapter(named, json),
            new EvidenceReadRepositoryAdapter(named),
            new ReadingSnapshotReadRepositoryAdapter(named, json),
            new ReadingWriteRepositoryAdapter(named),
            json,
            entry -> {
              if (failAudit.get()) throw new IllegalStateException("Synthetic audit store failure");
              audit.add(entry);
            });
    return new Fixture(
        jdbc,
        tx,
        handler,
        reads,
        actor,
        old,
        next,
        room,
        assignment,
        proof,
        reads.find(assignment).orElseThrow().revision().id().toString(),
        audit,
        failAudit);
  }

  private ManageMeterReplacementHandler.ReplacementOutcome replace(Fixture f, UUID request) {
    return f.tx.execute(s ->
        f.handler.replace(
            f.actor, request, f.assignment, f.revision, f.next, AT, f.proof, "Replacement"));
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void realReplacementPreservesFiniteEndHistoryCanonicalReadingsAndReplay() throws Exception {
    var f = fixture();
    var request = UUID.randomUUID();
    var original = f.reads.find(f.assignment).orElseThrow();
    var outcome = replace(f, request);
    assertThat(outcome.openedAssignment().to()).isEqualTo(AT.plusSeconds(100));
    assertThat(f.reads.find(f.assignment).orElseThrow().revision().assignment().to()).isEqualTo(AT);
    assertThat(f.reads.history(f.assignment, 0, 20).orElseThrow().revisions())
        .hasSize(2)
        .contains(original.revision());
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isEqualTo(2);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT register_value FROM finance_reading WHERE id=?",
                java.math.BigDecimal.class,
                outcome.oldFinalReadingId()))
        .isEqualByComparingTo("20");
    assertThat(replace(f, request)).isEqualTo(outcome);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment_revision", Integer.class))
        .isEqualTo(3);
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isEqualTo(2);
    assertThatThrownBy(() -> replace(f, UUID.randomUUID()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void replacementWritesOneReasonedAuditEntryAndAuditFailureRollsBackTheReplacement()
      throws Exception {
    var f = fixture();
    var request = UUID.randomUUID();
    var original = f.reads.find(f.assignment);
    f.failAudit().set(true);
    assertThatIllegalStateException()
        .isThrownBy(() -> replace(f, request))
        .withMessage("Synthetic audit store failure");
    assertThat(f.reads.find(f.assignment)).isEqualTo(original);
    for (String table : List.of("finance_request", "finance_reading"))
      assertThat(f.jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class)).isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment_revision", Integer.class))
        .isOne();

    f.failAudit().set(false);
    var outcome = replace(f, request);
    assertThat(replace(f, request)).isEqualTo(outcome);
    assertThatThrownBy(() -> replace(f, UUID.randomUUID()))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(f.audit()).hasSize(1);
    var entry = f.audit().getFirst();
    assertThat(entry.eventType()).isEqualTo("METER_REPLACED");
    assertThat(entry.targetType()).isEqualTo("METER");
    assertThat(entry.targetId()).isEqualTo(f.old().toString());
    assertThat(entry.actorAccountId()).isEqualTo(f.actor());
    assertThat(entry.reason()).isEqualTo("Replacement");
    assertThat(entry.context().domain()).isEqualTo("FINANCE");
    assertThat(entry.context().actorRole()).isEqualTo("FINANCE_STAFF");
    assertThat(entry.context().effectiveAt()).isEqualTo(AT);
    assertThat(entry.oldValues())
        .containsEntry("assignmentId", f.assignment().toString())
        .containsEntry("assignmentRevision", f.revision())
        .containsEntry("to", AT.plusSeconds(100).toString());
    assertThat(entry.newValues())
        .containsEntry("closedAssignmentId", f.assignment().toString())
        .containsEntry("openedAssignmentId", outcome.openedAssignmentId().toString())
        .containsEntry("newMeterId", f.next().toString())
        .containsEntry("boundary", AT.toString())
        .containsEntry("oldFinalReading", "20")
        .containsEntry("newOpeningReading", "3")
        .containsEntry("oldFinalReadingId", outcome.oldFinalReadingId().toString())
        .containsEntry("newOpeningReadingId", outcome.newOpeningReadingId().toString())
        .containsEntry("evidenceId", f.proof().toString());
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void injectedReadingFailureRollsBackBothAssignmentsHistoryAndRequestThenSameRequestCanRetry()
      throws Exception {
    var f = fixture();
    var request = UUID.randomUUID();
    var original = f.reads.find(f.assignment);
    f.jdbc.execute(
        "CREATE FUNCTION replacement_test_fail() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'synthetic storage failure'; END $$");
    f.jdbc.execute(
        "CREATE TRIGGER replacement_test_failure BEFORE INSERT ON finance_reading FOR EACH ROW EXECUTE FUNCTION replacement_test_fail()");
    assertThatThrownBy(() -> replace(f, request))
        .isInstanceOf(org.springframework.dao.DataAccessException.class);
    assertThat(f.reads.find(f.assignment)).isEqualTo(original);
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_meter_assignment", Integer.class))
        .isOne();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment_revision", Integer.class))
        .isOne();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
    f.jdbc.execute("DROP TRIGGER replacement_test_failure ON finance_reading");
    assertThat(replace(f, request).openedAssignmentId()).isNotNull();
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void concurrentRequestsForOneOpaqueRevisionCannotCreateTwoReplacements() throws Exception {
    var f = fixture();
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.execute(s -> {
                  var result =
                      f.handler.replace(
                          f.actor,
                          UUID.randomUUID(),
                          f.assignment,
                          f.revision,
                          f.next,
                          AT,
                          f.proof,
                          "Replacement");
                  held.countDown();
                  try {
                    if (!release.await(15, TimeUnit.SECONDS))
                      throw new IllegalStateException("release timeout");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                  return result;
                }));
        assertThat(held.await(15, TimeUnit.SECONDS)).isTrue();
        var second = pool.submit(() -> replace(f, UUID.randomUUID()));
        LockWaits.awaitWaiters(f.jdbc, 1);
        release.countDown();
        assertThat(first.get(15, TimeUnit.SECONDS)).isNotNull();
        assertThatThrownBy(() -> second.get(15, TimeUnit.SECONDS))
            .hasCauseInstanceOf(IllegalArgumentException.class);
        assertThat(
                f.jdbc.queryForObject(
                    "SELECT count(*) FROM finance_meter_assignment", Integer.class))
            .isEqualTo(2);
        assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
            .isOne();
      } finally {
        release.countDown();
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void actualLaterObservationCannotBeOrphanedByReplacement() throws Exception {
    var f = fixture();
    var named = new NamedParameterJdbcTemplate(f.jdbc);
    f.tx.executeWithoutResult(s ->
        new ReadingWriteRepositoryAdapter(named)
            .insertAll(
                List.of(
                    new vn.edu.hust.dmhust.modules.finance.domain.repository.write
                        .ReadingWriteRepository.AcceptedReading(
                        new MeterReadingPolicy.Reading(
                            f.old, AT.plusSeconds(1), new java.math.BigDecimal("25"), "m3"),
                        f.proof,
                        f.actor,
                        AT.plusSeconds(1)))));
    var original = f.reads.find(f.assignment);
    assertThatThrownBy(() -> replace(f, UUID.randomUUID()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(f.reads.find(f.assignment)).isEqualTo(original);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isZero();
  }

  private void finalNoCharge(Fixture f, String basis) {
    var student = UUID.randomUUID();
    var id = UUID.randomUUID();
    var revision = UUID.randomUUID();
    f.jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','no-login',now(),now())",
        student,
        student + "@example.invalid");
    f.jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,DATE '2027-01-01',1,'NO_CHARGE',?)",
          id,
          student,
          revision);
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'NO_CHARGE',?::jsonb,'{\"complete\":true}'::jsonb,?,?)",
          revision,
          id,
          basis,
          java.sql.Timestamp.from(AT),
          f.actor);
    });
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void unresolvedHistoricalNoChargeBasisHoldsRatherThanPretendingSourceWasUnrelated()
      throws Exception {
    var f = fixture();
    finalNoCharge(f, "{}");
    var original = f.reads.find(f.assignment);
    assertThatThrownBy(() -> replace(f, UUID.randomUUID()))
        .isInstanceOf(IllegalStateException.class);
    assertThat(f.reads.find(f.assignment)).isEqualTo(original);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void knownZeroChargeLinesForAffectedUtilityAreProtectedEvenWithZeroDebt() throws Exception {
    var f = fixture();
    finalNoCharge(
        f,
        "{\"version\":\"F15-SOURCE-ADMISSION-v1\",\"lines\":[{\"roomId\":\""
            + f.room
            + "\",\"kind\":\"WATER\"}]}");
    assertThatThrownBy(() -> replace(f, UUID.randomUUID()))
        .isInstanceOf(IllegalStateException.class);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void knownEmptyFinalChargeBasisDoesNotBlockUnrelatedOrdinaryReplacement() throws Exception {
    var f = fixture();
    finalNoCharge(f, "{\"version\":\"F15-SOURCE-ADMISSION-v1\",\"lines\":[]}");
    assertThat(replace(f, UUID.randomUUID()).openedAssignmentId()).isNotNull();
  }
}
