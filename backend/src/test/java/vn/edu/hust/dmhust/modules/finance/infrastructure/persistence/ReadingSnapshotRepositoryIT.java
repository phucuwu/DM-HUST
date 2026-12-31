package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

class ReadingSnapshotRepositoryIT {
  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void correctionRetainsActualNeighborCycleWithoutChangingOrdinaryImportSnapshot()
      throws Exception {
    var f = fixture();
    var proof = UUID.randomUUID();
    var text =
        "{\"version\":\"v1\",\"meterId\":\""
            + f.meter
            + "\",\"registerLimit\":\"100\",\"cycleCount\":1,\"observations\":[{\"observedAt\":\""
            + AT.plusSeconds(60)
            + "\",\"registerValue\":\"10\"},{\"observedAt\":\""
            + AT.plusSeconds(120)
            + "\",\"registerValue\":\"20\"}],\"reason\":\"Actual retained cycle fixture\"}";
    var ids =
        f.tx.execute(s -> {
          guard(f);
          f.evidence.store(
              FinanceEvidence.create(
                  proof,
                  FinanceEvidence.Kind.ROLLOVER,
                  "application/json",
                  text.getBytes(StandardCharsets.UTF_8),
                  f.actor,
                  AT.plusSeconds(120)));
          return f.readings.insertAll(
              List.of(
                  new AcceptedReading(
                      row(f, AT, "1", f.source).reading(), f.source, f.actor, AT.plusSeconds(120)),
                  new AcceptedReading(
                      row(f, AT.plusSeconds(60), "10", f.source).reading(),
                      f.source,
                      f.actor,
                      AT.plusSeconds(120)),
                  new AcceptedReading(
                      row(f, AT.plusSeconds(120), "20", proof).reading(),
                      proof,
                      f.actor,
                      AT.plusSeconds(120))));
        });
    f.tx.executeWithoutResult(s -> {
      guard(f);
      var replacement = row(f, AT.plusSeconds(60), "10", f.source);
      assertThat(f.snapshots.readFor(List.of(replacement)).rollovers()).isEmpty();
      var snapshot = f.snapshots.readForCorrection(List.of(replacement), ids.get(1));
      assertThat(snapshot.rollovers()).containsOnlyKeys(proof);
      assertThat(snapshot.availableEvidence()).contains(proof);
      var checked =
          new ReadingCorrectionPolicy(Clock.fixed(AT.plusSeconds(300), ZoneOffset.UTC))
              .validate(replacement.reading(), replacement, snapshot);
      assertThat(checked.ready()).isTrue();
      assertThat(checked.consumption())
          .extracting(c -> c.quantity().intValueExact())
          .containsExactly(9, 110);
    });
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void correctionSnapshotRequeriesBothNeighborsAndLatestWithoutTheReplacedObservation()
      throws Exception {
    var f = fixture();
    var observations =
        List.of(
            row(f, AT, "1", f.source),
            row(f, AT.plusSeconds(60), "10", f.source),
            row(f, AT.plusSeconds(120), "20", f.source));
    var ids =
        f.tx.execute(s -> {
          guard(f);
          return f.readings.insertAll(
              observations.stream()
                  .map(
                      r -> new AcceptedReading(r.reading(), f.source, f.actor, AT.plusSeconds(120)))
                  .toList());
        });
    var replacement = List.of(row(f, AT.plusSeconds(60), "11", f.source));
    f.tx.executeWithoutResult(s -> {
      guard(f);
      var ordinary = f.snapshots.readFor(replacement);
      assertThat(ordinary.accepted()).extracting(r -> r.value().intValueExact()).contains(10, 20);
      var corrected = f.snapshots.readForCorrection(replacement, ids.get(1));
      assertThat(corrected.accepted())
          .extracting(MeterReadingPolicy.Reading::observedAt)
          .containsExactlyInAnyOrder(AT, AT.plusSeconds(120));
      assertThat(corrected.accepted())
          .extracting(r -> r.value().intValueExact())
          .containsExactlyInAnyOrder(1, 20);
      var moved =
          f.snapshots.readForCorrection(
              List.of(row(f, AT.plusSeconds(180), "21", f.source)), ids.get(1));
      // The vacated old location also needs its real predecessor; a new-time-only query loses it.
      assertThat(moved.accepted())
          .extracting(MeterReadingPolicy.Reading::observedAt)
          .containsExactlyInAnyOrder(AT, AT.plusSeconds(120));
      var correctionPolicy =
          new ReadingCorrectionPolicy(Clock.fixed(AT.plusSeconds(300), ZoneOffset.UTC));
      var original = observations.get(1).reading();
      var unchangedTime = correctionPolicy.validate(original, replacement.getFirst(), corrected);
      assertThat(unchangedTime.ready()).isTrue();
      assertThat(unchangedTime.consumption())
          .extracting(c -> c.quantity().intValueExact())
          .containsExactly(10, 9);
      var changedTime =
          correctionPolicy.validate(original, row(f, AT.plusSeconds(180), "21", f.source), moved);
      assertThat(changedTime.ready()).isTrue();
      assertThat(changedTime.consumption())
          .extracting(c -> c.quantity().intValueExact())
          .containsExactly(19, 1);
      var invalid =
          correctionPolicy.validate(
              original, row(f, AT.plusSeconds(60), "21", f.source), corrected);
      assertThat(invalid.ready()).isFalse();
      assertThat(invalid.consumption()).isEmpty();
      var last =
          f.snapshots.readForCorrection(
              List.of(row(f, AT.plusSeconds(120), "21", f.source)), ids.get(2));
      assertThat(last.accepted())
          .extracting(MeterReadingPolicy.Reading::observedAt)
          .containsExactly(AT.plusSeconds(60));
      assertThatIllegalArgumentException()
          .isThrownBy(() -> f.snapshots.readForCorrection(replacement, UUID.randomUUID()));
      assertThatIllegalArgumentException()
          .isThrownBy(() -> f.snapshots.readForCorrection(observations, ids.get(1)));
    });
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_reading_revision", Integer.class))
        .isEqualTo(3);
  }

  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID actor,
      UUID meter,
      UUID source,
      MeterWriteRepositoryAdapter meters,
      ReadingWriteRepositoryAdapter readings,
      EvidenceWriteRepositoryAdapter evidence,
      ReadingSnapshotReadRepositoryAdapter snapshots) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID actor = UUID.randomUUID(), meter = UUID.randomUUID(), source = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var housing = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var building = housing.building(1);
    var type = housing.roomType("Synthetic-" + actor, 1, 100, "ACTIVE", date);
    var room = housing.room(building, "101", type, date);
    var f =
        new Fixture(
            jdbc,
            tx,
            actor,
            meter,
            source,
            new MeterWriteRepositoryAdapter(named),
            new ReadingWriteRepositoryAdapter(named),
            new EvidenceWriteRepositoryAdapter(named),
            new ReadingSnapshotReadRepositoryAdapter(named, JsonMapper.builder().build()));
    var file =
        FinanceEvidence.create(
            source,
            FinanceEvidence.Kind.READING_SOURCE,
            "text/csv",
            ("meterId,observedAt,registerValue,unit,evidenceReference\n"
                    + meter
                    + ","
                    + AT
                    + ",99,m3,"
                    + source
                    + "\n")
                .getBytes(StandardCharsets.UTF_8),
            actor,
            AT);
    tx.executeWithoutResult(s -> {
      f.evidence.store(file);
      f.meters.insert(
          Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), new BigDecimal("100")));
      new MeterAssignmentWriteRepositoryAdapter(named)
          .insert(
              UUID.randomUUID(),
              new MeterAssignmentPolicy.Assignment(
                  meter, room, Meter.Utility.WATER, AT.minusSeconds(1), null),
              source,
              actor,
              AT);
    });
    return f;
  }

  private void guard(Fixture f) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
    assertThat(f.meters.lock(Set.of(f.meter))).containsExactly(f.meter);
  }

  private SourceRow row(Fixture f, Instant time, String value, UUID evidence) {
    return new SourceRow(
        new MeterReadingPolicy.Reading(f.meter, time, new BigDecimal(value), "m3"), evidence);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-002-06")
  void loadsActualAnchorsAndVerifiedProofBeforeComputingOneCycle() throws Exception {
    var f = fixture();
    UUID proofId = UUID.randomUUID();
    String proof =
        """
        {"version":"v1","meterId":"%s","registerLimit":"100","cycleCount":1,
         "observations":[{"observedAt":"%s","registerValue":"99"},
                         {"observedAt":"%s","registerValue":"2"}],"reason":"Observed crossing"}
        """
            .formatted(f.meter, AT, AT.plusSeconds(60));
    f.tx.executeWithoutResult(s -> {
      guard(f);
      f.evidence.store(
          FinanceEvidence.create(
              proofId,
              FinanceEvidence.Kind.ROLLOVER,
              "application/json",
              proof.getBytes(StandardCharsets.UTF_8),
              f.actor,
              AT.plusSeconds(60)));
      f.readings.insertAll(
          List.of(
              new AcceptedReading(row(f, AT, "99", f.source).reading(), f.source, f.actor, AT)));
    });
    var rows = List.of(row(f, AT.plusSeconds(60), "2", proofId));
    var result =
        f.tx.execute(s -> {
          guard(f);
          var snapshot = f.snapshots.readFor(rows);
          assertThat(snapshot.accepted())
              .singleElement()
              .satisfies(reading -> assertThat(reading.value()).isEqualByComparingTo("99"));
          assertThat(snapshot.rollovers()).containsKey(proofId);
          assertThat(snapshot.completeHistory()).containsExactly(f.meter);
          return new ReadingBatchPolicy(Clock.fixed(AT.plusSeconds(60), ZoneOffset.UTC))
              .validate(rows, snapshot);
        });
    assertThat(result.ready()).isTrue();
    assertThat(result.consumption())
        .singleElement()
        .satisfies(c -> {
          assertThat(c.quantity()).isEqualByComparingTo("3");
          assertThat(c.rolloverEvidence()).isEqualTo(proofId);
        });
    // Simulate an already-corrupt stored source, independently of UPDATE protection.
    UUID damagedId = UUID.randomUUID();
    var validProof =
        FinanceEvidence.create(
            proofId,
            FinanceEvidence.Kind.ROLLOVER,
            "application/json",
            proof.getBytes(StandardCharsets.UTF_8),
            f.actor,
            AT.plusSeconds(60));
    f.jdbc.update(
        "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,'ROLLOVER',?,?,?,'application/json',?,?,false)",
        damagedId,
        proof.replace("\"99\"", "\"98\"").getBytes(StandardCharsets.UTF_8),
        validProof.sha256(),
        validProof.sizeBytes(),
        f.actor,
        java.sql.Timestamp.from(AT.plusSeconds(60)));
    var damagedRows = List.of(row(f, AT.plusSeconds(60), "2", damagedId));
    var rejected =
        f.tx.execute(s -> {
          guard(f);
          var snapshot = f.snapshots.readFor(damagedRows);
          assertThat(snapshot.availableEvidence()).doesNotContain(damagedId);
          return new ReadingBatchPolicy(Clock.fixed(AT.plusSeconds(60), ZoneOffset.UTC))
              .validate(damagedRows, snapshot);
        });
    assertThat(rejected.ready()).isFalse();
    assertThat(rejected.newReadings()).isEmpty();
    assertThat(rejected.consumption()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-05")
  void keepsLatestBeyondBothNeighborsForEachRequestedMeter() throws Exception {
    var f = fixture();
    var other = UUID.randomUUID();
    var first = row(f, AT, "1", f.source);
    var second =
        new SourceRow(new MeterReadingPolicy.Reading(other, AT, BigDecimal.ONE, "m3"), f.source);
    f.tx.executeWithoutResult(s -> {
      f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
      f.meters.insert(Meter.create(other, Meter.Utility.WATER, "m3", other.toString(), null));
      f.meters.lock(Set.of(f.meter, other));
      var history = new ArrayList<AcceptedReading>();
      for (var meter : List.of(f.meter, other)) {
        for (int i = 0; i < 4; i++) {
          var at = AT.plusSeconds(60L * i);
          history.add(
              new AcceptedReading(
                  new MeterReadingPolicy.Reading(meter, at, BigDecimal.valueOf(i + 1), "m3"),
                  f.source,
                  f.actor,
                  at));
        }
      }
      f.readings.insertAll(history);
      var snapshot = f.snapshots.readFor(List.of(first, second, first));
      assertThat(snapshot.accepted())
          .extracting(MeterReadingPolicy.Reading::meterId, MeterReadingPolicy.Reading::observedAt)
          .containsExactlyInAnyOrder(
              tuple(f.meter, AT),
              tuple(f.meter, AT.plusSeconds(60)),
              tuple(f.meter, AT.plusSeconds(180)),
              tuple(other, AT),
              tuple(other, AT.plusSeconds(60)),
              tuple(other, AT.plusSeconds(180)));
    });
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-05")
  void distinguishesKnownEmptyHistoryFromProducerFailureAndKeepsLatestAnchor() throws Exception {
    var f = fixture();
    var rows = List.of(row(f, AT, "99", f.source));
    f.tx.executeWithoutResult(s -> {
      guard(f);
      var snapshot = f.snapshots.readFor(rows);
      assertThat(snapshot.accepted()).isEmpty();
      assertThat(snapshot.completeHistory()).containsExactly(f.meter);
      var result = new ReadingBatchPolicy(Clock.fixed(AT, ZoneOffset.UTC)).validate(rows, snapshot);
      assertThat(result.ready()).isTrue();
      assertThat(result.consumption()).isEmpty();
      f.readings.insertAll(
          List.of(new AcceptedReading(rows.getFirst().reading(), f.source, f.actor, AT)));
      f.readings.insertAll(
          List.of(
              new AcceptedReading(
                  row(f, AT.plusSeconds(60), "99", f.source).reading(),
                  f.source,
                  f.actor,
                  AT.plusSeconds(60))));
      var anchors = f.snapshots.readFor(rows).accepted();
      assertThat(anchors)
          .extracting(MeterReadingPolicy.Reading::observedAt)
          .containsExactly(AT, AT.plusSeconds(60));
    });
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              guard(f);
              f.jdbc.execute("ALTER TABLE finance_reading RENAME TO unavailable_reading");
              f.snapshots.readFor(rows);
            }))
        .isInstanceOf(DataAccessException.class);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-03")
  @Tag("AC-S2-F15-002-05")
  void waitingValidatorSeesTheCommittedPredecessorAfterTheMeterGuard() throws Exception {
    var f = fixture();
    var locked = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var waiting = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      Future<?> first =
          pool.submit(() ->
              f.tx.executeWithoutResult(s -> {
                guard(f);
                f.readings.insertAll(
                    List.of(
                        new AcceptedReading(
                            row(f, AT, "99", f.source).reading(), f.source, f.actor, AT)));
                locked.countDown();
                try {
                  if (!release.await(10, TimeUnit.SECONDS))
                    throw new IllegalStateException("Test release timed out");
                } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(interrupted);
                }
              }));
      try {
        assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
        var second =
            pool.submit(() ->
                f.tx.execute(s -> {
                  waiting.countDown();
                  guard(f);
                  var rows = List.of(row(f, AT.plusSeconds(60), "99", f.source));
                  return new ReadingBatchPolicy(Clock.fixed(AT.plusSeconds(60), ZoneOffset.UTC))
                      .validate(rows, f.snapshots.readFor(rows));
                }));
        assertThat(waiting.await(10, TimeUnit.SECONDS)).isTrue();
        assertThatThrownBy(() -> second.get(200, TimeUnit.MILLISECONDS))
            .isInstanceOf(TimeoutException.class);
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        var result = second.get(10, TimeUnit.SECONDS);
        assertThat(result.ready()).isTrue();
        assertThat(result.consumption())
            .singleElement()
            .satisfies(c -> {
              assertThat(c.from()).isEqualTo(AT);
              assertThat(c.quantity()).isEqualByComparingTo("0");
            });
      } finally {
        release.countDown();
      }
    }
  }
}
