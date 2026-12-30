package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository;

@Repository
public class PaymentClaimWriteRepositoryAdapter implements PaymentClaimWriteRepository {
  private static final String INVOICE_OWNER =
      """
      FROM finance_invoice i
      JOIN finance_month_result m ON m.id=i.month_result_id
      JOIN finance_publication_fence f ON f.id=1
        AND i.issued_ledger_revision <= f.ledger_revision
      """;
  private static final String CLAIM_OWNER =
      INVOICE_OWNER + " JOIN finance_payment_claim c ON c.invoice_id=i.id ";
  private static final String CLAIM_PROJECTION =
      """
      SELECT c.id,c.invoice_id,c.prior_claim_id,c.reported_date,c.reported_amount_vnd,
             c.reported_reference,c.submitted_at,d.status,d.decided_at,d.permitted_reason
      """;
  private static final String DECISION =
      " LEFT JOIN finance_payment_claim_decision d ON d.claim_id=c.id ";
  private static final RowMapper<Claim> CLAIM_MAPPER = (rs, row) -> claim(rs);
  private final NamedParameterJdbcOperations jdbc;

  public PaymentClaimWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<ClaimLocation> locateClaim(UUID claimId) {
    return jdbc
        .query(
            "SELECT m.student_account_id,c.invoice_id " + CLAIM_OWNER + " WHERE c.id=:id",
            new MapSqlParameterSource("id", claimId),
            (rs, row) ->
                new ClaimLocation(
                    rs.getObject("student_account_id", UUID.class),
                    rs.getObject("invoice_id", UUID.class)))
        .stream()
        .findFirst();
  }

  @Override
  public boolean ownsInvoice(UUID invoiceId, UUID ownerId) {
    return exists(
        "SELECT i.id " + INVOICE_OWNER + " WHERE i.id=:id AND m.student_account_id=:owner",
        scope(invoiceId, ownerId));
  }

  @Override
  public boolean ownsClaim(UUID claimId, UUID ownerId) {
    return exists(
        "SELECT c.id " + CLAIM_OWNER + " WHERE c.id=:id AND m.student_account_id=:owner",
        scope(claimId, ownerId));
  }

  @Override
  public boolean lockOwnedInvoice(UUID invoiceId, UUID ownerId) {
    requireWrite();
    return exists(
        "SELECT i.id "
            + INVOICE_OWNER
            + " WHERE i.id=:id AND m.student_account_id=:owner FOR UPDATE OF i",
        scope(invoiceId, ownerId));
  }

  @Override
  public Optional<Claim> lockOwnedClaim(UUID claimId, UUID ownerId) {
    requireWrite();
    var scope = scope(claimId, ownerId);
    if (!exists(
        "SELECT c.id "
            + CLAIM_OWNER
            + " WHERE c.id=:id AND m.student_account_id=:owner FOR UPDATE OF c",
        scope)) {
      return Optional.empty();
    }
    // Read the decision in a fresh READ COMMITTED statement after any claim lock wait.
    return jdbc
        .query(
            CLAIM_PROJECTION
                + CLAIM_OWNER
                + DECISION
                + " WHERE c.id=:id AND m.student_account_id=:owner",
            scope,
            CLAIM_MAPPER)
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-06 BR-S2-PAY-02 BR-AUTH-03 BR-AUTH-04
  @Override
  public Optional<ReviewClaim> lockClaimForReview(UUID claimId) {
    requireWrite();
    var parameters = new MapSqlParameterSource("id", claimId);
    if (!exists("SELECT c.id " + CLAIM_OWNER + " WHERE c.id=:id FOR UPDATE OF c", parameters)) {
      return Optional.empty();
    }
    // Under READ COMMITTED this fresh statement observes a decision committed while waiting.
    return jdbc
        .query(
            CLAIM_PROJECTION
                + ", m.student_account_id "
                + CLAIM_OWNER
                + DECISION
                + " WHERE c.id=:id",
            parameters,
            (rs, row) -> new ReviewClaim(claim(rs), rs.getObject("student_account_id", UUID.class)))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F16-003 AC-S2-F16-003-01 BR-S2-PAY-02
  @Override
  public Optional<Claim> findExactSubmission(Submission submission, Evidence evidence) {
    requireWrite();
    return jdbc
        .query(
            CLAIM_PROJECTION
                + " FROM finance_payment_claim c "
                + DECISION
                + """
                JOIN finance_payment_claim_evidence e ON e.id=c.id
                WHERE c.invoice_id=:invoice
                  AND c.prior_claim_id IS NOT DISTINCT FROM CAST(:prior AS uuid)
                  AND c.reported_date=:reportedDate
                  AND c.reported_amount_vnd=:amount
                  AND c.reported_reference=:reference
                  AND e.content=:content
                ORDER BY c.submitted_at,c.id
                LIMIT 1
                """,
            submissionParams(submission).addValue("content", evidence.content()),
            CLAIM_MAPPER)
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F16-003 AC-S2-F16-003-01 AC-S2-F16-003-02 AC-S2-F16-003-04 BR-S2-PAY-01
  // BR-S2-PAY-02
  @Override
  public Claim insert(UUID id, Submission submission, Evidence evidence, Instant submittedAt) {
    requireWrite();
    jdbc.update(
        "INSERT INTO finance_payment_claim_evidence(id,content_type,content) VALUES (:id,:type,:content)",
        new MapSqlParameterSource("id", id)
            .addValue("type", evidence.contentType())
            .addValue("content", evidence.content()));
    jdbc.update(
        """
        INSERT INTO finance_payment_claim(
          id,invoice_id,prior_claim_id,reported_date,reported_amount_vnd,reported_reference,submitted_at)
        VALUES (:id,:invoice,:prior,:reportedDate,:amount,:reference,:at)
        """,
        submissionParams(submission)
            .addValue("id", id)
            .addValue("at", Timestamp.from(submittedAt)));
    return new Claim(
        id,
        submission.invoiceId(),
        submission.priorClaimId(),
        submission.reportedDate(),
        submission.reportedAmountVnd(),
        submission.reportedReference(),
        submittedAt,
        Status.PENDING,
        null,
        null);
  }

  // TRACE: US-S2-F16-003 AC-S2-F16-003-03 BR-AUTH-03 BR-AUTH-04 BR-S2-PAY-02
  @Override
  public Claim withdraw(Claim pending, UUID ownerId, Instant decisionAt) {
    return decide(pending, ownerId, decisionAt, Status.WITHDRAWN, null);
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-06 BR-S2-PAY-02 BR-AUTH-03 BR-AUTH-04
  @Override
  public Claim reject(Claim pending, UUID financeActor, Instant decisionAt, String reason) {
    return decide(pending, financeActor, decisionAt, Status.REJECTED, reason);
  }

  private Claim decide(
      Claim pending, UUID actor, Instant decisionAt, Status status, String reason) {
    requireWrite();
    if (pending.status() != Status.PENDING || decisionAt.isBefore(pending.submittedAt())) {
      throw new IllegalStateException("Invalid payment claim decision");
    }
    jdbc.update(
        """
        INSERT INTO finance_payment_claim_decision(claim_id,status,decided_at,decided_by,permitted_reason)
        VALUES (:id,:status,:at,:actor,:reason)
        """,
        new MapSqlParameterSource("id", pending.id())
            .addValue("at", Timestamp.from(decisionAt))
            .addValue("actor", actor)
            .addValue("status", status.name())
            .addValue("reason", reason));
    return new Claim(
        pending.id(),
        pending.invoiceId(),
        pending.priorClaimId(),
        pending.reportedDate(),
        pending.reportedAmountVnd(),
        pending.reportedReference(),
        pending.submittedAt(),
        status,
        decisionAt,
        reason);
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  @Override
  public Claim confirm(Claim pending, UUID actor, Instant decisionAt) {
    return decide(pending, actor, decisionAt, Status.CONFIRMED, null);
  }

  // TRACE: US-S2-F16-001 AC-S2-F16-001-02 BR-AUTH-03 BR-AUTH-04 BR-AUTH-195 BR-S2-NOT-02
  @Override
  public Optional<Evidence> findOwnedEvidence(UUID claimId, UUID ownerId) {
    return jdbc
        .query(
            "SELECT e.content_type,e.content "
                + CLAIM_OWNER
                + " JOIN finance_payment_claim_evidence e ON e.id=c.id"
                + " WHERE c.id=:id AND m.student_account_id=:owner",
            scope(claimId, ownerId),
            (rs, row) -> new Evidence(rs.getString("content_type"), rs.getBytes("content")))
        .stream()
        .findFirst();
  }

  private boolean exists(String sql, MapSqlParameterSource params) {
    return !jdbc.queryForList(sql, params, UUID.class).isEmpty();
  }

  private static MapSqlParameterSource scope(UUID id, UUID ownerId) {
    return new MapSqlParameterSource("id", id).addValue("owner", ownerId);
  }

  private static MapSqlParameterSource submissionParams(Submission submission) {
    return new MapSqlParameterSource("invoice", submission.invoiceId())
        .addValue("prior", submission.priorClaimId())
        .addValue("reportedDate", submission.reportedDate())
        .addValue("amount", new BigDecimal(submission.reportedAmountVnd()))
        .addValue("reference", submission.reportedReference());
  }

  private static Claim claim(ResultSet rs) throws SQLException {
    String status = rs.getString("status");
    Timestamp decisionAt = rs.getTimestamp("decided_at");
    return new Claim(
        rs.getObject("id", UUID.class),
        rs.getObject("invoice_id", UUID.class),
        rs.getObject("prior_claim_id", UUID.class),
        rs.getObject("reported_date", LocalDate.class),
        rs.getBigDecimal("reported_amount_vnd").toBigIntegerExact(),
        rs.getString("reported_reference"),
        rs.getTimestamp("submitted_at").toInstant(),
        status == null ? Status.PENDING : Status.valueOf(status),
        decisionAt == null ? null : decisionAt.toInstant(),
        rs.getString("permitted_reason"));
  }

  private static void requireWrite() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
      throw new IllegalStateException("Payment claim command requires a caller write transaction");
    }
  }
}
