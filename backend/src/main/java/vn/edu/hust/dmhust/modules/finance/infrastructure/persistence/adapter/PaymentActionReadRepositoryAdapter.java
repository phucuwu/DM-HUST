package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentActionReadRepository;

@Repository
public class PaymentActionReadRepositoryAdapter implements PaymentActionReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public PaymentActionReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public Optional<UUID> receiptStudent(UUID receiptId) {
    return jdbc
        .query(
            "SELECT student_account_id FROM finance_payment_receipt WHERE id=:id",
            new MapSqlParameterSource("id", Objects.requireNonNull(receiptId)),
            (rs, n) -> rs.getObject(1, UUID.class))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public Optional<UUID> receiptOfAction(UUID actionId) {
    return jdbc
        .query(
            "SELECT receipt_id FROM finance_payment_posting_action WHERE id=:id",
            new MapSqlParameterSource("id", Objects.requireNonNull(actionId)),
            (rs, n) -> rs.getObject(1, UUID.class))
        .stream()
        .findFirst();
  }
}
