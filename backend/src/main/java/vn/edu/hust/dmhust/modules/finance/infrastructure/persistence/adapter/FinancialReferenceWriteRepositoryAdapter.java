package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.FinancialReferenceWriteRepository;

@Repository
public class FinancialReferenceWriteRepositoryAdapter implements FinancialReferenceWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public FinancialReferenceWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public void insert(FinancialReadReference r) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Reference insertion requires caller write transaction");
    jdbc.update(
        "INSERT INTO finance_financial_reference(id,as_of,ledger_revision,authorized_context_hash,created_at,retained_by_source) VALUES (:id,:asOf,:cut,:scope,:created,:source)",
        new MapSqlParameterSource("id", r.id())
            .addValue("asOf", Timestamp.from(r.asOf()))
            .addValue("cut", r.ledgerRevision())
            .addValue("scope", r.authorizedContextHash())
            .addValue("created", Timestamp.from(r.createdAt()))
            .addValue("source", r.retainedBySource()));
  }
}
