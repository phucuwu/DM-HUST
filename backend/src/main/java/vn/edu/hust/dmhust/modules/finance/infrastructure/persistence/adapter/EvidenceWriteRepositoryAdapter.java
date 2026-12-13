package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.EvidenceWriteRepository;

@Repository
public class EvidenceWriteRepositoryAdapter implements EvidenceWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public EvidenceWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  @Override
  public void store(FinanceEvidence evidence) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Evidence write requires a read-write caller transaction");
    var p =
        new MapSqlParameterSource()
            .addValue("id", evidence.id())
            .addValue("kind", evidence.kind().name())
            .addValue("content", evidence.content())
            .addValue("sha", evidence.sha256())
            .addValue("size", evidence.sizeBytes())
            .addValue("media", evidence.mediaType())
            .addValue("actor", evidence.actorId())
            .addValue("at", Timestamp.from(evidence.createdAt()));
    jdbc.update(
        "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (:id,:kind,:content,:sha,:size,:media,:actor,:at,false)",
        p);
  }
}
