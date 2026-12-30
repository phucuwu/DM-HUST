package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceivingQrReadRepository;

@Repository
public class ReceivingQrReadRepositoryAdapter implements ReceivingQrReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReceivingQrReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-02 AC-S2-F16-002-03 BR-S2-PAY-02
  @Override
  public Optional<Effective> effectiveAt(Instant at) {
    return jdbc
        .query(
            """
            SELECT a.bank, v.beneficiary, a.account_number, q.png
            FROM finance_receiving_instruction_version v
            JOIN finance_receiving_account a ON a.id = v.account_id
            LEFT JOIN finance_receiving_qr q ON q.version_id = v.id
            WHERE v.effective_from <= :at
            ORDER BY v.effective_from DESC LIMIT 1
            """,
            Map.of("at", Timestamp.from(at)),
            (rs, row) -> {
              var png = rs.getBytes("png");
              return new Effective(
                  rs.getString("bank"),
                  rs.getString("beneficiary"),
                  rs.getString("account_number"),
                  png == null ? null : Base64.getEncoder().encodeToString(png));
            })
        .stream()
        .findFirst();
  }
}
