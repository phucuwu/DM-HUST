package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

/**
 * Owned immutable invoice/ledger basis, totals and page are all read in one PostgreSQL snapshot.
 */
final class PostedBalanceSql {
  private PostedBalanceSql() {}

  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  // TRACE: US-S2-F16-006 AC-S2-F16-006-01 BR-S2-PAY-02
  // P-6 (record 29, record 31): RECEIPT/REVERSAL rows and F16's posting actions reconcile both
  // ways,
  // like adjustments: a ledger row without its action, or an action inside the cut without its
  // ledger row, makes the invoice row INCONSISTENT.
  static String basis() {
    return template()
        .replace("/*HEAD_CHECK*/", "")
        .replace("/*PAGE*/", "")
        .replace("/*ROWS*/", "/*SCOPE*/");
  }

  /**
   * The same basis, calculated only for the invoices of one page.
   *
   * <p>{@code page_scope} counts, and {@code page_ids} picks from, exactly the invoices {@code
   * base} would hold for the whole scope. An invoice is in the cut from its ORIGINAL posting, or
   * from its issue time when that posting is missing. The two times are normally equal, so the
   * issue time decides, corrected by the invoices whose two times fall on different sides of {@code
   * asOf}. Those come from the ledger itself: nothing here relies on posting times following
   * revisions.
   *
   * <p>{@code integrity} still covers the whole scope, but reads it only when the highest issued
   * revision, one index lookup, is beyond the head. {@code totals} covers the page only, so do not
   * read it. {@code ANY(ARRAY(...))} keeps the primary-key lookup in a generic plan too, where
   * PostgreSQL does not know the page size.
   */
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  static String pageBasis(String order) {
    String inCut =
        """
        FROM finance_invoice i
          WHERE i.issued_ledger_revision<=:revision AND /*SCOPE*/
            AND (i.issued_at<=:asOf OR i.id=ANY(ARRAY(SELECT id FROM posted_before_issue)))
            AND i.id<>ALL(ARRAY(SELECT id FROM posted_after_issue))
        """;
    String page =
        """
        , posted_before_issue AS (
          SELECT i.id FROM finance_ledger_event e JOIN finance_invoice i
            ON i.id=e.invoice_id AND i.issued_ledger_revision=e.ledger_revision
          WHERE e.kind='ORIGINAL' AND e.posted_at<=:asOf AND i.issued_at>:asOf
        ), posted_after_issue AS (
          SELECT i.id FROM finance_ledger_event e JOIN finance_invoice i
            ON i.id=e.invoice_id AND i.issued_ledger_revision=e.ledger_revision
          WHERE e.kind='ORIGINAL' AND e.posted_at>:asOf AND i.issued_at<=:asOf
            AND NOT EXISTS(SELECT 1 FROM finance_ledger_event o WHERE o.invoice_id=i.id
              AND o.kind='ORIGINAL' AND o.ledger_revision=i.issued_ledger_revision AND o.posted_at<=:asOf)
        ), page_scope AS (
          SELECT COUNT(*) AS invoice_count /*IN_CUT*/
        ), page_ids AS (
          SELECT i.id /*IN_CUT*/ ORDER BY /*ORDER*/ LIMIT :limit OFFSET :offset
        )
        """
            .replace("/*IN_CUT*/", inCut)
            .replace("/*ORDER*/", order);
    String headCheck =
        """
        AND (SELECT MAX(issued_ledger_revision) FROM finance_invoice)
              >(SELECT committed_revision FROM head)\
        """;
    return template()
        .replace("/*HEAD_CHECK*/", " " + headCheck)
        .replace("/*PAGE*/", page)
        .replace("/*ROWS*/", "i.id=ANY(ARRAY(SELECT id FROM page_ids))");
  }

  /**
   * {@code HEAD_CHECK}: extra condition of the integrity check; {@code PAGE}: extra CTEs; {@code
   * ROWS}: the invoices whose balances are calculated; {@code SCOPE}: the caller's filter.
   */
  private static String template() {
    return """
    WITH head AS (
      SELECT ledger_revision AS committed_revision FROM finance_publication_fence WHERE id=1
    ), integrity AS (
      SELECT EXISTS(SELECT 1 FROM finance_invoice i
        JOIN finance_month_result m ON m.id=i.month_result_id CROSS JOIN head h
        WHERE i.issued_ledger_revision>h.committed_revision AND i.issued_at<=:asOf AND /*SCOPE*//*HEAD_CHECK*/) AS broken
    )/*PAGE*/, base AS (
      SELECT i.id,i.reference AS invoice_reference,m.student_account_id,m.billing_month,
             i.due_date,i.original_total,i.issued_ledger_revision
      FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id
      WHERE i.issued_ledger_revision<=:revision AND /*ROWS*/ AND (
        EXISTS(SELECT 1 FROM finance_ledger_event e WHERE e.invoice_id=i.id AND e.kind='ORIGINAL'
          AND e.ledger_revision=i.issued_ledger_revision AND e.posted_at<=:asOf)
        OR (NOT EXISTS(SELECT 1 FROM finance_ledger_event e WHERE e.invoice_id=i.id AND e.kind='ORIGINAL'
              AND e.ledger_revision=i.issued_ledger_revision) AND i.issued_at<=:asOf))
    ), lines AS (
      SELECT l.invoice_id,COUNT(*) AS line_count,SUM(l.rounded_amount) AS line_amount
      FROM finance_invoice_line l JOIN base b ON b.id=l.invoice_id GROUP BY l.invoice_id
    ), unposted_adjustments AS (
      SELECT a.invoice_id,COUNT(*) AS adjustment_unposted
      FROM finance_adjustment a JOIN base b ON b.id=a.invoice_id
      WHERE a.ledger_revision<=:revision AND a.posted_at<=:asOf AND NOT EXISTS(
        SELECT 1 FROM finance_ledger_event ae WHERE ae.invoice_id=a.invoice_id AND ae.kind='ADJUSTMENT'
          AND ae.source_id=a.id AND ae.signed_amount=a.amount AND ae.actor_id=a.actor
          AND ae.ledger_revision=a.ledger_revision AND ae.posted_at=a.posted_at)
      GROUP BY a.invoice_id
    ), sums AS (
      SELECT b.id,b.invoice_reference,b.student_account_id,b.billing_month,b.due_date,b.original_total,
        COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind='ORIGINAL'),0) AS original_postings,
        COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind='ADJUSTMENT'),0) AS net_adjustments,
        -COALESCE(SUM(e.signed_amount) FILTER(WHERE e.kind IN('RECEIPT','REVERSAL')),0) AS net_receipts,
        COUNT(e.id) FILTER(WHERE e.kind='ORIGINAL') AS original_count,
        COUNT(e.id) FILTER(WHERE e.kind='ORIGINAL' AND
          (e.source_id<>b.id OR e.ledger_revision<>b.issued_ledger_revision)) AS original_bad,
        COUNT(e.id) FILTER(WHERE e.kind='ADJUSTMENT' AND (
          a.id IS NULL OR a.invoice_id<>b.id OR a.amount<>e.signed_amount
          OR a.ledger_revision<>e.ledger_revision OR a.posted_at<>e.posted_at
          OR a.actor<>e.actor_id)) AS adjustment_bad,
        COALESCE(MAX(u.adjustment_unposted),0) AS adjustment_unposted,
        COUNT(e.id) FILTER(WHERE e.kind IN('RECEIPT','REVERSAL') AND NOT EXISTS(
          SELECT 1 FROM finance_payment_posting_action pa WHERE pa.id=e.source_id
            AND pa.ledger_revision=e.ledger_revision AND pa.posted_at=e.posted_at
            AND pa.actor_id=e.actor_id AND (
              (e.kind='RECEIPT' AND pa.target_invoice_id=b.id AND pa.amount_vnd=-e.signed_amount)
              OR (e.kind='REVERSAL' AND pa.source_invoice_id=b.id AND pa.amount_vnd=e.signed_amount)))) AS receipt_bad,
        (SELECT COUNT(*) FROM finance_payment_posting_action pa WHERE pa.target_invoice_id=b.id
          AND pa.ledger_revision<=:revision AND pa.posted_at<=:asOf AND NOT EXISTS(
            SELECT 1 FROM finance_ledger_event pe WHERE pe.invoice_id=b.id AND pe.kind='RECEIPT'
              AND pe.source_id=pa.id AND pe.signed_amount=-pa.amount_vnd AND pe.actor_id=pa.actor_id
              AND pe.ledger_revision=pa.ledger_revision AND pe.posted_at=pa.posted_at))
        +(SELECT COUNT(*) FROM finance_payment_posting_action pa WHERE pa.source_invoice_id=b.id
          AND pa.ledger_revision<=:revision AND pa.posted_at<=:asOf AND NOT EXISTS(
            SELECT 1 FROM finance_ledger_event pe WHERE pe.invoice_id=b.id AND pe.kind='REVERSAL'
              AND pe.source_id=pa.id AND pe.signed_amount=pa.amount_vnd AND pe.actor_id=pa.actor_id
              AND pe.ledger_revision=pa.ledger_revision AND pe.posted_at=pa.posted_at)) AS receipt_unposted,
        COALESCE(MAX(l.line_count),0) AS line_count,COALESCE(MAX(l.line_amount),0) AS line_amount
      FROM base b LEFT JOIN finance_ledger_event e ON e.invoice_id=b.id
        AND e.ledger_revision<=:revision AND e.posted_at<=:asOf
      LEFT JOIN finance_adjustment a ON e.kind='ADJUSTMENT' AND a.id=e.source_id
      LEFT JOIN lines l ON l.invoice_id=b.id
      LEFT JOIN unposted_adjustments u ON u.invoice_id=b.id
      GROUP BY b.id,b.invoice_reference,b.student_account_id,b.billing_month,b.due_date,b.original_total,b.issued_ledger_revision
    ), checks AS (
      SELECT *,original_count=0 OR line_count=0 AS row_missing,
        original_count>1 OR original_bad>0 OR adjustment_bad>0 OR adjustment_unposted>0
        OR receipt_bad>0 OR receipt_unposted>0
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

  static String rowsQuery() {
    return basis() + ROWS;
  }

  /**
   * The rows after the cursor, calculated only for the invoices of this page.
   *
   * <p>Only for a filter whose whole set is complete at this cut. Every invoice then has its
   * ORIGINAL posting in the cut, and its ledger sum is outstanding minus credit, so {@code
   * page_ids} can pick the page from the ledger alone. It reads the invoices in key order and stops
   * at the limit. {@code base} to {@code calculated} still check every picked invoice in full.
   * {@code ANY(ARRAY(...))} is there for the same reason as in {@link #pageBasis}.
   */
  // TRACE: US-S2-F15-008 AC-S2-F15-008-05
  static String reportRowsQuery() {
    String page =
        """
        , page_ids AS (
          SELECT k.id FROM (
            SELECT m.billing_month,m.student_account_id,i.id,i.issued_ledger_revision
            FROM finance_invoice i JOIN finance_month_result m ON m.id=i.month_result_id
            WHERE i.issued_ledger_revision<=:revision AND /*SCOPE*/
            ORDER BY m.billing_month,m.student_account_id,i.id
          ) k CROSS JOIN LATERAL (
            SELECT SUM(e.signed_amount) AS balance,
              BOOL_OR(e.kind='ORIGINAL' AND e.ledger_revision=k.issued_ledger_revision) AS in_cut
            FROM finance_ledger_event e
            WHERE e.invoice_id=k.id AND e.ledger_revision<=:revision AND e.posted_at<=:asOf
          ) c
          WHERE /*AFTER*/ AND c.in_cut AND (:status='ALL' OR (:status='OUTSTANDING' AND c.balance>0)
            OR (:status='SETTLED' AND c.balance=0) OR (:status='CREDIT' AND c.balance<0))
          ORDER BY k.billing_month,k.student_account_id,k.id LIMIT :limit
        )
        """;
    return template()
            .replace("/*HEAD_CHECK*/", "")
            .replace("/*PAGE*/", page)
            .replace("/*ROWS*/", "i.id=ANY(ARRAY(SELECT id FROM page_ids))")
        + ROWS;
  }

  private static final String ROWS =
      """
      , page AS (
        SELECT * FROM filtered WHERE /*AFTER*/
        ORDER BY billing_month,student_account_id,id LIMIT :limit
      )
      SELECT h.committed_revision,p.*
      FROM head h LEFT JOIN page p ON TRUE
      ORDER BY p.billing_month,p.student_account_id,p.id
      """;
}
