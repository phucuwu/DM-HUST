package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentActionWriteRepository;

@Repository
public class PaymentActionWriteRepositoryAdapter implements PaymentActionWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public PaymentActionWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public void lockParents(UUID actorAccountId, Set<UUID> studentAccountIds) {
    requireWriteTransaction();
    var students = Set.copyOf(studentAccountIds);
    var actor =
        jdbc.query(
            "SELECT id FROM user_account WHERE id=:id FOR KEY SHARE",
            new MapSqlParameterSource("id", Objects.requireNonNull(actorAccountId)),
            (rs, n) -> rs.getObject(1, UUID.class));
    if (actor.size() != 1) throw new IllegalStateException("Unknown posting actor account");
    if (students.isEmpty()) return;
    // PostgreSQL sorts uuid by its bytes; LockRows sits above the Sort, so rows lock in key order.
    List<UUID> locked =
        jdbc.query(
            "SELECT account_id FROM student WHERE account_id IN (:ids)"
                + " ORDER BY account_id FOR KEY SHARE",
            new MapSqlParameterSource("ids", students),
            (rs, n) -> rs.getObject(1, UUID.class));
    if (!Set.copyOf(locked).equals(students))
      throw new IllegalStateException("Posting student FK parent is missing");
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public Optional<LockedReceipt> lockReceipt(UUID receiptId) {
    requireWriteTransaction();
    var p = new MapSqlParameterSource("id", Objects.requireNonNull(receiptId));
    var receipt =
        jdbc.query(
            "SELECT student_account_id,amount_vnd FROM finance_payment_receipt WHERE id=:id"
                + " FOR UPDATE",
            p,
            (rs, n) ->
                new ReceiptRow(
                    rs.getObject("student_account_id", UUID.class),
                    rs.getBigDecimal("amount_vnd").toBigIntegerExact()));
    if (receipt.isEmpty()) return Optional.empty();
    return Optional.of(
        Objects.requireNonNull(
            jdbc.queryForObject(
                """
                SELECT count(*) AS actions,COALESCE(SUM(CASE kind WHEN 'CONFIRM' THEN amount_vnd
                  WHEN 'REVERSE' THEN -amount_vnd ELSE 0 END),0) AS net
                FROM finance_payment_posting_action WHERE receipt_id=:id
                """,
                p,
                (rs, n) ->
                    new LockedReceipt(
                        receiptId,
                        receipt.getFirst().student(),
                        receipt.getFirst().amount(),
                        rs.getLong("actions"),
                        rs.getBigDecimal("net").toBigIntegerExact()))));
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 AC-S2-F15-008-03 BR-S2-PAY-02
  @Override
  public void record(PostedAction action) {
    requireWriteTransaction();
    var c = action;
    jdbc.update(
        """
        INSERT INTO finance_payment_posting_action(id,receipt_id,kind,source_invoice_id,
          target_invoice_id,amount_vnd,corrects_action_id,expected_receipt_revision,actor_id,
          ledger_revision,posted_at)
        VALUES (:id,:receipt,:kind,:source,:target,:amount,:corrects,:revision,:actor,
          :ledgerRevision,:postedAt)
        """,
        new MapSqlParameterSource("id", c.actionId())
            .addValue("receipt", c.receiptId())
            .addValue("kind", c.kind().name())
            .addValue("source", c.sourceInvoiceId().orElse(null))
            .addValue("target", c.targetInvoiceId().orElse(null))
            .addValue("amount", new BigDecimal(c.amountVnd()))
            .addValue("corrects", c.correctsActionId().orElse(null))
            .addValue("revision", c.expectedReceiptRevision())
            .addValue("actor", c.actorAccountId())
            .addValue("ledgerRevision", action.ledgerRevision())
            .addValue("postedAt", Timestamp.from(action.postedAt())));
  }

  private record ReceiptRow(UUID student, BigInteger amount) {}

  private static void requireWriteTransaction() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Payment actions require the caller write transaction");
  }
}
