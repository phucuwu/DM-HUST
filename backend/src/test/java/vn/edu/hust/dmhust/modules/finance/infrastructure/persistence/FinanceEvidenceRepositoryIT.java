package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * Repository/transaction proof with synthetic actor, not an authenticated HTTP/evidence-access
 * claim.
 */
class FinanceEvidenceRepositoryIT {
  private record Fixture(
      UUID actor,
      TransactionTemplate tx,
      EvidenceReadRepositoryAdapter read,
      EvidenceWriteRepositoryAdapter write) {}

  private Fixture fixture() throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    UUID actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    return new Fixture(
        actor,
        new TransactionTemplate(new DataSourceTransactionManager(ds)),
        new EvidenceReadRepositoryAdapter(named),
        new EvidenceWriteRepositoryAdapter(named));
  }

  private FinanceEvidence evidence(Fixture f, UUID id, String body) {
    return FinanceEvidence.create(
        id,
        FinanceEvidence.Kind.READING_SOURCE,
        "text/csv",
        body.getBytes(StandardCharsets.UTF_8),
        f.actor,
        Instant.parse("2026-01-01T00:00:00Z"));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void storesPrivateSourceAndExactDigestAndDoesNotOverwriteExistingEvidence() throws Exception {
    var f = fixture();
    UUID id = UUID.randomUUID();
    var input = evidence(f, id, "abc");
    f.tx.executeWithoutResult(status -> f.write.store(input));
    var metadata = f.read.find(id).orElseThrow();
    assertThat(metadata.sizeBytes()).isEqualTo(3);
    assertThat(metadata.sha256())
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    assertThat(metadata.actorId()).isEqualTo(f.actor);
    assertThat(metadata.createdAt()).isEqualTo(input.createdAt());
    byte[] result = f.read.content(id).orElseThrow();
    assertThat(result).isEqualTo(input.content());
    result[0] = 'z';
    assertThat(f.read.content(id).orElseThrow()).isEqualTo(input.content());
    assertThatThrownBy(
            () -> f.tx.executeWithoutResult(status -> f.write.store(evidence(f, id, "different"))))
        .isInstanceOf(DuplicateKeyException.class);
    assertThat(f.read.content(id).orElseThrow()).isEqualTo(input.content());
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void failureRollsBackTheWholeSourceAndMissingTransactionDoesNotWrite() throws Exception {
    var f = fixture();
    UUID id = UUID.randomUUID();
    assertThatIllegalStateException().isThrownBy(() -> f.write.store(evidence(f, id, "abc")));
    assertThat(f.read.find(id)).isEmpty();
    assertThatThrownBy(() ->
            f.tx.executeWithoutResult(status -> {
              f.write.store(evidence(f, id, "abc"));
              throw new IllegalStateException("Injected failure");
            }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(f.read.find(id)).isEmpty();
    assertThat(f.read.content(id)).isEmpty();
  }
}
