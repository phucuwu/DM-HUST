package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentHistoryReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Status;

@Repository
public class PaymentHistoryReadRepositoryAdapter implements PaymentHistoryReadRepository {
  private static final String OWN_INVOICE =
      """
      WITH owned AS (
        SELECT i.id FROM finance_invoice i
        JOIN finance_month_result m ON m.id=i.month_result_id
        WHERE i.id=:invoice AND m.student_account_id=:owner AND i.issued_ledger_revision<=:revision
      )
      """;

  private final NamedParameterJdbcOperations jdbc;

  public PaymentHistoryReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F16-001 AC-S2-F16-001-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-PAY-02
  // TRACE: US-S2-F16-001 AC-S2-F16-001-02 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-NOT-02
  @Override
  public History readOwn(UUID invoice, UUID owner, BalanceReference cut) {
    var parameters =
        new MapSqlParameterSource("invoice", invoice)
            .addValue("owner", owner)
            .addValue("revision", cut.ledgerRevision())
            .addValue("asOf", Timestamp.from(cut.asOf()));
    return new History(adjustments(parameters), postings(parameters), claims(parameters));
  }

  @Override
  public List<InvoiceEffect> findOwnedEffects(UUID actionId, UUID owner) {
    return jdbc.query(
        """
        SELECT l.invoice_id, l.kind
        FROM finance_payment_posting_action a
        JOIN finance_ledger_event l ON l.source_id=a.id
          AND l.ledger_revision=a.ledger_revision
        JOIN finance_invoice i ON i.id=l.invoice_id
        JOIN finance_month_result m ON m.id=i.month_result_id
        WHERE a.id=:action AND m.student_account_id=:owner
          AND l.kind IN ('RECEIPT','REVERSAL')
        ORDER BY l.invoice_id, l.kind
        """,
        new MapSqlParameterSource("action", actionId).addValue("owner", owner),
        (row, index) ->
            new InvoiceEffect(
                row.getObject("invoice_id", UUID.class),
                "REVERSAL".equals(row.getString("kind")) ? Effect.REVERSED : Effect.CREDITED));
  }

  @Override
  public Optional<UUID> findOwnedAdjustmentInvoice(UUID adjustmentId, UUID owner) {
    return jdbc
        .queryForList(
            """
            SELECT a.invoice_id FROM finance_adjustment a
            JOIN finance_invoice i ON i.id=a.invoice_id
            JOIN finance_month_result m ON m.id=i.month_result_id
            WHERE a.id=:adjustment AND m.student_account_id=:owner
            """,
            new MapSqlParameterSource("adjustment", adjustmentId).addValue("owner", owner),
            UUID.class)
        .stream()
        .findFirst();
  }

  private List<Adjustment> adjustments(MapSqlParameterSource scope) {
    return jdbc.query(
        OWN_INVOICE
            + """
            SELECT a.id,a.posted_at,a.amount,a.reason
            FROM finance_adjustment a JOIN owned o ON o.id=a.invoice_id
            WHERE a.ledger_revision<=:revision AND a.posted_at<=:asOf
            ORDER BY a.posted_at,a.id
            """,
        scope,
        (row, index) ->
            new Adjustment(
                row.getObject("id", UUID.class),
                row.getTimestamp("posted_at").toInstant(),
                row.getBigDecimal("amount").toBigIntegerExact(),
                row.getString("reason")));
  }

  private List<Posting> postings(MapSqlParameterSource scope) {
    // Both MOVE legs share the F16 action UUID. Verify both legs even if the other owner
    // is out of scope. Only the requested invoice's rows and same-owner predecessors leave SQL.
    // touched only narrows the search to indexed columns: it holds every action whose invoice_id
    // (target, else source) is the owned one, so actions also finds each action that corrects one.
    // The EXISTS in actions still decides which of them count.
    return jdbc
        .query(
            OWN_INVOICE
                + """
                , touched AS (
                  SELECT a.id FROM finance_payment_posting_action a
                  WHERE a.target_invoice_id=(SELECT id FROM owned)
                  UNION ALL
                  SELECT a.id FROM finance_payment_posting_action a
                  WHERE a.source_invoice_id=(SELECT id FROM owned)
                ), actions AS (
                  SELECT a.*, b.credited_amount_vnd AS credited,
                    p.invoice_id AS previous_invoice, p.ledger_revision AS previous_revision,
                    p.posted_at AS previous_at, p.actor_id AS previous_actor,
                    p.amount_vnd AS previous_amount, p.kind AS previous_kind
                  FROM finance_payment_posting_action a
                  LEFT JOIN finance_payment_posting_action p
                    ON p.id=a.corrects_action_id AND p.receipt_id=a.receipt_id
                  JOIN finance_bank_receipt b ON b.id=a.receipt_id
                  WHERE a.ledger_revision<=:revision AND a.posted_at<=:asOf
                    AND (a.id=ANY(ARRAY(SELECT id FROM touched))
                      OR a.corrects_action_id=ANY(ARRAY(SELECT id FROM touched)))
                    AND EXISTS (SELECT 1 FROM owned o WHERE o.id=a.invoice_id OR o.id=p.invoice_id)
                ), expected AS (
                  SELECT a.id AS action_id, a.invoice_id, 'RECEIPT' AS kind,
                    -a.amount_vnd AS signed_amount, a.actor_id, a.ledger_revision, a.posted_at
                  FROM actions a WHERE a.kind IN ('CONFIRM','MOVE')
                  UNION ALL
                  SELECT a.id, a.previous_invoice, 'REVERSAL',
                    a.amount_vnd, a.actor_id, a.ledger_revision, a.posted_at
                  FROM actions a WHERE a.kind IN ('REVERSE','MOVE')
                ), actual AS (
                  SELECT l.id,l.source_id,l.invoice_id,l.kind,l.signed_amount,
                    l.actor_id,l.ledger_revision,l.posted_at
                  FROM finance_ledger_event l
                  WHERE l.ledger_revision<=:revision AND l.posted_at<=:asOf
                    AND l.kind IN ('RECEIPT','REVERSAL')
                    AND (l.invoice_id=(SELECT id FROM owned)
                      OR l.source_id=ANY(ARRAY(SELECT id FROM actions)))
                ), broken AS (
                  SELECT EXISTS (
                    SELECT 1 FROM actual l FULL JOIN expected e
                      ON e.action_id=l.source_id AND e.invoice_id=l.invoice_id AND e.kind=l.kind
                        AND e.signed_amount=l.signed_amount AND e.actor_id=l.actor_id
                        AND e.ledger_revision=l.ledger_revision AND e.posted_at=l.posted_at
                    WHERE l.id IS NULL OR e.action_id IS NULL
                  ) OR EXISTS (
                    SELECT 1 FROM actions a WHERE a.amount_vnd<>a.credited
                      OR (a.kind IN ('REVERSE','MOVE') AND (
                        a.previous_kind NOT IN ('CONFIRM','MOVE') OR a.previous_kind IS NULL
                        OR a.previous_amount<>a.amount_vnd OR a.previous_revision>=a.ledger_revision
                        OR a.previous_at>a.posted_at
                        OR (a.kind='MOVE')=(a.previous_invoice=a.invoice_id)
                        OR NOT EXISTS (
                          SELECT 1 FROM finance_ledger_event previous
                          WHERE previous.source_id=a.corrects_action_id AND previous.kind='RECEIPT'
                            AND previous.invoice_id=a.previous_invoice
                            AND previous.signed_amount = -a.previous_amount
                            AND previous.actor_id=a.previous_actor
                            AND previous.ledger_revision=a.previous_revision
                            AND previous.posted_at=a.previous_at)))
                  ) AS invalid
                ), history AS (
                  SELECT l.id,l.posted_at,l.signed_amount,
                    CASE WHEN l.kind='REVERSAL' THEN 'REVERSAL'
                      WHEN a.kind='MOVE' OR reversal.id IS NOT NULL THEN 'CORRECTED_POSTING'
                      ELSE 'CONFIRM' END AS payment_kind,
                    CASE WHEN previous_result.student_account_id=:owner THEN previous.id END AS prior_id
                  FROM actual l JOIN owned o ON o.id=l.invoice_id
                  JOIN actions a ON a.id=l.source_id
                  LEFT JOIN LATERAL (
                    SELECT r.id,r.invoice_id FROM finance_payment_posting_action r
                    WHERE a.kind='CONFIRM' AND r.receipt_id=a.receipt_id AND r.kind='REVERSE'
                      AND r.ledger_revision<a.ledger_revision AND r.posted_at<=a.posted_at
                      AND EXISTS (
                        SELECT 1 FROM finance_receipt_exception_resolution rr
                        JOIN finance_receipt_exception x ON x.id=rr.exception_id
                        WHERE x.kind='REVERSED' AND x.receipt_id=a.receipt_id
                          AND rr.receipt_id=a.receipt_id AND rr.resolved_at=a.posted_at
                          AND rr.resolved_by=a.actor_id AND x.opened_at=r.posted_at
                      )
                    ORDER BY r.ledger_revision DESC LIMIT 1
                  ) reversal ON true
                  LEFT JOIN finance_invoice previous_invoice
                    ON previous_invoice.id=coalesce(a.previous_invoice,reversal.invoice_id)
                  LEFT JOIN finance_month_result previous_result
                    ON previous_result.id=previous_invoice.month_result_id
                  LEFT JOIN finance_ledger_event previous
                    ON previous.source_id=coalesce(a.corrects_action_id,reversal.id)
                      AND previous.invoice_id=previous_invoice.id
                      AND previous.kind=CASE WHEN reversal.id IS NOT NULL THEN 'REVERSAL' ELSE 'RECEIPT' END
                )
                SELECT b.invalid,h.* FROM broken b LEFT JOIN history h ON true
                ORDER BY h.posted_at,h.id
                """,
            scope,
            (row, index) -> {
              if (row.getBoolean("invalid")) {
                throw new IllegalStateException(
                    "Payment history does not reconcile at the balance cut");
              }
              UUID id = row.getObject("id", UUID.class);
              return id == null
                  ? null
                  : new Posting(
                      id,
                      row.getTimestamp("posted_at").toInstant(),
                      row.getString("payment_kind"),
                      row.getBigDecimal("signed_amount").toBigIntegerExact().negate(),
                      row.getObject("prior_id", UUID.class));
            })
        .stream()
        .filter(java.util.Objects::nonNull)
        .toList();
  }

  private List<Claim> claims(MapSqlParameterSource scope) {
    return jdbc.query(
        OWN_INVOICE
            + """
            SELECT c.id,c.invoice_id,c.prior_claim_id,c.reported_date,c.reported_amount_vnd,
              c.reported_reference,c.submitted_at,d.status,d.decided_at,d.permitted_reason
            FROM finance_payment_claim c JOIN owned o ON o.id=c.invoice_id
            LEFT JOIN finance_payment_claim_decision d
              ON d.claim_id=c.id AND d.decided_at<=:asOf
            WHERE c.submitted_at<=:asOf
            ORDER BY c.submitted_at,c.id
            """,
        scope,
        (row, index) -> {
          String status = row.getString("status");
          Timestamp decidedAt = row.getTimestamp("decided_at");
          return new Claim(
              row.getObject("id", UUID.class),
              row.getObject("invoice_id", UUID.class),
              row.getObject("prior_claim_id", UUID.class),
              row.getObject("reported_date", LocalDate.class),
              row.getBigDecimal("reported_amount_vnd").toBigIntegerExact(),
              row.getString("reported_reference"),
              row.getTimestamp("submitted_at").toInstant(),
              status == null ? Status.PENDING : Status.valueOf(status),
              decidedAt == null ? null : decidedAt.toInstant(),
              row.getString("permitted_reason"));
        });
  }
}
