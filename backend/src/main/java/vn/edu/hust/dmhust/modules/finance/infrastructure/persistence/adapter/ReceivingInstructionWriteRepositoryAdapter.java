package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository;
import vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock;

@Repository
public class ReceivingInstructionWriteRepositoryAdapter
    implements ReceivingInstructionWriteRepository {
  private static final UUID GLOBAL_ROTATION = new UUID(0L, 0L);

  private final NamedParameterJdbcOperations jdbc;
  private final TransactionKeyLock keyLock;

  public ReceivingInstructionWriteRepositoryAdapter(
      NamedParameterJdbcOperations jdbc, TransactionKeyLock keyLock) {
    this.jdbc = jdbc;
    this.keyLock = keyLock;
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-01 BR-AUTH-03 BR-AUTH-04
  @Override
  public void lockRotation() {
    keyLock.lock("finance-receiving-instructions", GLOBAL_ROTATION);
  }

  @Override
  public Optional<Version> latest() {
    return jdbc
        .query(
            """
            SELECT v.id, v.account_id, a.bank, v.beneficiary, a.account_number,
                   v.effective_from, NULL::timestamptz AS effective_until, v.reason
            FROM finance_receiving_instruction_version v
            JOIN finance_receiving_account a ON a.id = v.account_id
            ORDER BY v.effective_from DESC
            LIMIT 1
            """,
            (rs, row) -> ReceivingInstructionReadRepositoryAdapter.readVersion(rs))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-01 BR-AUTH-03 BR-AUTH-04
  @Override
  public Version append(
      String bank,
      String beneficiary,
      String accountNumber,
      Instant effectiveFrom,
      String reason,
      UUID actor,
      Instant recordedAt) {
    var destination =
        new MapSqlParameterSource("bank", bank).addValue("accountNumber", accountNumber);
    jdbc.update(
        """
        INSERT INTO finance_receiving_account (id, bank, account_number)
        VALUES (:id, :bank, :accountNumber)
        ON CONFLICT (bank, account_number) DO NOTHING
        """,
        destination.addValue("id", UUID.randomUUID()));
    UUID accountId =
        Objects.requireNonNull(
            jdbc.queryForObject(
                """
                SELECT id FROM finance_receiving_account
                WHERE bank = :bank AND account_number = :accountNumber
                """,
                destination,
                UUID.class));
    UUID versionId = UUID.randomUUID();
    var saved =
        jdbc.queryForObject(
            """
            INSERT INTO finance_receiving_instruction_version
                (id, account_id, beneficiary, effective_from, reason, recorded_by, recorded_at)
            VALUES (:id, :accountId, :beneficiary, :effectiveFrom, :reason, :actor, :recordedAt)
            RETURNING effective_from
            """,
            new MapSqlParameterSource("id", versionId)
                .addValue("accountId", accountId)
                .addValue("beneficiary", beneficiary)
                .addValue("effectiveFrom", Timestamp.from(effectiveFrom))
                .addValue("reason", reason)
                .addValue("actor", actor)
                .addValue("recordedAt", Timestamp.from(recordedAt)),
            Timestamp.class);
    return new Version(
        versionId,
        accountId,
        bank,
        beneficiary,
        accountNumber,
        Objects.requireNonNull(saved).toInstant(),
        null,
        reason);
  }
}
