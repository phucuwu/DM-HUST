package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.*;

class MeterAssignmentRepositoryIT {
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void meterAssignmentPagesDistinguishMissingEmptyAndBeyondLast() throws Exception {
    var f = fixture();
    var read = new MeterAssignmentReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    assertThat(read.forMeter(UUID.randomUUID(), 0, 20)).isEmpty();
    assertThat(read.forMeter(f.first, 0, 20).orElseThrow().assignments()).isEmpty();
    assertThatIllegalArgumentException().isThrownBy(() -> read.forMeter(f.first, -1, 20));
    var first = f.tx.execute(s -> insert(f, f.first, f.room, boundary, boundary.plusSeconds(60)));
    var second = f.tx.execute(s -> insert(f, f.first, f.room, boundary.plusSeconds(60), null));
    assertThat(read.forMeter(f.first, 0, 1).orElseThrow().assignments())
        .extracting("id")
        .containsExactly(first);
    assertThat(read.forMeter(f.first, 1, 1).orElseThrow().assignments())
        .extracting("id")
        .containsExactly(second);
    var beyond = read.forMeter(f.first, 2, 1).orElseThrow();
    assertThat(beyond.assignments()).isEmpty();
    assertThat(beyond.total()).isEqualTo(2L);
    assertThat(read.forMeter(f.second, 0, 20).orElseThrow().total()).isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-06")
  void closurePreservesHistoryRollsBackReplacementAndSerializesStaleRevision() throws Exception {
    var f = fixture();
    var id = f.tx.execute(s -> insert(f, f.first, f.room, boundary, null));
    var read = new MeterAssignmentReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var original = read.find(id).orElseThrow();
    var previous = original.revision().assignment();
    var end = boundary.plusSeconds(60);
    UUID proof = UUID.randomUUID();
    f.tx.executeWithoutResult(s ->
        new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
            .store(
                FinanceEvidence.create(
                    proof,
                    FinanceEvidence.Kind.REPLACEMENT,
                    "text/plain",
                    "Synthetic actual replacement"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    f.actor,
                    boundary)));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s ->
                f.assignments.close(
                    id, 1, previous, end, f.evidence, "Wrong purpose", f.actor, end)));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              new MeterWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
                  .lock(Set.of(f.first, f.second));
              f.assignments.close(id, 1, previous, end, proof, "Actual replacement", f.actor, end);
              insert(f, f.second, f.room, end, null);
              throw new IllegalStateException("Synthetic failure after both changes");
            }));
    assertThat(read.find(id)).contains(original);
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_meter_assignment", Integer.class))
        .isOne();
    assertThat(read.history(id, 0, 20).orElseThrow().revisions())
        .containsExactly(original.revision());
    f.tx.executeWithoutResult(s -> {
      new ReadingWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
          .insertAll(
              List.of(
                  new vn.edu.hust.dmhust.modules.finance.domain.repository.write
                      .ReadingWriteRepository.AcceptedReading(
                      new MeterReadingPolicy.Reading(
                          f.first, end.plusSeconds(1), java.math.BigDecimal.ONE, "m3"),
                      f.evidence,
                      f.actor,
                      end.plusSeconds(1))));
      assertThatIllegalArgumentException()
          .isThrownBy(() ->
              f.assignments.close(
                  id, 1, previous, end, proof, "Unsupported earlier boundary", f.actor, end));
      s.setRollbackOnly();
    });
    var holding = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var started = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var first =
          executor.submit(() ->
              f.tx.executeWithoutResult(s -> {
                f.assignments.close(
                    id, 1, previous, end, proof, "Actual replacement", f.actor, end);
                holding.countDown();
                try {
                  if (!release.await(10, TimeUnit.SECONDS))
                    throw new IllegalStateException("Test release timeout");
                } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(interrupted);
                }
              }));
      try {
        assertThat(holding.await(10, TimeUnit.SECONDS)).isTrue();
        var second =
            executor.submit(() -> {
              started.countDown();
              try {
                f.tx.executeWithoutResult(s ->
                    f.assignments.close(
                        id, 1, previous, end, proof, "Competing replacement", f.actor, end));
                return true;
              } catch (IllegalArgumentException stale) {
                return false;
              }
            });
        assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();
        assertThatThrownBy(() -> second.get(200, TimeUnit.MILLISECONDS))
            .isInstanceOf(TimeoutException.class);
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        assertThat(second.get(10, TimeUnit.SECONDS)).isFalse();
      } finally {
        release.countDown();
      }
    }
    assertThat(read.find(id).orElseThrow().revision().assignment().to()).isEqualTo(end);
    assertThat(read.find(id).orElseThrow().revision().evidenceReference()).isEqualTo(proof);
    var history = read.history(id, 0, 20).orElseThrow();
    assertThat(history.total()).isEqualTo(2);
    assertThat(history.revisions().getFirst()).isEqualTo(original.revision());
    assertThat(history.revisions().getLast().evidenceReference()).isEqualTo(proof);
    var g = fixture();
    var originalEnd = boundary.plusSeconds(120);
    var finiteId = g.tx.execute(s -> insert(g, g.first, g.room, boundary, originalEnd));
    var gRead = new MeterAssignmentReadRepositoryAdapter(new NamedParameterJdbcTemplate(g.jdbc));
    var finiteOriginal = gRead.find(finiteId).orElseThrow();
    var finiteProof = UUID.randomUUID();
    g.tx.executeWithoutResult(s -> {
      new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(g.jdbc))
          .store(
              FinanceEvidence.create(
                  finiteProof,
                  FinanceEvidence.Kind.REPLACEMENT,
                  "text/plain",
                  "Synthetic finite assignment replacement"
                      .getBytes(java.nio.charset.StandardCharsets.UTF_8),
                  g.actor,
                  boundary));
      insert(g, g.first, g.otherRoom, originalEnd, null);
      new ReadingWriteRepositoryAdapter(new NamedParameterJdbcTemplate(g.jdbc))
          .insertAll(
              List.of(
                  new vn.edu.hust.dmhust.modules.finance.domain.repository.write
                      .ReadingWriteRepository.AcceptedReading(
                      new MeterReadingPolicy.Reading(
                          g.first, originalEnd.plusSeconds(1), java.math.BigDecimal.ONE, "m3"),
                      g.evidence,
                      g.actor,
                      originalEnd.plusSeconds(1))));
    });
    g.tx.executeWithoutResult(s -> {
      new MeterWriteRepositoryAdapter(new NamedParameterJdbcTemplate(g.jdbc))
          .lock(Set.of(g.first, g.second));
      g.assignments.close(
          finiteId,
          1,
          finiteOriginal.revision().assignment(),
          end,
          finiteProof,
          "Replace within finite interval",
          g.actor,
          end);
      insert(g, g.second, g.room, end, originalEnd);
    });
    assertThat(gRead.find(finiteId).orElseThrow().revision().assignment().to()).isEqualTo(end);
    assertThat(gRead.history(finiteId, 0, 20).orElseThrow().revisions().getFirst())
        .isEqualTo(finiteOriginal.revision());
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void assignmentReaderRetainsActualHistoryAndRejectsAnUnmatchedCurrentProjection()
      throws Exception {
    var f = fixture();
    var id = f.tx.execute(s -> insert(f, f.first, f.room, boundary, null));
    var read = new MeterAssignmentReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var original = read.find(id).orElseThrow();
    assertThat(original.id()).isEqualTo(id);
    assertThat(original.revision().assignment())
        .isEqualTo(
            new MeterAssignmentPolicy.Assignment(
                f.first, f.room, Meter.Utility.WATER, boundary, null));
    assertThat(original.revision().evidenceReference()).isEqualTo(f.evidence);
    assertThat(original.revision().actorId()).isEqualTo(f.actor);
    assertThat(original.revision().recordedAt()).isEqualTo(boundary);
    assertThat(read.find(UUID.randomUUID())).isEmpty();
    assertThat(read.history(UUID.randomUUID(), 0, 20)).isEmpty();
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "UPDATE finance_meter_assignment SET effective_to=? WHERE id=?",
          java.sql.Timestamp.from(boundary.plusSeconds(120)),
          id);
      assertThatIllegalStateException().isThrownBy(() -> read.find(id));
      s.setRollbackOnly();
    });
    assertThat(read.find(id)).contains(original);
    UUID child = UUID.randomUUID();
    f.tx.executeWithoutResult(s -> {
      // Synthetic retained revision fixture, not a production replacement command or fake producer.
      f.jdbc.update(
          """
          INSERT INTO finance_meter_assignment_revision(id,assignment_id,revision,effective_from,effective_to,meter_id,room_id,utility,evidence_reference,recorded_at,actor_id)
          SELECT ?,assignment_id,2,effective_from,?,meter_id,room_id,utility,evidence_reference,?,actor_id
          FROM finance_meter_assignment_revision WHERE assignment_id=? AND revision=1
          """,
          child,
          java.sql.Timestamp.from(boundary.plusSeconds(120)),
          java.sql.Timestamp.from(boundary.plusSeconds(120)),
          id);
      f.jdbc.update(
          "UPDATE finance_meter_assignment SET effective_to=?,current_revision=? WHERE id=?",
          java.sql.Timestamp.from(boundary.plusSeconds(120)),
          child,
          id);
    });
    var current = read.find(id).orElseThrow();
    assertThat(current.revision().revision()).isEqualTo(2);
    assertThat(current.revision().assignment().to()).isEqualTo(boundary.plusSeconds(120));
    assertThat(read.history(id, 0, 1).orElseThrow().revisions())
        .containsExactly(original.revision());
    var second = read.history(id, 1, 1).orElseThrow();
    assertThat(second.total()).isEqualTo(2);
    assertThat(second.revisions()).containsExactly(current.revision());
    var beyond = read.history(id, Integer.MAX_VALUE, 100).orElseThrow();
    assertThat(beyond.total()).isEqualTo(2);
    assertThat(beyond.revisions()).isEmpty();
    assertThatThrownBy(() -> second.revisions().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(s ->
                f.jdbc.update(
                    "DELETE FROM finance_meter_assignment_revision WHERE id=?",
                    original.revision().id())))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    f.tx.setReadOnly(true);
    f.tx.executeWithoutResult(s -> {
      assertThat(read.find(id)).contains(current);
      assertThat(read.history(id, 0, 20).orElseThrow().revisions())
          .containsExactly(original.revision(), current.revision());
    });
  }

  private SourceCorrection tariffOrigin(Setup f, UUID tariff, long previous, long next) {
    UUID evidence = UUID.randomUUID();
    new EvidenceWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
        .store(
            FinanceEvidence.create(
                evidence,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                "Synthetic tariff amendment evidence"
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8),
                f.actor,
                boundary));
    var origin =
        new SourceCorrection(
            UUID.randomUUID(),
            "TARIFF",
            tariff,
            Long.toString(previous),
            Long.toString(next),
            evidence,
            "Synthetic supported tariff amendment",
            f.actor,
            boundary);
    new SourceCorrectionWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc))
        .insert(origin);
    return origin;
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void tariffAmendmentRejectsUnretainedOriginAndConcurrentSameRevisionCannotAppendTwice()
      throws Exception {
    var f = fixture();
    UUID assignment = f.tx.execute(s -> insert(f, f.first, f.room, boundary, null));
    var named = new NamedParameterJdbcTemplate(f.jdbc);
    var write = new TariffWriteRepositoryAdapter(named);
    UUID id = UUID.randomUUID();
    var previous =
        new UtilityTariff.Rate(
            assignment,
            Meter.Utility.WATER,
            LocalDate.of(2027, 1, 1),
            java.math.BigDecimal.ONE,
            1,
            false);
    f.tx.executeWithoutResult(s -> write.insert(id, previous, f.actor, boundary));
    var next =
        new UtilityTariff(Clock.fixed(boundary, ZoneOffset.UTC), VN)
            .amendFuture(previous, 1, java.math.BigDecimal.TEN, false, false);
    var retained = f.tx.execute(s -> tariffOrigin(f, id, 1, 2));
    var unretained =
        new SourceCorrection(
            UUID.randomUUID(),
            retained.sourceKind(),
            retained.sourceId(),
            "1",
            "2",
            retained.evidenceReference(),
            retained.reason(),
            f.actor,
            boundary);
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> f.tx.executeWithoutResult(s -> write.amend(id, previous, next, unretained)));
    assertThat(new TariffReadRepositoryAdapter(named).find(id))
        .get()
        .usingRecursiveComparison()
        .withComparatorForType(java.math.BigDecimal::compareTo, java.math.BigDecimal.class)
        .isEqualTo(previous);
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  write.amend(id, previous, next, retained);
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
            pool.submit(
                () -> f.tx.executeWithoutResult(s -> write.amend(id, previous, next, retained)));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(second).isNotDone();
        assertThat(new TariffReadRepositoryAdapter(named).find(id))
            .get()
            .usingRecursiveComparison()
            .withComparatorForType(java.math.BigDecimal::compareTo, java.math.BigDecimal.class)
            .isEqualTo(previous);
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> second.get(10, TimeUnit.SECONDS))
            .hasCauseInstanceOf(IllegalArgumentException.class);
        assertThat(new TariffReadRepositoryAdapter(named).find(id))
            .get()
            .usingRecursiveComparison()
            .withComparatorForType(java.math.BigDecimal::compareTo, java.math.BigDecimal.class)
            .isEqualTo(next);
        assertThat(
                f.jdbc.queryForObject(
                    "SELECT count(*) FROM finance_tariff_revision WHERE tariff_id=?",
                    Integer.class,
                    id))
            .isEqualTo(2);
      } finally {
        release.countDown();
      }
    }
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void tariffAmendmentPreservesHistoryZeroPriceAndCancellationFallbackAtomically()
      throws Exception {
    var f = fixture();
    UUID assignment = f.tx.execute(s -> insert(f, f.first, f.room, boundary, null));
    var named = new NamedParameterJdbcTemplate(f.jdbc);
    var write = new TariffWriteRepositoryAdapter(named);
    var read = new TariffReadRepositoryAdapter(named);
    UUID oldId = UUID.randomUUID(), futureId = UUID.randomUUID();
    var previous =
        new UtilityTariff.Rate(
            assignment,
            Meter.Utility.WATER,
            LocalDate.of(2027, 2, 1),
            java.math.BigDecimal.TEN,
            1,
            false);
    f.tx.executeWithoutResult(s -> {
      write.insert(
          oldId,
          new UtilityTariff.Rate(
              assignment,
              Meter.Utility.WATER,
              LocalDate.of(2027, 1, 1),
              java.math.BigDecimal.ONE,
              1,
              false),
          f.actor,
          boundary);
      write.insert(futureId, previous, f.actor, boundary);
    });
    var policy = new UtilityTariff(Clock.fixed(boundary, ZoneOffset.UTC), VN);
    var zero = policy.amendFuture(previous, 1, java.math.BigDecimal.ZERO, false, false);
    f.tx.executeWithoutResult(
        s -> write.amend(futureId, previous, zero, tariffOrigin(f, futureId, 1, 2)));
    assertThat(read.find(futureId))
        .get()
        .usingRecursiveComparison()
        .withComparatorForType(java.math.BigDecimal::compareTo, java.math.BigDecimal.class)
        .isEqualTo(zero);
    assertThat(
            read.effective(assignment, Meter.Utility.WATER, YearMonth.of(2027, 2))
                .orElseThrow()
                .price())
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT unit_price FROM finance_tariff_revision WHERE tariff_id=? AND revision=1",
                java.math.BigDecimal.class,
                futureId))
        .isEqualByComparingTo("10");
    var cancelled = policy.amendFuture(zero, 2, null, true, false);
    f.tx.executeWithoutResult(s -> {
      write.amend(futureId, zero, cancelled, tariffOrigin(f, futureId, 2, 3));
      s.setRollbackOnly();
    });
    assertThat(read.find(futureId))
        .get()
        .usingRecursiveComparison()
        .withComparatorForType(java.math.BigDecimal::compareTo, java.math.BigDecimal.class)
        .isEqualTo(zero);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_tariff_revision WHERE tariff_id=?",
                Integer.class,
                futureId))
        .isEqualTo(2);
    f.tx.executeWithoutResult(
        s -> write.amend(futureId, zero, cancelled, tariffOrigin(f, futureId, 2, 3)));
    assertThat(read.find(futureId))
        .get()
        .usingRecursiveComparison()
        .withComparatorForType(java.math.BigDecimal::compareTo, java.math.BigDecimal.class)
        .isEqualTo(cancelled);
    var history = new TariffHistoryReadRepositoryAdapter(named);
    var firstPage = history.read(futureId, 0, 2).orElseThrow();
    var lastPage = history.read(futureId, 1, 2).orElseThrow();
    assertThat(firstPage.total()).isEqualTo(3);
    assertThat(firstPage.revisions()).extracting(r -> r.revision()).containsExactly(1L, 2L);
    assertThat(firstPage.revisions().getFirst().unitPrice()).isEqualByComparingTo("10");
    assertThat(firstPage.revisions().get(1).unitPrice()).isZero();
    assertThat(firstPage.revisions().get(1).sourceCorrectionId()).isNotNull();
    assertThat(lastPage.total()).isEqualTo(3);
    assertThat(lastPage.revisions())
        .singleElement()
        .satisfies(r -> {
          assertThat(r.action()).isEqualTo("CANCEL_FUTURE");
          assertThat(r.unitPrice()).isNull();
          assertThat(r.actorId()).isEqualTo(f.actor);
          assertThat(r.sourceCorrectionId()).isNotNull();
          assertThat(r.reason()).isEqualTo("Synthetic supported tariff amendment");
        });
    var beyond = history.read(futureId, Integer.MAX_VALUE, 100).orElseThrow();
    assertThat(beyond.revisions()).isEmpty();
    assertThat(beyond.total()).isEqualTo(3);
    assertThat(history.read(UUID.randomUUID(), 0, 20)).isEmpty();
    assertThat(history.read(oldId, 0, 20).orElseThrow().total()).isOne();
    var readOnly = new TransactionTemplate(f.tx.getTransactionManager());
    readOnly.setReadOnly(true);
    assertThat(
            readOnly
                .<vn.edu.hust.dmhust.modules.finance.application.port.read
                        .TariffHistoryReadRepository.Page>
                    execute(s -> history.read(futureId, 0, 2).orElseThrow()))
        .isEqualTo(firstPage);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT unit_price FROM finance_tariff_revision WHERE tariff_id=? AND revision=3",
                java.math.BigDecimal.class,
                futureId))
        .isNull();
    assertThat(
            read.effective(assignment, Meter.Utility.WATER, YearMonth.of(2027, 2))
                .orElseThrow()
                .price())
        .isEqualByComparingTo("1");
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s ->
                write.amend(
                    futureId,
                    previous,
                    zero,
                    new SourceCorrectionReadRepositoryAdapter(named)
                        .origin("TARIFF", futureId, "1", "2")
                        .orElseThrow())));
  }

  private final Instant boundary = Instant.parse("2026-12-01T17:00:00Z");

  private record Setup(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID actor,
      UUID evidence,
      UUID room,
      UUID otherRoom,
      UUID first,
      UUID second,
      MeterAssignmentWriteRepositoryAdapter assignments) {}

  private Setup fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    var actor = UUID.randomUUID();
    var evidence = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    jdbc.update(
        "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,'READING_SOURCE',decode('01','hex'),?,1,'text/csv',?,now(),false)",
        evidence,
        "0".repeat(64),
        actor);
    var h = new HousingFixtures(jdbc);
    var building = h.building(1);
    var date = LocalDate.of(2026, 1, 1);
    var type = h.roomType("Synthetic-" + actor, 1, 100, "ACTIVE", date);
    var room = h.room(building, "101", type, date);
    var other = h.room(building, "102", type, date);
    var m1 = UUID.randomUUID();
    var m2 = UUID.randomUUID();
    var meters = new MeterWriteRepositoryAdapter(named);
    tx.executeWithoutResult(s -> {
      for (var id : List.of(m1, m2))
        meters.insert(Meter.create(id, Meter.Utility.WATER, "m3", id.toString(), null));
    });
    return new Setup(
        jdbc,
        tx,
        actor,
        evidence,
        room,
        other,
        m1,
        m2,
        new MeterAssignmentWriteRepositoryAdapter(named));
  }

  private UUID insert(Setup f, UUID meter, UUID room, Instant from, Instant to) {
    var id = UUID.randomUUID();
    f.assignments.insert(
        id,
        new MeterAssignmentPolicy.Assignment(meter, room, Meter.Utility.WATER, from, to),
        f.evidence,
        f.actor,
        boundary);
    return id;
  }

  @Test
  @Tag("AC-S2-F15-002-03")
  void concurrentReadingChunksReuseExistingAndNewIdsInEachCallersOrder() throws Exception {
    var f = fixture();
    var write = new ReadingWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var input = new ArrayList<AcceptedReading>();
    for (int i = 0; i < 502; i++) {
      var reading =
          new MeterReadingPolicy.Reading(
              i % 2 == 0 ? f.first : f.second,
              boundary.minusSeconds(250 - i / 2),
              BigDecimal.valueOf(i),
              "m3");
      input.add(new AcceptedReading(reading, f.evidence, f.actor, boundary));
    }
    var existing = f.tx.execute(s -> write.insertAll(List.of(input.getFirst(), input.getLast())));
    var ready = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var results = new ArrayList<Future<List<UUID>>>();
      for (var batch : List.of(input, input.reversed())) {
        results.add(
            pool.submit(() ->
                f.tx.execute(s -> {
                  try {
                    ready.await(10, TimeUnit.SECONDS);
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  } catch (BrokenBarrierException | TimeoutException e) {
                    throw new IllegalStateException(e);
                  }
                  return write.insertAll(batch);
                })));
      }
      var forward = results.getFirst().get(30, TimeUnit.SECONDS);
      var reverse = results.getLast().get(30, TimeUnit.SECONDS);
      assertThat(forward).hasSize(input.size()).doesNotHaveDuplicates();
      assertThat(reverse).isEqualTo(forward.reversed());
      assertThat(existing).containsExactly(forward.getFirst(), forward.getLast());
    }
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isEqualTo(input.size());
  }

  @Test
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-04")
  void readingChunksRetainFirstEvidenceAndOrderAndRollBackLateConflict() throws Exception {
    var f = fixture();
    var write = new ReadingWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var input = new ArrayList<AcceptedReading>();
    for (int i = 0; i < 1001; i++) {
      var reading =
          new MeterReadingPolicy.Reading(
              i % 2 == 0 ? f.first : f.second,
              boundary.minusNanos((i / 2) * 1000L),
              BigDecimal.valueOf(i),
              "m3");
      input.add(new AcceptedReading(reading, f.evidence, f.actor, boundary));
    }
    var conflict =
        new AcceptedReading(
            new MeterReadingPolicy.Reading(f.first, boundary, BigDecimal.ONE, "m3"),
            f.evidence,
            f.actor,
            boundary);
    input.add(conflict);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.tx.execute(s -> write.insertAll(input)))
        .withMessage("Conflicting accepted reading");
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isZero();

    input.removeLast();
    // Fail the revision insert after the last chunk's canonical row has been written.
    var last = input.getLast();
    input.set(
        input.size() - 1,
        new AcceptedReading(last.reading(), UUID.randomUUID(), f.actor, boundary));
    assertThatThrownBy(() -> f.tx.execute(s -> write.insertAll(input)))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)
        .hasMessageContaining("fk_finance_reading_revision_evidence_reference");
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isZero();
    input.set(input.size() - 1, last);
    var duplicate =
        new AcceptedReading(
            new MeterReadingPolicy.Reading(f.first, boundary, new BigDecimal("0.00"), "m3"),
            UUID.randomUUID(),
            f.actor,
            boundary.plusSeconds(1));
    input.add(2, duplicate);
    input.add(duplicate);
    var ids = f.tx.execute(s -> write.insertAll(input));
    var ordered =
        f.jdbc.queryForList("SELECT id FROM finance_reading ORDER BY register_value", UUID.class);
    assertThat(ordered).hasSize(1001);
    var expected = new ArrayList<>(ordered);
    expected.add(2, ordered.getFirst());
    expected.add(ordered.getFirst());
    assertThat(ids).containsExactlyElementsOf(expected);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_reading_revision WHERE evidence_reference=?",
                Integer.class,
                f.evidence))
        .isEqualTo(1001);
    var replay = f.tx.execute(s -> write.insertAll(input));
    assertThat(replay).isEqualTo(ids);
  }

  @Test
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-04")
  void readingBatchKeepsIdenticalDuplicateAndRollsBackEarlierRowsOnConflict() throws Exception {
    var f = fixture();
    var write = new ReadingWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var existing =
        new vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository
            .AcceptedReading(
            new MeterReadingPolicy.Reading(f.first, boundary, java.math.BigDecimal.TEN, "m3"),
            f.evidence,
            f.actor,
            boundary);
    var original = f.tx.execute(s -> write.insertAll(List.of(existing, existing)));
    assertThat(original).hasSize(2);
    assertThat(original.getFirst()).isEqualTo(original.getLast());
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isOne();
    var earlier =
        new vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository
            .AcceptedReading(
            new MeterReadingPolicy.Reading(
                f.first, boundary.minusSeconds(1), java.math.BigDecimal.ONE, "m3"),
            f.evidence,
            f.actor,
            boundary);
    var conflict =
        new vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository
            .AcceptedReading(
            new MeterReadingPolicy.Reading(f.first, boundary, java.math.BigDecimal.ONE, "m3"),
            f.evidence,
            f.actor,
            boundary);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> f.tx.execute(s -> write.insertAll(List.of(earlier, conflict))));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isOne();
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isOne();
    var repeated = f.tx.execute(s -> write.insertAll(List.of(existing)));
    assertThat(repeated).containsExactly(original.getFirst());
  }

  @Test
  @Tag("AC-S2-F15-003-02")
  void readsOnlyTheEffectiveTariffForTheExactAssignmentAfterCommit() throws Exception {
    var f = fixture();
    var id = f.tx.execute(s -> insert(f, f.first, f.room, boundary, null));
    var jdbc = new NamedParameterJdbcTemplate(f.jdbc);
    var write = new TariffWriteRepositoryAdapter(jdbc);
    var read = new TariffReadRepositoryAdapter(jdbc);
    var jan = YearMonth.of(2027, 1);
    var first =
        new UtilityTariff.Rate(
            id, Meter.Utility.WATER, jan.atDay(1), java.math.BigDecimal.ZERO, 1, false);
    var future =
        new UtilityTariff.Rate(
            id,
            Meter.Utility.WATER,
            jan.plusMonths(2).atDay(1),
            new java.math.BigDecimal("3.125"),
            1,
            false);
    f.tx.executeWithoutResult(s -> {
      write.insert(UUID.randomUUID(), first, f.actor, boundary);
      s.setRollbackOnly();
    });
    assertThat(read.effective(id, Meter.Utility.WATER, jan)).isEmpty();
    f.tx.executeWithoutResult(s -> {
      write.insert(UUID.randomUUID(), first, f.actor, boundary);
      write.insert(UUID.randomUUID(), future, f.actor, boundary);
    });
    assertThat(read.effective(id, Meter.Utility.WATER, jan.minusMonths(1))).isEmpty();
    assertThat(read.effective(id, Meter.Utility.WATER, jan.plusMonths(1)).orElseThrow().price())
        .isEqualByComparingTo("0");
    assertThat(read.effective(id, Meter.Utility.WATER, jan.plusMonths(2)).orElseThrow().price())
        .isEqualByComparingTo("3.125");
    assertThat(read.effective(id, Meter.Utility.ELECTRICITY, jan)).isEmpty();
    assertThat(read.effective(UUID.randomUUID(), Meter.Utility.WATER, jan)).isEmpty();
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(
                s -> write.insert(UUID.randomUUID(), first, f.actor, boundary)))
        .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void allowsTouchingIntervalsAndRollsBackBothProjectionAndRevision() throws Exception {
    var f = fixture();
    assertThatIllegalStateException().isThrownBy(() -> insert(f, f.first, f.room, boundary, null));
    f.tx.executeWithoutResult(s -> insert(f, f.first, f.room, boundary.minusSeconds(1), boundary));
    f.tx.executeWithoutResult(s -> insert(f, f.second, f.room, boundary, null));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(
                s -> insert(f, f.second, f.otherRoom, boundary.plusSeconds(1), null)));
    f.tx.executeWithoutResult(s -> {
      insert(f, f.first, f.otherRoom, boundary, null);
      s.setRollbackOnly();
    });
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_meter_assignment", Integer.class))
        .isEqualTo(2);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_meter_assignment_revision", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  void simultaneousFirstAssignmentsForDifferentMetersCannotDoubleBookRoom() throws Exception {
    var f = fixture();
    var firstHasGuard = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  insert(f, f.first, f.room, boundary, null);
                  firstHasGuard.countDown();
                  try {
                    if (!release.await(15, TimeUnit.SECONDS))
                      throw new IllegalStateException("Release timed out");
                  } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(ex);
                  }
                }));
        assertThat(firstHasGuard.await(10, TimeUnit.SECONDS)).isTrue();
        var second =
            pool.submit(
                () -> f.tx.executeWithoutResult(s -> insert(f, f.second, f.room, boundary, null)));
        LockWaits.awaitWaiters(f.jdbc, 1);
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> second.get(10, TimeUnit.SECONDS))
            .hasCauseInstanceOf(IllegalArgumentException.class);
        assertThat(
                f.jdbc.queryForObject(
                    "SELECT count(*) FROM finance_meter_assignment_revision", Integer.class))
            .isOne();
      } finally {
        release.countDown();
      }
    }
  }
}
