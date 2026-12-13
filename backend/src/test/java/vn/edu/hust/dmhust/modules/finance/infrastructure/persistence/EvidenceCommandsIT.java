package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.evidence.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.support.*;

class EvidenceCommandsIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

  private record Fixture(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      UUID actor,
      ManageEvidenceHandler manage,
      ReadEvidenceHandler read) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    UUID actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','synthetic',now(),now())",
        actor,
        actor + "@example.invalid");
    return new Fixture(
        jdbc,
        new TransactionTemplate(manager),
        actor,
        new ManageEvidenceHandler(
            manager,
            Clock.fixed(AT, ZoneOffset.UTC),
            new RequestWriteRepositoryAdapter(named, JsonMapper.builder().build()),
            new EvidenceWriteRepositoryAdapter(named),
            JsonMapper.builder().build()),
        new ReadEvidenceHandler(new EvidenceReadRepositoryAdapter(named)));
  }

  private EvidenceRow store(Fixture f, UUID request, FinanceEvidence.Kind kind, String text) {
    return f.manage.store(
        f.actor,
        request,
        kind,
        "text/plain",
        new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void requestAndEvidenceRollBackTogetherThenReplayOriginalAndRejectChangedPurposeOrBytes()
      throws Exception {
    var f = fixture();
    UUID request = UUID.randomUUID();
    assertThatThrownBy(() -> store(f, request, FinanceEvidence.Kind.CORRECTION, "Original"))
        .isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
    f.tx.executeWithoutResult(s -> {
      var staged = store(f, request, FinanceEvidence.Kind.CORRECTION, "Original");
      assertThat(f.read.content(staged.id()).orElseThrow().content())
          .containsExactly("Original".getBytes(StandardCharsets.UTF_8));
      s.setRollbackOnly();
    });
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_evidence", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isZero();
    var saved = f.tx.execute(s -> store(f, request, FinanceEvidence.Kind.CORRECTION, "Original"));
    assertThat(
            f.tx.<EvidenceRow>execute(
                s -> store(f, request, FinanceEvidence.Kind.CORRECTION, "Original")))
        .isEqualTo(saved);
    f.jdbc.update("UPDATE finance_evidence SET retention_held=true WHERE id=?", saved.id());
    assertThat(
            f.tx.<EvidenceRow>execute(
                s -> store(f, request, FinanceEvidence.Kind.CORRECTION, "Original")))
        .isEqualTo(saved);
    assertThat(saved.retentionHeld()).isFalse();
    for (var kind : List.of(FinanceEvidence.Kind.ROLLOVER, FinanceEvidence.Kind.REPLACEMENT))
      assertThatIllegalArgumentException()
          .isThrownBy(() -> f.tx.execute(s -> store(f, request, kind, "Original")));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> f.tx.execute(s -> store(f, request, FinanceEvidence.Kind.CORRECTION, "Changed")));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_evidence", Integer.class))
        .isOne();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
        .isOne();
    assertThat(f.read.content(saved.id()).orElseThrow().content())
        .containsExactly("Original".getBytes(StandardCharsets.UTF_8));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void concurrentLostResponseRetryWaitsForCommitAndReturnsOneEvidenceIdentity() throws Exception {
    var f = fixture();
    UUID request = UUID.randomUUID();
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.execute(s -> {
                  var result =
                      store(f, request, FinanceEvidence.Kind.CORRECTION, "Concurrent evidence");
                  held.countDown();
                  try {
                    if (!release.await(15, TimeUnit.SECONDS))
                      throw new IllegalStateException("Release timed out");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                  return result;
                }));
        assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
        var second =
            pool.submit(() ->
                f.tx.execute(s ->
                    store(f, request, FinanceEvidence.Kind.CORRECTION, "Concurrent evidence")));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(second).isNotDone();
        assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_evidence", Integer.class))
            .isZero();
        release.countDown();
        assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(first.get(10, TimeUnit.SECONDS));
        assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_evidence", Integer.class))
            .isOne();
        assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_request", Integer.class))
            .isOne();
      } finally {
        release.countDown();
      }
    }
  }
}
