package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.InvoiceWriteRepository;

@Repository
public class InvoiceWriteRepositoryAdapter implements InvoiceWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public InvoiceWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-02
  @Override
  public void lock(Set<InvoiceIdentity> expected) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Invoice guards require the caller write transaction");
    var cases = Set.copyOf(expected);
    var ids =
        cases.stream()
            .map(InvoiceIdentity::invoiceId)
            .distinct()
            .sorted(Comparator.comparing(UUID::toString))
            .toList();
    if (cases.size() > 250 || ids.size() != cases.size())
      throw new IllegalArgumentException("Invalid complete invoice guard set");
    if (cases.isEmpty()) return;
    var actual =
        jdbc.query(
            """
            SELECT i.id,m.student_account_id,m.billing_month FROM finance_invoice i
            JOIN finance_month_result m ON m.id=i.month_result_id WHERE i.id IN (:ids)
            ORDER BY i.id FOR UPDATE OF i
            """,
            new MapSqlParameterSource("ids", ids),
            (rs, n) ->
                new InvoiceIdentity(
                    rs.getObject("id", UUID.class),
                    rs.getObject("student_account_id", UUID.class),
                    rs.getObject("billing_month", LocalDate.class)));
    if (actual.size() != cases.size() || !Set.copyOf(actual).equals(cases))
      throw new IllegalArgumentException("Missing invoice or changed invoice ownership/month");
  }
}
