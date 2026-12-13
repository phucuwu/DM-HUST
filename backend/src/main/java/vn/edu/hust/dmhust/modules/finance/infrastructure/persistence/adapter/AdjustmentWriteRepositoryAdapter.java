package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.Objects;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.AdjustmentWriteRepository;

@Repository
public class AdjustmentWriteRepositoryAdapter implements AdjustmentWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public AdjustmentWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 BR-RT-03
  @Override
  public void insert(ChargeAdjustment adjustment, BigInteger expectedPostedCharges) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Adjustment requires the caller write transaction");
    var a = Objects.requireNonNull(adjustment);
    a.validateCharges(expectedPostedCharges);
    var p =
        new MapSqlParameterSource("id", a.id())
            .addValue("invoice", a.invoiceId())
            .addValue("amount", new BigDecimal(a.amount()))
            .addValue("reason", a.reason())
            .addValue("actor", a.actorId())
            .addValue("at", Timestamp.from(a.postedAt()))
            .addValue("month", a.serviceMonth())
            .addValue("correction", a.sourceCorrectionId())
            .addValue("revision", a.ledgerRevision())
            .addValue("expected", new BigDecimal(expectedPostedCharges));
    int changed =
        jdbc.update(
            """
                INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision)
                SELECT :id,:invoice,:amount,:reason,:actor,:at,:month,:correction,:revision
                FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id
                JOIN finance_source_correction c ON c.id=:correction
                JOIN finance_evidence e ON e.id=c.evidence_reference
                JOIN finance_ledger_event l ON l.kind='ADJUSTMENT' AND l.source_id=:id
            WHERE i.id=:invoice AND m.billing_month=:month AND i.original_total>0
              AND EXISTS(SELECT 1 FROM finance_ledger_event original WHERE original.kind='ORIGINAL'
                AND original.invoice_id=i.id AND original.source_id=i.id AND original.signed_amount=i.original_total
                AND original.ledger_revision=i.issued_ledger_revision AND original.posted_at>=i.issued_at AND original.posted_at<=:at)
                  AND l.invoice_id=i.id AND l.signed_amount=:amount AND l.actor_id=:actor
                  AND l.ledger_revision=:revision AND l.posted_at=:at
                  AND c.recorded_at<=:at AND e.kind='CORRECTION' AND e.created_at<=c.recorded_at
                  AND i.original_total+COALESCE((SELECT sum(a.amount) FROM finance_adjustment a WHERE a.invoice_id=i.id),0)=:expected
            """,
            p);
    if (changed != 1)
      throw new IllegalArgumentException(
          "Unmatched adjustment origin, posting, period or current charges");
  }
}
