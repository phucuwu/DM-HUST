package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.support.*;

class SourceCorrectionRepositoryIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID actor,
      UUID evidence,
      UUID wrongEvidence,
      SourceCorrectionWriteRepositoryAdapter write,
      SourceCorrectionReadRepositoryAdapter read) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID actor = UUID.randomUUID(), evidence = UUID.randomUUID(), wrong = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','synthetic',now(),now())",
        actor,
        actor + "@example.invalid");
    var writer = new EvidenceWriteRepositoryAdapter(named);
    tx.executeWithoutResult(s -> {
      for (var kind : List.of(FinanceEvidence.Kind.CORRECTION, FinanceEvidence.Kind.READING_SOURCE))
        writer.store(
            FinanceEvidence.create(
                kind == FinanceEvidence.Kind.CORRECTION ? evidence : wrong,
                kind,
                "text/plain",
                "Synthetic correction evidence".getBytes(StandardCharsets.UTF_8),
                actor,
                AT));
    });
    return new Fixture(
        jdbc,
        tx,
        actor,
        evidence,
        wrong,
        new SourceCorrectionWriteRepositoryAdapter(named),
        new SourceCorrectionReadRepositoryAdapter(named));
  }

  private SourceCorrection correction(
      Fixture f, UUID id, UUID source, UUID evidence, Instant when) {
    return new SourceCorrection(
        id,
        "READING",
        source,
        "1",
        "2",
        evidence,
        "Observed value corrected with retained evidence",
        f.actor,
        when);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void immutableOriginRoundTripsAndRollsBackWithoutProducingAnInputChange() throws Exception {
    var f = fixture();
    // Origin metadata alone deliberately has no semantic authority over a live source.
    var c = correction(f, UUID.randomUUID(), UUID.randomUUID(), f.evidence, AT);
    f.tx.executeWithoutResult(s -> {
      f.write.insert(c);
      s.setRollbackOnly();
    });
    assertThat(f.read.find(c.id())).isEmpty();
    assertThat(f.read.origin("READING", c.sourceId(), "1", "2")).isEmpty();
    f.tx.executeWithoutResult(s -> f.write.insert(c));
    assertThat(f.read.find(c.id())).contains(c);
    assertThat(f.read.origin("READING", c.sourceId(), "1", "2")).contains(c);
    assertThat(f.read.origin("TARIFF", c.sourceId(), "1", "2")).isEmpty();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_reading", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isZero();
    for (String sql :
        List.of(
            "UPDATE finance_source_correction SET reason='rewritten'",
            "DELETE FROM finance_source_correction"))
      assertThatThrownBy(() -> f.jdbc.update(sql))
          .rootCause()
          .isInstanceOf(java.sql.SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23514");
    assertThat(f.read.find(c.id())).contains(c);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void missingWrongPurposeOrLaterEvidenceCannotBecomeCorrectionHistory() throws Exception {
    var f = fixture();
    for (UUID evidence : List.of(UUID.randomUUID(), f.wrongEvidence))
      assertThatIllegalArgumentException()
          .isThrownBy(() ->
              f.tx.executeWithoutResult(s ->
                  f.write.insert(
                      correction(f, UUID.randomUUID(), UUID.randomUUID(), evidence, AT))));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s ->
                f.write.insert(
                    correction(
                        f, UUID.randomUUID(), UUID.randomUUID(), f.evidence, AT.minusSeconds(1)))));
    assertThat(
            f.jdbc.queryForObject("SELECT count(*) FROM finance_source_correction", Integer.class))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void concurrentDuplicateOriginWaitsThenRejectsDifferentIdentityWithoutRewritingFirst()
      throws Exception {
    var f = fixture();
    UUID source = UUID.randomUUID();
    var first = correction(f, UUID.randomUUID(), source, f.evidence, AT);
    var duplicate = correction(f, UUID.randomUUID(), source, f.evidence, AT);
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var writer =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  f.write.insert(first);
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
        var other = pool.submit(() -> f.tx.executeWithoutResult(s -> f.write.insert(duplicate)));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(other).isNotDone();
        assertThat(f.read.origin("READING", source, "1", "2")).isEmpty();
        release.countDown();
        writer.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> other.get(10, TimeUnit.SECONDS))
            .hasCauseInstanceOf(DuplicateKeyException.class);
        assertThat(f.read.origin("READING", source, "1", "2")).contains(first);
        assertThat(f.read.find(duplicate.id())).isEmpty();
      } finally {
        release.countDown();
      }
    }
  }
}
