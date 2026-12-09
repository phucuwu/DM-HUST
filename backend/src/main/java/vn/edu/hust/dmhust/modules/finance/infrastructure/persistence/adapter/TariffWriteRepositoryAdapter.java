package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.TariffWriteRepository;

@Repository
public class TariffWriteRepositoryAdapter implements TariffWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public TariffWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  @Override
  public void insert(UUID tariffId, UtilityTariff.Rate rate, UUID actorId, Instant recordedAt) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Tariff creation requires a read-write caller transaction");
    if (rate.revision() != 1 || rate.cancelled())
      throw new IllegalArgumentException("Expected initial active revision");
    var p =
        new MapSqlParameterSource("id", Objects.requireNonNull(tariffId))
            .addValue("revisionId", UUID.randomUUID())
            .addValue("assignment", rate.assignmentId())
            .addValue("month", rate.effectiveMonth())
            .addValue("utility", rate.utility().name())
            .addValue("price", rate.price())
            .addValue("actor", Objects.requireNonNull(actorId))
            .addValue("recorded", Timestamp.from(recordedAt));
    jdbc.update(
        """
        INSERT INTO finance_tariff(id,assignment_scope,utility,effective_month,unit_price,current_revision,actor,recorded_at)
        VALUES (:id,:assignment,:utility,:month,:price,:revisionId,:actor,:recorded)
        """,
        p);
    jdbc.update(
        """
        INSERT INTO finance_tariff_revision(id,tariff_id,revision,action,unit_price,effective_month,recorded_at,actor_id)
        VALUES (:revisionId,:id,1,'CREATED',:price,:month,:recorded,:actor)
        """,
        p);
  }
}
