package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PostingCorrectionWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Action;

@Repository
public class PostingCorrectionWriteRepositoryAdapter implements PostingCorrectionWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public PostingCorrectionWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F16-005 AC-S2-F16-005-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04
  @Override
  public Optional<Action> findAction(UUID postingId) {
    // Confirm publishes the F16 action id. MOVE returns the F15 ledger ids; only its
    // destination RECEIPT is a correctable posting. Do not resolve ambiguous identifiers.
    var actions =
        jdbc.query(
            """
            SELECT a.* FROM finance_payment_posting_action a
            JOIN finance_bank_receipt b ON b.id=a.receipt_id AND b.credited_amount_vnd=a.amount_vnd
            JOIN finance_ledger_event e ON e.source_id=a.id AND e.kind='RECEIPT'
              AND e.invoice_id=a.invoice_id AND e.signed_amount = -a.amount_vnd
              AND e.actor_id=a.actor_id AND e.ledger_revision=a.ledger_revision AND e.posted_at=a.posted_at
            WHERE a.kind IN ('CONFIRM','MOVE')
              AND a.id IN (:id,(SELECT source_id FROM finance_ledger_event WHERE id=:id AND kind='RECEIPT'))
            """,
            Map.of("id", postingId),
            (row, index) ->
                new Action(
                    row.getObject("id", UUID.class),
                    row.getObject("receipt_id", UUID.class),
                    row.getObject("claim_id", UUID.class),
                    row.getObject("invoice_id", UUID.class),
                    row.getBigDecimal("amount_vnd").toBigIntegerExact(),
                    row.getObject("actor_id", UUID.class),
                    row.getLong("ledger_revision"),
                    row.getTimestamp("posted_at").toInstant()));
    return actions.size() == 1 ? Optional.of(actions.getFirst()) : Optional.empty();
  }

  // TRACE: US-S2-F16-005 AC-S2-F16-005-01 AC-S2-F16-005-02 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04
  @Override
  public boolean lockActive(Action source) {
    requireWrite();
    // The bank receipt survives a reversal. Read its mutable pointer in a fresh statement
    // after the row lock wait, otherwise READ COMMITTED can retain the pre-wait snapshot.
    var ids =
        jdbc.queryForList(
            "SELECT id FROM finance_bank_receipt WHERE id=:receipt FOR UPDATE",
            Map.of("receipt", source.receiptId()),
            UUID.class);
    if (ids.isEmpty()) return false;
    // Every action of the receipt is inserted under this lock.
    jdbc.queryForList(
        "SELECT id FROM finance_payment_receipt WHERE id=:receipt FOR UPDATE",
        Map.of("receipt", source.receiptId()),
        UUID.class);
    var active =
        jdbc.queryForList(
            "SELECT action_id FROM finance_active_receipt_posting WHERE receipt_id=:receipt FOR UPDATE",
            Map.of("receipt", source.receiptId()),
            UUID.class);
    return !active.isEmpty() && active.getFirst().equals(source.id());
  }

  // TRACE: US-S2-F16-005 AC-S2-F16-005-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04
  // TRACE: US-S2-F16-005 AC-S2-F16-005-02 AC-S2-F16-005-03 BR-S2-PAY-01
  @Override
  public void appendCorrection(Action source, Action correction, String reason, UUID exceptionId) {
    requireWrite();
    boolean move = exceptionId == null;
    if (!source.receiptId().equals(correction.receiptId())
        || !source.amount().equals(correction.amount())
        || move == source.invoiceId().equals(correction.invoiceId())
        || (!move && !source.claimId().equals(correction.claimId()))) {
      throw new IllegalStateException("Correction does not match the original receipt");
    }
    var parameters =
        new MapSqlParameterSource("id", correction.id())
            .addValue("receipt", source.receiptId())
            .addValue("original", source.id())
            .addValue("source", source.invoiceId())
            .addValue("invoice", correction.invoiceId())
            .addValue("target", move ? correction.invoiceId() : null, Types.OTHER)
            .addValue("receiptRevision", source.id().toString())
            .addValue("claim", correction.claimId())
            .addValue("amount", new BigDecimal(correction.amount()))
            .addValue("actor", correction.actor())
            .addValue("revision", correction.ledgerRevision())
            .addValue("at", Timestamp.from(correction.postedAt()))
            .addValue("kind", move ? "MOVE" : "REVERSE")
            .addValue("reason", reason);
    // F15 publishes both legs with the same source id. Check their signs, invoices,
    // revision and actor before advancing the active posting in this transaction.
    int inserted =
        jdbc.update(
            """
            INSERT INTO finance_payment_posting_action(id, receipt_id, claim_id, source_invoice_id,
              target_invoice_id, kind, amount_vnd, expected_receipt_revision, actor_id,
              ledger_revision, posted_at, corrects_action_id, reason)
            SELECT :id, :receipt, :claim, :source, :target, :kind, :amount, :receiptRevision, :actor,
              :revision, :at, :original, :reason
            WHERE EXISTS (
              SELECT 1 FROM finance_ledger_event e
              WHERE e.source_id=:id AND e.kind='REVERSAL' AND e.invoice_id=:source
                AND e.signed_amount=:amount AND e.actor_id=:actor
                AND e.ledger_revision=:revision AND e.posted_at=:at)
            AND (:kind='MOVE') = EXISTS (
              SELECT 1 FROM finance_ledger_event e WHERE e.source_id=:id AND e.kind='RECEIPT')
            AND (:kind='REVERSE' OR EXISTS (
              SELECT 1 FROM finance_ledger_event e
              WHERE e.source_id=:id AND e.kind='RECEIPT' AND e.invoice_id=:invoice
                AND e.signed_amount = -:amount AND e.actor_id=:actor
                AND e.ledger_revision=:revision AND e.posted_at=:at))
            """,
            parameters);
    if (inserted != 1) throw new IllegalStateException("Correction does not match the ledger");
    int changed =
        jdbc.update(
            move
                ? "UPDATE finance_active_receipt_posting SET action_id=:id WHERE receipt_id=:receipt AND action_id=:original"
                : "DELETE FROM finance_active_receipt_posting WHERE receipt_id=:receipt AND action_id=:original",
            parameters);
    if (changed != 1) throw new IllegalStateException("The source posting is no longer active");
    if (!move) retainReversal(parameters.addValue("exception", exceptionId));
  }

  // TRACE: US-S2-F16-005 AC-S2-F16-005-03 BR-S2-PAY-01
  private void retainReversal(MapSqlParameterSource parameters) {
    int opened =
        jdbc.update(
            """
            INSERT INTO finance_receipt_exception(id, kind, reason, receipt_id, receiving_account_id,
              canonical_bank_id, received_date, received_at, credited_currency, credited_amount,
              bank_extract, opened_by, opened_at)
            SELECT :exception, 'REVERSED', :reason, id, receiving_account_id, canonical_bank_id,
              received_date, received_at, 'VND', credited_amount_vnd, bank_extract, :actor, :at
            FROM finance_bank_receipt WHERE id=:receipt
            """,
            parameters);
    if (opened != 1) throw new IllegalStateException("Missing verified receipt for reversal");
  }

  private static void requireWrite() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
      throw new IllegalStateException("Posting correction requires a caller write transaction");
    }
  }
}
