package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceiptActionReadRepository;

@Repository
public class ReceiptActionReadRepositoryAdapter implements ReceiptActionReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReceiptActionReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public boolean posted(UUID actionId) {
    Boolean found =
        jdbc.queryForObject(
            """
            SELECT EXISTS(SELECT 1 FROM finance_ledger_event
              WHERE kind IN ('RECEIPT','REVERSAL') AND source_id=:action)
            """,
            new MapSqlParameterSource("action", Objects.requireNonNull(actionId)),
            Boolean.class);
    return Boolean.TRUE.equals(found);
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public Optional<BigInteger> stillEffective(
      UUID receiptId, UUID correctedActionId, UUID invoiceId) {
    var p =
        new MapSqlParameterSource("operation", OPERATION)
            .addValue("receipt", Objects.requireNonNull(receiptId).toString())
            .addValue("corrected", Objects.requireNonNull(correctedActionId))
            .addValue("correctedText", correctedActionId.toString())
            .addValue("invoice", Objects.requireNonNull(invoiceId));
    var rows =
        jdbc.query(
            """
            SELECT -l.signed_amount - COALESCE((
              SELECT SUM(c.signed_amount) FROM finance_ledger_event c
              WHERE c.kind='REVERSAL' AND c.invoice_id=:invoice AND c.source_id IN (
                SELECT r.request_id FROM finance_request r
                WHERE r.operation=:operation AND r.resource_key=:receipt
                  AND jsonb_typeof(r.response_json)='object'
                  AND r.response_json->>'correctsActionId'=:correctedText)),0) AS effective
            FROM finance_ledger_event l
            WHERE l.kind='RECEIPT' AND l.source_id=:corrected AND l.invoice_id=:invoice
              AND EXISTS(SELECT 1 FROM finance_request r
                WHERE r.operation=:operation AND r.resource_key=:receipt
                  AND r.request_id=:corrected AND jsonb_typeof(r.response_json)='object')
            """,
            p,
            (rs, n) -> rs.getBigDecimal("effective"));
    if (rows.size() > 1) throw new IllegalStateException("Duplicate receipt ledger rows");
    return rows.stream().findFirst().map(BigDecimal::toBigIntegerExact);
  }
}
