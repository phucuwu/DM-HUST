package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.support.SharedPostgres;

class EvidenceHistorySchemaIT {
  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  @Tag("AC-S2-F15-002-08")
  void upgradeClosesRewriteAndDeleteGapWithoutChangingRetainedFactsOrRetentionFlag()
      throws Exception {
    String url = SharedPostgres.freshDatabase();
    FinanceSchemaFixtureSupport.migrate(url, "db/changelog/db.changelog-master.xml");
    for (var name : FinanceSchemaFixtureSupport.FILES) {
      if (name.equals("016-finance-evidence-history.xml")) break;
      FinanceSchemaFixtureSupport.migrate(url, "db/changelog/finance/" + name);
    }
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID actor = UUID.randomUUID(), id = UUID.randomUUID(), otherActor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','synthetic',now(),now())",
        actor,
        actor + "@example.invalid");
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','synthetic',now(),now())",
        otherActor,
        otherActor + "@example.invalid");
    var evidence =
        FinanceEvidence.create(
            id,
            FinanceEvidence.Kind.CORRECTION,
            "text/plain",
            "Original evidence".getBytes(StandardCharsets.UTF_8),
            actor,
            Instant.parse("2026-12-01T00:00:00Z"));
    var write = new EvidenceWriteRepositoryAdapter(named);
    var read = new EvidenceReadRepositoryAdapter(named);
    tx.executeWithoutResult(s -> write.store(evidence));
    var original = read.find(id).orElseThrow();
    // Actual counterexample under the old schema: content and claimed digest can both be rewritten.
    tx.executeWithoutResult(s -> {
      assertThat(
              jdbc.update(
                  "UPDATE finance_evidence SET content=decode('78','hex'),size_bytes=1,sha256=repeat('0',64) WHERE id=?",
                  id))
          .isOne();
      assertThat(read.content(id).orElseThrow()).containsExactly((byte) 'x');
      s.setRollbackOnly();
    });
    assertThat(read.find(id)).contains(original);
    assertThat(read.content(id).orElseThrow()).containsExactly(evidence.content());
    FinanceSchemaFixtureSupport.migrate(
        url, "db/changelog/finance/016-finance-evidence-history.xml");
    for (String sql :
        java.util.List.of(
            "UPDATE finance_evidence SET content=decode('78','hex'),size_bytes=1,sha256=repeat('0',64)",
            "UPDATE finance_evidence SET kind='ROLLOVER'",
            "UPDATE finance_evidence SET media_type='text/csv'",
            "UPDATE finance_evidence SET actor_id='" + otherActor + "'",
            "UPDATE finance_evidence SET created_at=created_at+interval '1 second'",
            "UPDATE finance_evidence SET id='" + UUID.randomUUID() + "'",
            "DELETE FROM finance_evidence")) {
      assertThatThrownBy(() -> jdbc.update(sql))
          .rootCause()
          .isInstanceOf(java.sql.SQLException.class)
          .extracting("SQLState")
          .isEqualTo("23514");
    }
    jdbc.update("UPDATE finance_evidence SET retention_held=true WHERE id=?", id);
    assertThat(read.find(id).orElseThrow().retentionHeld()).isTrue();
    assertThat(read.content(id).orElseThrow()).containsExactly(evidence.content());
    jdbc.update("UPDATE finance_evidence SET retention_held=false WHERE id=?", id);
    assertThat(read.find(id)).contains(original);
  }
}
