package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentClaimReviewReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Evidence;

@Repository
public class PaymentClaimReviewReadRepositoryAdapter implements PaymentClaimReviewReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public PaymentClaimReviewReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-05 BR-S2-PAY-02
  @Override
  public QueuePage pending(int page, int size, Sort sort) {
    if (page < 0 || size < 1 || size > 100) {
      throw new IllegalArgumentException("Invalid payment claim review page");
    }
    // PostgreSQL orders uuid by unsigned bytes. Only these fixed fragments enter the SQL.
    String order =
        switch (sort) {
          case SUBMITTED_AT_ASC -> "q.submitted_at ASC, q.id ASC";
          case SUBMITTED_AT_DESC -> "q.submitted_at DESC, q.id ASC";
          case ID_ASC -> "q.id ASC";
          case ID_DESC -> "q.id DESC";
        };
    return jdbc.query(
        """
        WITH pending AS (
          SELECT c.id,c.invoice_id,c.prior_claim_id,m.student_account_id,c.submitted_at,
                 c.reported_date,c.reported_amount_vnd,c.reported_reference
          FROM finance_payment_claim c
          JOIN finance_invoice i ON i.id=c.invoice_id
          JOIN finance_month_result m ON m.id=i.month_result_id
          JOIN finance_publication_fence f ON f.id=1
            AND i.issued_ledger_revision <= f.ledger_revision
          WHERE NOT EXISTS (SELECT 1 FROM finance_payment_claim_decision d WHERE d.claim_id=c.id)
        )
        SELECT counts.total,q.* FROM (SELECT count(*) AS total FROM pending) counts
        LEFT JOIN LATERAL (
          SELECT q.* FROM pending q ORDER BY __ORDER__ LIMIT :limit OFFSET :offset
        ) q ON TRUE
        ORDER BY __ORDER__
        """
            .replace("__ORDER__", order),
        new MapSqlParameterSource("limit", size).addValue("offset", (long) page * size),
        (ResultSetExtractor<QueuePage>)
            rs -> {
              if (!rs.next()) throw new IllegalStateException("Missing payment claim count");
              long total = rs.getLong("total");
              var items = new ArrayList<QueueItem>();
              do {
                UUID id = rs.getObject("id", UUID.class);
                if (id != null) {
                  items.add(
                      new QueueItem(
                          id,
                          rs.getObject("invoice_id", UUID.class),
                          rs.getObject("prior_claim_id", UUID.class),
                          rs.getObject("student_account_id", UUID.class),
                          rs.getTimestamp("submitted_at").toInstant(),
                          rs.getObject("reported_date", LocalDate.class),
                          rs.getBigDecimal("reported_amount_vnd").toBigIntegerExact(),
                          rs.getString("reported_reference")));
                }
              } while (rs.next());
              int totalPages = Math.toIntExact(Math.ceilDiv(total, size));
              return new QueuePage(items, page, size, total, totalPages);
            });
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-05 BR-S2-PAY-02
  @Override
  public Optional<Evidence> findSubmittedEvidence(UUID claimId) {
    return jdbc
        .query(
            """
            SELECT e.content_type,e.content
            FROM finance_payment_claim c
            JOIN finance_payment_claim_evidence e ON e.id=c.id
            JOIN finance_invoice i ON i.id=c.invoice_id
            JOIN finance_publication_fence f ON f.id=1
              AND i.issued_ledger_revision <= f.ledger_revision
            WHERE c.id=:id
            """,
            new MapSqlParameterSource("id", claimId),
            (rs, row) -> new Evidence(rs.getString("content_type"), rs.getBytes("content")))
        .stream()
        .findFirst();
  }
}
