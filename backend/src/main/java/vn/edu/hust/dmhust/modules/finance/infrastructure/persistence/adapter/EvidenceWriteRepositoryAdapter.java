package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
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
    jdbc.getJdbcOperations()
        .update(
            "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,?,?,?,?,?,?,?,false)",
            ps -> {
              ps.setObject(1, evidence.id());
              ps.setString(2, evidence.kind().name());
              ps.setBinaryStream(3, evidence.openContent(), evidence.sizeBytes());
              ps.setString(4, evidence.sha256());
              ps.setInt(5, evidence.sizeBytes());
              ps.setString(6, evidence.mediaType());
              ps.setObject(7, evidence.actorId());
              ps.setTimestamp(8, Timestamp.from(evidence.createdAt()));
            });
  }
}
