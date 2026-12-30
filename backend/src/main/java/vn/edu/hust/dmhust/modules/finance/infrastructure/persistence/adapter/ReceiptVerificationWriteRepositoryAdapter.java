package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

@Repository
public class ReceiptVerificationWriteRepositoryAdapter
    implements ReceiptVerificationWriteRepository {
  private static final ZoneId BUSINESS_ZONE = BusinessCalendar.defaultZone();
  private final NamedParameterJdbcOperations jdbc;
  private final Runnable lockRotation;

  public ReceiptVerificationWriteRepositoryAdapter(
      NamedParameterJdbcOperations jdbc, ReceivingInstructionWriteRepository instructions) {
    this.jdbc = jdbc;
    lockRotation = () -> instructions.lockRotation();
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-01 BR-S2-PAY-01 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  @Override
  public boolean matchesEffectiveDestination(Proof proof) {
    requireWrite();
    if (proof.accountId() == null || proof.receivedDate() == null) return false;
    var instant = proof.receivedAt();
    if (instant != null
        && !LocalDate.ofInstant(instant, BUSINESS_ZONE).equals(proof.receivedDate())) return false;
    lockRotation.run();
    if (instant != null) {
      return Boolean.TRUE.equals(
          jdbc.queryForObject(
              """
              SELECT coalesce((SELECT account_id = :account
                FROM finance_receiving_instruction_version
                WHERE effective_from <= :instant ORDER BY effective_from DESC LIMIT 1), false)
              """,
              Map.of("account", proof.accountId(), "instant", timestamp(instant)),
              Boolean.class));
    }
    var start = proof.receivedDate().atStartOfDay(BUSINESS_ZONE).toInstant();
    var end = proof.receivedDate().plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant();
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            """
            SELECT coalesce((SELECT account_id = :account
              FROM finance_receiving_instruction_version
              WHERE effective_from <= :start ORDER BY effective_from DESC LIMIT 1), false)
              AND NOT EXISTS (SELECT 1 FROM finance_receiving_instruction_version
                WHERE effective_from > :start AND effective_from < :end)
            """,
            Map.of("account", proof.accountId(), "start", timestamp(start), "end", timestamp(end)),
            Boolean.class));
  }

  @Override
  public boolean receivingAccountExists(UUID accountId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM finance_receiving_account WHERE id = :account)",
            Map.of("account", accountId),
            Boolean.class));
  }

  @Override
  public Optional<Observation> findOpenObservation(UUID id) {
    return jdbc
        .query(
            """
            SELECT x.* FROM finance_receipt_exception x
            WHERE x.id = :id AND NOT EXISTS (
              SELECT 1 FROM finance_receipt_exception_resolution resolved WHERE resolved.exception_id = x.id)
            """,
            Map.of("id", id),
            (row, index) ->
                new Observation(
                    row.getObject("id", UUID.class),
                    instant(row, "opened_at"),
                    row.getString("kind"),
                    row.getObject("receipt_id", UUID.class),
                    row.getString("reason"),
                    row.getObject("claim_id", UUID.class),
                    readProof(row, row.getString("credited_currency"), "credited_amount")))
        .stream()
        .findFirst();
  }

  @Override
  public Optional<Observation> lockOpenObservation(UUID id) {
    requireWrite();
    // A new statement is needed after a lock wait to see a separately inserted resolution.
    var rows =
        jdbc.queryForList(
            "SELECT id FROM finance_receipt_exception WHERE id = :id FOR UPDATE",
            Map.of("id", id),
            UUID.class);
    return rows.isEmpty() ? Optional.empty() : findOpenObservation(id);
  }

  @Override
  public Optional<Receipt> findReceipt(UUID id) {
    return jdbc
        .query(
            "SELECT * FROM finance_bank_receipt WHERE id = :id",
            Map.of("id", id),
            (row, index) ->
                new Receipt(
                    row.getObject("id", UUID.class), readProof(row, "VND", "credited_amount_vnd")))
        .stream()
        .findFirst();
  }

  @Override
  public boolean lockReceipt(UUID id) {
    requireWrite();
    boolean retained =
        !jdbc.queryForList(
                "SELECT id FROM finance_bank_receipt WHERE id = :id FOR UPDATE",
                Map.of("id", id),
                UUID.class)
            .isEmpty();
    // Absent until the first confirmation. Every action is inserted under this lock.
    jdbc.queryForList(
        "SELECT id FROM finance_payment_receipt WHERE id = :id FOR UPDATE",
        Map.of("id", id),
        UUID.class);
    return retained;
  }

  @Override
  public boolean hasActivePosting(UUID receiptId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM finance_active_receipt_posting WHERE receipt_id = :id)",
            Map.of("id", receiptId),
            Boolean.class));
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-02 BR-S2-PAY-01 BR-S2-PAY-02
  @Override
  public Observation open(
      UUID id,
      String kind,
      String reason,
      UUID claimId,
      UUID receiptId,
      Proof proof,
      UUID actor,
      Instant at) {
    requireWrite();
    jdbc.update(
        """
        INSERT INTO finance_receipt_exception(id, kind, reason, claim_id, receipt_id,
          receiving_account_id, canonical_bank_id, received_date, received_at, credited_currency,
          credited_amount, bank_extract, opened_by, opened_at)
        VALUES (:id, :kind, :reason, :claim, :receipt, :account, :bankCode, :receivedDate,
          :receivedAt, :currency, :amount, :pdf, :actor, :at)
        """,
        proofParameters(id, proof, actor, at)
            .addValue("kind", kind)
            .addValue("reason", reason)
            .addValue("claim", claimId)
            .addValue("receipt", receiptId));
    return new Observation(id, at, kind, receiptId, reason, claimId, proof);
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-03 AC-S2-F16-004-04 BR-S2-PAY-01 BR-S2-PAY-02
  @Override
  public Optional<Receipt> insertReceipt(UUID id, Proof proof, UUID actor, Instant at) {
    requireWrite();
    if (!"VND".equals(proof.currency()))
      throw new IllegalArgumentException("Receipt currency must be VND");
    var parameters =
        proofParameters(id, proof, actor, at)
            .addValue("amount", new BigDecimal(proof.amount().toBigIntegerExact()));
    int rows =
        jdbc.update(
            """
            INSERT INTO finance_bank_receipt(id, receiving_account_id, canonical_bank_id, received_date,
              received_at, credited_amount_vnd, bank_extract, verified_by, verified_at)
            VALUES (:id, :account, :bankCode, :receivedDate, :receivedAt, :amount, :pdf, :actor, :at)
            ON CONFLICT ON CONSTRAINT uq_finance_bank_receipt_identity DO NOTHING
            """,
            parameters);
    return rows == 0 ? Optional.empty() : Optional.of(new Receipt(id, proof));
  }

  @Override
  public void resolve(UUID observationId, UUID receiptId, UUID actor, Instant at) {
    requireWrite();
    jdbc.update(
        """
        INSERT INTO finance_receipt_exception_resolution(exception_id, receipt_id, resolved_by, resolved_at)
        VALUES (:exception, :receipt, :actor, :at)
        """,
        Map.of(
            "exception", observationId, "receipt", receiptId, "actor", actor, "at", timestamp(at)));
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-03 AC-S2-F16-004-04 BR-S2-PAY-01 BR-S2-PAY-02
  @Override
  public void appendConfirmation(Action action) {
    requireWrite();
    // An unclaimed bank receipt has no student, so its posting receipt starts here, with the
    // student of the first confirmed claim. A later confirmation or move keeps that row. The
    // confirming actor records it: their account is already locked, the verifier's is not.
    jdbc.update(
        """
        INSERT INTO finance_payment_receipt(id, student_account_id, amount_vnd, recorded_by, recorded_at)
        SELECT b.id, m.student_account_id, b.credited_amount_vnd, :actor, :postedAt
        FROM finance_bank_receipt b
        JOIN finance_invoice i ON i.id=:invoice
        JOIN finance_month_result m ON m.id=i.month_result_id
        WHERE b.id=:receipt
        ON CONFLICT (id) DO NOTHING
        """,
        Map.of(
            "receipt",
            action.receiptId(),
            "invoice",
            action.invoiceId(),
            "actor",
            action.actor(),
            "postedAt",
            timestamp(action.postedAt())));
    int linked =
        jdbc.update(
            """
            INSERT INTO finance_payment_posting_action(id, receipt_id, claim_id, target_invoice_id, kind,
              amount_vnd, expected_receipt_revision, actor_id, ledger_revision, posted_at)
            SELECT :id, :receipt, :claim, :invoice, 'CONFIRM', :amount, :receiptRevision, :actor,
              :revision, :postedAt
            WHERE (SELECT count(*) FROM finance_ledger_event e WHERE e.source_id=:id
              AND e.kind IN ('RECEIPT', 'REVERSAL')) = 1
              AND EXISTS (SELECT 1 FROM finance_ledger_event e WHERE e.source_id=:id
                AND e.kind='RECEIPT' AND e.invoice_id=:invoice AND e.signed_amount = -:amount
                AND e.actor_id=:actor AND e.ledger_revision=:revision AND e.posted_at=:postedAt)
            """,
            new MapSqlParameterSource("id", action.id())
                .addValue("receipt", action.receiptId())
                .addValue("claim", action.claimId())
                .addValue("invoice", action.invoiceId())
                .addValue("amount", new BigDecimal(action.amount()))
                .addValue("receiptRevision", UNPOSTED_REVISION)
                .addValue("actor", action.actor())
                .addValue("revision", action.ledgerRevision())
                .addValue("postedAt", timestamp(action.postedAt())));
    if (linked != 1)
      throw new IllegalStateException("The confirmed receipt has no matching ledger effect");
    jdbc.update(
        "INSERT INTO finance_active_receipt_posting(receipt_id, action_id) VALUES (:receipt, :action)",
        Map.of("receipt", action.receiptId(), "action", action.id()));
  }

  private static MapSqlParameterSource proofParameters(
      UUID id, Proof proof, UUID actor, Instant at) {
    return new MapSqlParameterSource("id", id)
        .addValue("account", proof.accountId())
        .addValue("bankCode", proof.canonicalBankId())
        .addValue("receivedDate", proof.receivedDate())
        .addValue("receivedAt", timestamp(proof.receivedAt()))
        .addValue("currency", proof.currency())
        .addValue("amount", proof.amount())
        .addValue("pdf", proof.pdf())
        .addValue("actor", actor)
        .addValue("at", timestamp(at));
  }

  private static Proof readProof(ResultSet row, String currency, String amountColumn)
      throws SQLException {
    return new Proof(
        row.getObject("receiving_account_id", UUID.class),
        row.getString("canonical_bank_id"),
        row.getObject("received_date", LocalDate.class),
        instant(row, "received_at"),
        currency,
        row.getBigDecimal(amountColumn),
        row.getBytes("bank_extract"));
  }

  private static Timestamp timestamp(Instant instant) {
    return instant == null ? null : Timestamp.from(instant);
  }

  private static Instant instant(ResultSet row, String column) throws SQLException {
    var timestamp = row.getTimestamp(column);
    return timestamp == null ? null : timestamp.toInstant();
  }

  private static void requireWrite() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
      throw new IllegalStateException("Receipt verification requires a caller write transaction");
    }
  }
}
