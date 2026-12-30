package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

/**
 * Owned immutable invoice/ledger basis, totals and page are all read in one PostgreSQL snapshot.
 */
final class PostedBalanceSql {
  private PostedBalanceSql() {}

  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  // TRACE: US-S2-F16-006 AC-S2-F16-006-01 BR-S2-PAY-02
  static String basis() {
    return """
    WITH head AS (
      SELECT ledger_revision AS committed_revision FROM finance_publication_fence WHERE id=1
    ), integrity AS (
      SELECT EXISTS(SELECT 1 FROM finance_invoice i
        JOIN finance_month_result m ON m.id=i.month_result_id CROSS JOIN head h
        WHERE i.issued_ledger_revision>h.committed_revision AND i.issued_at<=:asOf AND /*SCOPE*/) AS broken
    ), base AS (
      SELECT i.id,i.reference AS invoice_reference,m.student_account_id,m.billing_month,
             i.due_date,i.original_total,i.issued_ledger_revision
      FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id
      WHERE i.issued_ledger_revision<=:revision AND /*SCOPE*/ AND (
        EXISTS(SELECT 1 FROM finance_ledger_event e WHERE e.invoice_id=i.id AND e.kind='ORIGINAL'
          AND e.ledger_revision=i.issued_ledger_revision AND e.posted_at<=:asOf)
        OR (NOT EXISTS(SELECT 1 FROM finance_ledger_event e WHERE e.invoice_id=i.id AND e.kind='ORIGINAL'
              AND e.ledger_revision=i.issued_ledger_revision) AND i.issued_at<=:asOf))
    ), lines AS (
      SELECT l.invoice_id,COUNT(*) AS line_count,SUM(l.rounded_amount) AS line_amount
      FROM finance_invoice_line l JOIN base b ON b.id=l.invoice_id GROUP BY l.invoice_id
    ), expected_effects AS (
      SELECT a.id AS action_id,a.invoice_id,'RECEIPT' AS kind,-a.amount_vnd AS amount,
             a.actor_id,a.ledger_revision,a.posted_at
      FROM finance_payment_posting_action a JOIN base b ON b.id=a.invoice_id
      WHERE a.kind IN ('CONFIRM','MOVE') AND a.ledger_revision<=:revision AND a.posted_at<=:asOf
      UNION ALL
      SELECT a.id,p.invoice_id,'REVERSAL',a.amount_vnd,a.actor_id,a.ledger_revision,a.posted_at
      FROM finance_payment_posting_action a
      JOIN finance_payment_posting_action p ON p.id=a.corrects_action_id AND p.receipt_id=a.receipt_id
      JOIN base b ON b.id=p.invoice_id
      WHERE a.kind IN ('REVERSE','MOVE') AND a.ledger_revision<=:revision AND a.posted_at<=:asOf
    ), actual_effects AS (
      SELECT e.source_id AS action_id,e.invoice_id,e.kind,e.signed_amount AS amount,
             e.actor_id,e.ledger_revision,e.posted_at
      FROM finance_ledger_event e JOIN base b ON b.id=e.invoice_id
      WHERE e.kind IN ('RECEIPT','REVERSAL') AND e.ledger_revision<=:revision AND e.posted_at<=:asOf
    ), inconsistent_effects AS (
      (SELECT * FROM actual_effects EXCEPT ALL SELECT * FROM expected_effects)
      UNION ALL
      (SELECT * FROM expected_effects EXCEPT ALL SELECT * FROM actual_effects)
    ), sums AS (
      SELECT b.id,b.invoice_reference,b.student_account_id,b.billing_month,b.due_date,b.original_total,
        COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind='ORIGINAL'),0) AS original_postings,
        COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind='ADJUSTMENT'),0) AS net_adjustments,
        -COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind IN('RECEIPT','REVERSAL')),0) AS net_receipts,
        COUNT(e.id) FILTER(WHERE e.kind='ORIGINAL') AS original_count,
        COUNT(e.id) FILTER(WHERE e.kind='ORIGINAL' AND
          (e.source_id<>b.id OR e.ledger_revision<>b.issued_ledger_revision)) AS original_bad,
        COUNT(e.id) FILTER(WHERE e.kind='ADJUSTMENT' AND NOT EXISTS(
          SELECT 1 FROM finance_adjustment a WHERE a.id=e.source_id AND a.invoice_id=b.id
            AND a.amount=e.signed_amount AND a.ledger_revision=e.ledger_revision
            AND a.posted_at=e.posted_at AND a.actor=e.actor_id)) AS adjustment_bad,
        (SELECT COUNT(*) FROM finance_adjustment a WHERE a.invoice_id=b.id
          AND a.ledger_revision<=:revision AND a.posted_at<=:asOf AND NOT EXISTS(
            SELECT 1 FROM finance_ledger_event ae WHERE ae.invoice_id=b.id AND ae.kind='ADJUSTMENT'
              AND ae.source_id=a.id AND ae.signed_amount=a.amount AND ae.actor_id=a.actor
              AND ae.ledger_revision=a.ledger_revision AND ae.posted_at=a.posted_at)) AS adjustment_unposted,
        COALESCE(MAX(l.line_count),0) AS line_count,COALESCE(MAX(l.line_amount),0) AS line_amount
      FROM base b LEFT JOIN finance_ledger_event e ON e.invoice_id=b.id
        AND e.ledger_revision<=:revision AND e.posted_at<=:asOf
      LEFT JOIN lines l ON l.invoice_id=b.id
      GROUP BY b.id,b.invoice_reference,b.student_account_id,b.billing_month,b.due_date,b.original_total,b.issued_ledger_revision
    ), checks AS (
      SELECT *,original_count=0 OR line_count=0 AS row_missing,
        original_count>1 OR original_bad>0 OR adjustment_bad>0 OR adjustment_unposted>0
        OR EXISTS(SELECT 1 FROM inconsistent_effects mismatch WHERE mismatch.invoice_id=sums.id)
        OR (original_count>0 AND original_postings<>original_total)
        OR (line_count>0 AND line_amount<>original_total)
        OR original_postings+net_adjustments<0 OR net_receipts<0 AS row_inconsistent,
        original_postings+net_adjustments AS charges
      FROM sums
    ), calculated AS (
      SELECT *,NOT row_missing AND NOT row_inconsistent AS row_complete,
        GREATEST(charges-net_receipts,0) AS outstanding,GREATEST(net_receipts-charges,0) AS credit
      FROM checks
    ), filtered AS (
      SELECT * FROM calculated WHERE NOT row_complete OR :status='ALL'
        OR (:status='OUTSTANDING' AND outstanding>0)
        OR (:status='SETTLED' AND outstanding=0 AND credit=0)
        OR (:status='CREDIT' AND credit>0)
    ), totals AS (
      SELECT COUNT(*) AS invoice_count,
        COALESCE(SUM(original_total),0) AS total_original,
        COALESCE(SUM(net_adjustments),0) AS total_adjustments,COALESCE(SUM(charges),0) AS total_charges,
        COALESCE(SUM(net_receipts),0) AS total_receipts,COALESCE(SUM(outstanding),0) AS total_outstanding,
        COALESCE(SUM(credit),0) AS total_credit,
        COALESCE(SUM(outstanding) FILTER(WHERE row_complete),0) AS known_outstanding,
        COALESCE(SUM(credit) FILTER(WHERE row_complete),0) AS known_credit,
        COALESCE(BOOL_AND(row_complete),TRUE) AND NOT (SELECT broken FROM integrity) AS producer_complete,
        COALESCE(BOOL_OR(row_missing),FALSE) AS totals_missing,
        COALESCE(BOOL_OR(row_inconsistent),FALSE) OR (SELECT broken FROM integrity) AS totals_inconsistent
      FROM filtered
    )
    """;
  }

  static String query() {
    return basis()
        + """
        , page AS (
          SELECT * FROM filtered WHERE /*AFTER*/
          ORDER BY billing_month,student_account_id,id LIMIT :limit
        )
        SELECT h.committed_revision,t.*,/*CURSOR*/ AS cursor_valid,p.*
        FROM head h CROSS JOIN totals t LEFT JOIN page p ON TRUE
        ORDER BY p.billing_month,p.student_account_id,p.id
        """;
  }
}
