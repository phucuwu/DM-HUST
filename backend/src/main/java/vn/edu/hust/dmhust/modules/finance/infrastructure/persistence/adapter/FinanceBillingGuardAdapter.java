package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;

/** Only accesses Finance-owned rows; the caller supplies its validated complete affected set. */
@Component
public final class FinanceBillingGuardAdapter implements FinanceBillingGuard {
  private static final Comparator<UUID> ORDER =
      (a, b) -> {
        int first = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
        return first != 0
            ? first
            : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
      };
  private final NamedParameterJdbcOperations jdbc;

  public FinanceBillingGuardAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = Objects.requireNonNull(jdbc);
  }

  // TRACE: US-S2-F15-009 AC-S2-F15-009-02
  @Override
  public void lock(Set<UUID> studentAccountIds) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Billing guard requires a read-write caller transaction");
    List<UUID> ids = Set.copyOf(studentAccountIds).stream().sorted(ORDER).toList();
    if (ids.isEmpty()) return;
    MapSqlParameterSource parameters = new MapSqlParameterSource();
    for (int i = 0; i < ids.size(); i++) parameters.addValue("g" + i, ids.get(i));
    String values =
        IntStream.range(0, ids.size())
            .mapToObj(i -> "(:g" + i + ")")
            .collect(Collectors.joining(","));
    // One ordered upsert locks both existing and absent rows in the same order. Inserting all
    // absent guards before locking lower existing ones would invert the order under concurrency.
    List<UUID> locked =
        jdbc.query(
            "INSERT INTO finance_student_guard(student_account_id)"
                + " SELECT v.id FROM (VALUES "
                + values
                + ") AS v(id) ORDER BY v.id"
                + " ON CONFLICT (student_account_id) DO UPDATE"
                + " SET student_account_id=EXCLUDED.student_account_id RETURNING student_account_id",
            parameters,
            (rows, n) -> rows.getObject(1, UUID.class));
    if (locked.size() != ids.size() || !Set.copyOf(locked).equals(Set.copyOf(ids)))
      throw new IllegalStateException("Billing guard coverage is incomplete");
  }
}
