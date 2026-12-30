package vn.edu.hust.dmhust.modules.finance.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Adds the immutable receipt history for a synthetic ledger leg in the caller's transaction. */
public final class VerifiedReceiptFixtures {
  private VerifiedReceiptFixtures() {}

  public static void retain(JdbcTemplate jdbc, UUID leg) {
    String kind =
        jdbc.queryForObject("SELECT kind FROM finance_ledger_event WHERE id=?", String.class, leg);
    if ("REVERSAL".equals(kind)) {
      int rows =
          jdbc.update(
              """
              INSERT INTO finance_payment_posting_action
              (id,receipt_id,claim_id,source_invoice_id,kind,amount_vnd,expected_receipt_revision,actor_id,ledger_revision,posted_at,corrects_action_id,reason)
              SELECT e.source_id,a.receipt_id,a.claim_id,e.invoice_id,'REVERSE',e.signed_amount,a.id::text,e.actor_id,
                     e.ledger_revision,e.posted_at,a.id,'Synthetic reversal'
              FROM finance_ledger_event e JOIN finance_payment_posting_action a ON a.invoice_id=e.invoice_id
              JOIN finance_active_receipt_posting active ON active.action_id=a.id
              WHERE e.id=? AND a.amount_vnd=e.signed_amount
              ORDER BY a.ledger_revision DESC LIMIT 1
              """,
              leg);
      if (rows != 1) throw new IllegalStateException("Missing matching confirmed fixture receipt");
      jdbc.update(
          "DELETE FROM finance_active_receipt_posting WHERE action_id=(SELECT a.corrects_action_id FROM finance_payment_posting_action a JOIN finance_ledger_event e ON e.source_id=a.id WHERE e.id=?)",
          leg);
      return;
    }
    if (!"RECEIPT".equals(kind)) throw new IllegalArgumentException("Expected receipt leg");
    UUID claim = UUID.randomUUID(), receipt = UUID.randomUUID(), account = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO finance_receiving_account(id,bank,account_number) VALUES (?,'MB',?)",
        account,
        account.toString());
    jdbc.update(
        "INSERT INTO finance_payment_claim_evidence(id,content_type,content) VALUES (?,'application/pdf',?)",
        claim,
        new byte[] {1});
    jdbc.update(
        """
        INSERT INTO finance_payment_claim(id,invoice_id,reported_date,reported_amount_vnd,reported_reference,submitted_at)
        SELECT ?,invoice_id,timezone('Asia/Ho_Chi_Minh',posted_at)::date,-signed_amount,'Synthetic transfer',posted_at
        FROM finance_ledger_event WHERE id=?
        """,
        claim,
        leg);
    jdbc.update(
        """
        INSERT INTO finance_bank_receipt(id,receiving_account_id,canonical_bank_id,received_date,received_at,credited_amount_vnd,bank_extract,verified_by,verified_at)
        SELECT ?,?,?,timezone('Asia/Ho_Chi_Minh',posted_at)::date,posted_at,-signed_amount,?,actor_id,posted_at
        FROM finance_ledger_event WHERE id=?
        """,
        receipt,
        account,
        receipt.toString(),
        new byte[] {2},
        leg);
    jdbc.update(
        """
        INSERT INTO finance_payment_receipt(id,student_account_id,amount_vnd,recorded_by,recorded_at)
        SELECT ?,m.student_account_id,-e.signed_amount,e.actor_id,e.posted_at
        FROM finance_ledger_event e JOIN finance_invoice i ON i.id=e.invoice_id
        JOIN finance_month_result m ON m.id=i.month_result_id WHERE e.id=?
        """,
        receipt,
        leg);
    jdbc.update(
        """
        INSERT INTO finance_payment_posting_action(id,receipt_id,claim_id,target_invoice_id,kind,amount_vnd,expected_receipt_revision,actor_id,ledger_revision,posted_at)
        SELECT source_id,?,?,invoice_id,'CONFIRM',-signed_amount,'UNPOSTED_V1',actor_id,ledger_revision,posted_at
        FROM finance_ledger_event WHERE id=?
        """,
        receipt,
        claim,
        leg);
    jdbc.update(
        "INSERT INTO finance_payment_claim_decision(claim_id,status,decided_by,decided_at) SELECT ?,'CONFIRMED',actor_id,posted_at FROM finance_ledger_event WHERE id=?",
        claim,
        leg);
    jdbc.update(
        "INSERT INTO finance_active_receipt_posting(receipt_id,action_id) SELECT ?,source_id FROM finance_ledger_event WHERE id=?",
        receipt,
        leg);
  }
}
