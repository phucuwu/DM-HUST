package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingBatchWriteRepository;

@Repository
public class BillingBatchWriteRepositoryAdapter implements BillingBatchWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public BillingBatchWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-02 AC-S2-F15-006-05
  @Override
  public void save(Batch batch) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Prepared batch requires the preparer's write transaction");
    var request = batch.request();
    jdbc.update(
        """
        INSERT INTO finance_billing_batch(id,billing_month,batch_revision,prepared_by,prepared_at,
          request_actor,request_operation,request_resource,request_id,selected_count)
        VALUES(:id,:month,:revision,:by,:at,:actor,:operation,:resource,:request,:count)
        """,
        new MapSqlParameterSource("id", batch.id())
            .addValue("month", batch.billingMonth())
            .addValue("revision", batch.revision())
            .addValue("by", batch.preparedBy())
            .addValue("at", Timestamp.from(batch.preparedAt()))
            .addValue("actor", request.actor())
            .addValue("operation", request.operation())
            .addValue("resource", request.resourceKey())
            .addValue("request", request.requestId())
            .addValue("count", batch.cases().size()));
    var rows =
        batch.cases().stream()
            .map(c ->
                new MapSqlParameterSource("batch", batch.id())
                    .addValue("student", c.studentAccountId())
                    .addValue("result", c.resultId())
                    .addValue("revision", c.resultRevision())
                    .addValue("revisionId", c.resultRevisionId())
                    .addValue("state", c.stateAtPrepare())
                    .addValue("preserved", c.preservedCompleted()))
            .toArray(MapSqlParameterSource[]::new);
    int[] inserted =
        jdbc.batchUpdate(
            """
            INSERT INTO finance_billing_batch_case(batch_id,student_account_id,result_id,
              result_revision,result_revision_id,state_at_prepare,preserved_completed)
            VALUES(:batch,:student,:result,:revision,:revisionId,:state,:preserved)
            """,
            rows);
    for (int count : inserted)
      if (count != 1 && count != java.sql.Statement.SUCCESS_NO_INFO)
        throw new IllegalStateException("Prepared batch case was not retained");
  }
}
