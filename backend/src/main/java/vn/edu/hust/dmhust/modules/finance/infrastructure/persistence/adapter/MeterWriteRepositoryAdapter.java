package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterWriteRepository;

@Repository
public class MeterWriteRepositoryAdapter implements MeterWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public MeterWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-05
  @Override
  public Set<UUID> lock(Set<UUID> ids) {
    return lockRows(jdbc, ids);
  }

  static Set<UUID> lockRows(NamedParameterJdbcOperations jdbc, Set<UUID> requested) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Meter locks require a read-write caller transaction");
    var ids = Set.copyOf(requested);
    if (ids.isEmpty()) return Set.of();
    return Set.copyOf(
        jdbc.queryForList(
            "SELECT id FROM finance_meter WHERE id IN (:ids) ORDER BY id FOR UPDATE",
            new MapSqlParameterSource("ids", ids),
            UUID.class));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  @Override
  public void insert(Meter meter) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Meter write requires a read-write caller transaction");
    var p =
        new MapSqlParameterSource()
            .addValue("id", meter.id())
            .addValue("utility", meter.utility().name())
            .addValue("unit", meter.unit())
            .addValue("display", meter.identifier())
            .addValue("normalized", meter.normalizedIdentity())
            .addValue("limit", meter.registerLimit());
    jdbc.update(
        "INSERT INTO finance_meter(id,utility,unit,register_identity,normalized_identity,register_limit,revision) VALUES (:id,:utility,:unit,:display,:normalized,:limit,0)",
        p);
  }
}
