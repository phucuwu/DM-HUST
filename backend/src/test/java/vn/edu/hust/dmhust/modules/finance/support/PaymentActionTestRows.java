package vn.edu.hust.dmhust.modules.finance.support;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import vn.edu.hust.dmhust.modules.finance.contract.PostingResult;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand;

/**
 * Test-only F16 rows for fixtures that post synthetic receipts straight to the ledger. Since P-6
 * (record 31) the posted balance reconciles every RECEIPT/REVERSAL row with an F16 posting action,
 * so a fixture that wants a consistent receipt records the action that F16 would have recorded.
 * Tests of the reconciliation itself leave rows unmirrored on purpose.
 */
public final class PaymentActionTestRows {
  /** Large enough that a fixture receipt never limits the confirmations recorded against it. */
  private static final BigDecimal FIXTURE_RECEIPT_AMOUNT = new BigDecimal("1000000000000000000");

  private PaymentActionTestRows() {}

  /**
   * Records the action of a command posted through {@code ReceiptPosting.apply} with a simulated
   * F16 lock, creating the receipt row on first use. Call it in the posting transaction.
   */
  public static void record(JdbcOperations jdbc, ReceiptPostingCommand c, PostingResult result) {
    var invoice = c.targetInvoiceId().or(c::sourceInvoiceId).orElseThrow();
    jdbc.update(
        """
        INSERT INTO finance_payment_receipt(id,student_account_id,amount_vnd,recorded_by,recorded_at)
        SELECT ?,m.student_account_id,?,?,? FROM finance_invoice i
        JOIN finance_month_result m ON m.id=i.month_result_id WHERE i.id=?
        ON CONFLICT (id) DO NOTHING
        """,
        c.receiptId(),
        FIXTURE_RECEIPT_AMOUNT,
        c.actor().accountId(),
        Timestamp.from(result.postedAt()),
        invoice);
    jdbc.update(
        """
        INSERT INTO finance_payment_posting_action(id,receipt_id,kind,source_invoice_id,
          target_invoice_id,amount_vnd,corrects_action_id,expected_receipt_revision,actor_id,
          ledger_revision,posted_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)
        """,
        c.actionId(),
        c.receiptId(),
        c.action().name(),
        c.sourceInvoiceId().orElse(null),
        c.targetInvoiceId().orElse(null),
        new BigDecimal(c.amountVnd()),
        c.correctsActionId().orElse(null),
        c.expectedReceiptRevision(),
        c.actor().accountId(),
        result.ledgerRevision(),
        Timestamp.from(result.postedAt()));
  }

  /**
   * Gives every synthetic RECEIPT row without an action a CONFIRM of its own receipt, and every
   * synthetic REVERSAL row without an action a REVERSE of the earliest earlier CONFIRM on its
   * invoice. A REVERSAL with no earlier CONFIRM on its invoice stays unmirrored (INCONSISTENT).
   * Rows of real MOVE actions (both kinds under one source) are left alone. Only rows of {@code
   * invoiceId}; call it in the posting transaction, under that invoice's lock. Returns the rows
   * added.
   */
  public static int mirrorLedger(JdbcOperations jdbc, UUID invoiceId) {
    int receipts =
        jdbc.update(
            """
            INSERT INTO finance_payment_receipt(id,student_account_id,amount_vnd,recorded_by,recorded_at)
            SELECT e.source_id,m.student_account_id,?,e.actor_id,e.posted_at
            FROM finance_ledger_event e JOIN finance_invoice i ON i.id=e.invoice_id
            JOIN finance_month_result m ON m.id=i.month_result_id
            WHERE e.kind='RECEIPT' AND e.invoice_id=?
              AND NOT EXISTS(SELECT 1 FROM finance_payment_posting_action a WHERE a.id=e.source_id)
              AND NOT EXISTS(SELECT 1 FROM finance_ledger_event o
                WHERE o.source_id=e.source_id AND o.kind='REVERSAL')
            ON CONFLICT (id) DO NOTHING
            """,
            FIXTURE_RECEIPT_AMOUNT,
            invoiceId);
    int confirms =
        jdbc.update(
            """
            INSERT INTO finance_payment_posting_action(id,receipt_id,kind,source_invoice_id,
              target_invoice_id,amount_vnd,corrects_action_id,expected_receipt_revision,actor_id,
              ledger_revision,posted_at)
            SELECT e.source_id,e.source_id,'CONFIRM',NULL,e.invoice_id,-e.signed_amount,NULL,
              'fixture',e.actor_id,e.ledger_revision,e.posted_at
            FROM finance_ledger_event e
            WHERE e.kind='RECEIPT' AND e.invoice_id=?
              AND NOT EXISTS(SELECT 1 FROM finance_payment_posting_action a WHERE a.id=e.source_id)
              AND EXISTS(SELECT 1 FROM finance_payment_receipt r WHERE r.id=e.source_id)
              AND NOT EXISTS(SELECT 1 FROM finance_ledger_event o
                WHERE o.source_id=e.source_id AND o.kind='REVERSAL')
            """,
            invoiceId);
    int reversals =
        jdbc.update(
            """
            INSERT INTO finance_payment_posting_action(id,receipt_id,kind,source_invoice_id,
              target_invoice_id,amount_vnd,corrects_action_id,expected_receipt_revision,actor_id,
              ledger_revision,posted_at)
            SELECT DISTINCT ON (e.source_id) e.source_id,c.receipt_id,'REVERSE',e.invoice_id,NULL,
              e.signed_amount,c.id,'fixture',e.actor_id,e.ledger_revision,e.posted_at
            FROM finance_ledger_event e JOIN finance_payment_posting_action c
              ON c.kind='CONFIRM' AND c.target_invoice_id=e.invoice_id
                AND c.ledger_revision<=e.ledger_revision
            WHERE e.kind='REVERSAL' AND e.invoice_id=?
              AND NOT EXISTS(SELECT 1 FROM finance_payment_posting_action a WHERE a.id=e.source_id)
              AND NOT EXISTS(SELECT 1 FROM finance_ledger_event o
                WHERE o.source_id=e.source_id AND o.kind='RECEIPT')
            ORDER BY e.source_id,c.ledger_revision,c.id
            """,
            invoiceId);
    return receipts + confirms + reversals;
  }
}
