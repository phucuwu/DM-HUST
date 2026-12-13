package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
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
import vn.edu.hust.dmhust.support.*;

class ReadingCorrectionRepositoryIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID actor,
      UUID meter,
      UUID reading,
      UUID proof,
      ReadingWriteRepositoryAdapter write,
      SourceCorrectionWriteRepositoryAdapter origins) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID actor = UUID.randomUUID(),
        meter = UUID.randomUUID(),
        source = UUID.randomUUID(),
        proof = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','synthetic',now(),now())",
        actor,
        actor + "@example.invalid");
    var write = new ReadingWriteRepositoryAdapter(named);
    var ids =
        tx.execute(s -> {
          new MeterWriteRepositoryAdapter(named)
              .insert(Meter.create(meter, Meter.Utility.WATER, "m3", "Synthetic-" + meter, null));
          var evidence = new EvidenceWriteRepositoryAdapter(named);
          evidence.store(
              FinanceEvidence.create(
                  source,
                  FinanceEvidence.Kind.READING_SOURCE,
                  "text/plain",
                  "Synthetic original readings".getBytes(StandardCharsets.UTF_8),
                  actor,
                  AT));
          evidence.store(
              FinanceEvidence.create(
                  proof,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic corrected observation evidence".getBytes(StandardCharsets.UTF_8),
                  actor,
                  AT));
          return write.insertAll(
              List.of(
                  new AcceptedReading(
                      new MeterReadingPolicy.Reading(
                          meter, AT.minusSeconds(2), BigDecimal.TEN, "m3"),
                      source,
                      actor,
                      AT),
                  new AcceptedReading(
                      new MeterReadingPolicy.Reading(
                          meter, AT.minusSeconds(1), new BigDecimal("20"), "m3"),
                      source,
                      actor,
                      AT)));
        });
    return new Fixture(
        jdbc,
        tx,
        actor,
        meter,
        ids.getFirst(),
        proof,
        write,
        new SourceCorrectionWriteRepositoryAdapter(named));
  }

  private SourceCorrection origin(Fixture f) {
    return new SourceCorrection(
        UUID.randomUUID(),
        "READING",
        f.reading,
        "1",
        "2",
        f.proof,
        "Synthetic corrected observation",
        f.actor,
        AT);
  }

  private MeterReadingPolicy.Reading value(Fixture f, Instant observed) {
    return new MeterReadingPolicy.Reading(f.meter, observed, new BigDecimal("11"), "m3");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void correctionPreservesOriginalHistoryAndAcceptanceAndRollsBackOriginOnCollisionOrLateFailure()
      throws Exception {
    var f = fixture();
    var c = origin(f);
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              f.origins.insert(c);
              f.write.correct(f.reading, 1, value(f, AT.minusSeconds(1)), c);
            }))
        .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_source_correction", Integer.class))
        .isZero();
    f.tx.executeWithoutResult(s -> {
      f.origins.insert(c);
      f.write.correct(f.reading, 1, value(f, AT.minusSeconds(2)), c);
      s.setRollbackOnly();
    });
    assertThat(
            f.jdbc.queryForObject(
                "SELECT source_revision FROM finance_reading WHERE id=?", Long.class, f.reading))
        .isOne();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_reading_revision WHERE reading_id=?",
                Integer.class,
                f.reading))
        .isOne();
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_source_correction", Integer.class))
        .isZero();
    f.tx.executeWithoutResult(s -> {
      f.origins.insert(c);
      f.write.correct(f.reading, 1, value(f, AT.minusSeconds(2)), c);
    });
    assertThat(
            f.jdbc.queryForObject(
                "SELECT register_value FROM finance_reading WHERE id=?",
                BigDecimal.class,
                f.reading))
        .isEqualByComparingTo("11");
    assertThat(
            f.jdbc.queryForObject(
                "SELECT register_value FROM finance_reading_revision WHERE reading_id=? AND revision=1",
                BigDecimal.class,
                f.reading))
        .isEqualByComparingTo("10");
    assertThat(
            f.jdbc
                .queryForObject(
                    "SELECT accepted_at FROM finance_reading WHERE id=?",
                    java.sql.Timestamp.class,
                    f.reading)
                .toInstant())
        .isEqualTo(AT);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT source_correction_id FROM finance_reading_revision WHERE reading_id=? AND revision=2",
                UUID.class,
                f.reading))
        .isEqualTo(c.id());
    var read = new ReadingReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var current = read.find(f.reading).orElseThrow();
    assertThat(current.meterId()).isEqualTo(f.meter);
    assertThat(current.acceptedAt()).isEqualTo(AT);
    assertThat(current.revision().revision()).isEqualTo(2);
    assertThat(current.revision().value()).isEqualByComparingTo("11");
    assertThat(current.revision().sourceCorrectionId()).isEqualTo(c.id());
    var firstPage = read.history(f.reading, 0, 1).orElseThrow();
    var secondPage = read.history(f.reading, 1, 1).orElseThrow();
    assertThat(firstPage.total()).isEqualTo(2);
    assertThat(firstPage.revisions())
        .singleElement()
        .satisfies(r -> {
          assertThat(r.value()).isEqualByComparingTo("10");
          assertThat(r.sourceCorrectionId()).isNull();
        });
    assertThat(secondPage.revisions()).containsExactly(current.revision());
    var beyond = read.history(f.reading, Integer.MAX_VALUE, 100).orElseThrow();
    assertThat(beyond.revisions()).isEmpty();
    assertThat(beyond.total()).isEqualTo(2);
    UUID absent = UUID.randomUUID();
    assertThat(read.find(absent)).isEmpty();
    assertThat(read.history(absent, 0, 20)).isEmpty();
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update("UPDATE finance_reading SET register_value=12 WHERE id=?", f.reading);
      assertThatIllegalStateException().isThrownBy(() -> read.find(f.reading));
      s.setRollbackOnly();
    });
    assertThat(read.find(f.reading)).contains(current);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(
                s -> f.write.correct(f.reading, 1, value(f, AT.minusSeconds(2)), c)));
    assertThatThrownBy(() ->
            f.jdbc.update(
                "UPDATE finance_reading_revision SET register_value=0 WHERE reading_id=?",
                f.reading))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void concurrentSameRevisionCorrectionWaitsForMeterGuardAndCannotAppendAnotherRevision()
      throws Exception {
    var f = fixture();
    var c = origin(f);
    f.tx.executeWithoutResult(s -> f.origins.insert(c));
    var unretained =
        new SourceCorrection(
            UUID.randomUUID(), "READING", f.reading, "1", "2", f.proof, c.reason(), f.actor, AT);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(
                s -> f.write.correct(f.reading, 1, value(f, AT.minusSeconds(2)), unretained)));
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  f.write.correct(f.reading, 1, value(f, AT.minusSeconds(2)), c);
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
                f.tx.executeWithoutResult(
                    s -> f.write.correct(f.reading, 1, value(f, AT.minusSeconds(2)), c)));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(second).isNotDone();
        release.countDown();
        first.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> second.get(10, TimeUnit.SECONDS))
            .hasCauseInstanceOf(IllegalArgumentException.class);
        assertThat(
                f.jdbc.queryForObject(
                    "SELECT count(*) FROM finance_reading_revision WHERE reading_id=?",
                    Integer.class,
                    f.reading))
            .isEqualTo(2);
      } finally {
        release.countDown();
      }
    }
  }
}
