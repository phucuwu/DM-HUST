package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingQrWriteRepository;

@Repository
public class ReceivingQrWriteRepositoryAdapter implements ReceivingQrWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReceivingQrWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Destination> destination(UUID versionId) {
    return jdbc
        .query(
            """
            SELECT a.bank, v.beneficiary, a.account_number
            FROM finance_receiving_instruction_version v
            JOIN finance_receiving_account a ON a.id = v.account_id
            WHERE v.id = :versionId
            """,
            Map.of("versionId", versionId),
            (rs, row) ->
                new Destination(
                    rs.getString("bank"),
                    rs.getString("beneficiary"),
                    rs.getString("account_number")))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-02 BR-S2-PAY-02
  @Override
  public boolean insert(UUID versionId, byte[] png, UUID actor, Instant recordedAt) {
    return jdbc.update(
            """
            INSERT INTO finance_receiving_qr (version_id, png, recorded_by, recorded_at)
            VALUES (:version, :png, :actor, :at) ON CONFLICT (version_id) DO NOTHING
            """,
            Map.of(
                "version", versionId, "png", png, "actor", actor, "at", Timestamp.from(recordedAt)))
        == 1;
  }
}
