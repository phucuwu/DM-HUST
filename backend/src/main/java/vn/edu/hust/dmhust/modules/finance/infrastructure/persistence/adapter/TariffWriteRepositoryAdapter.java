package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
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
  public void amend(
      UUID tariffId,
      UtilityTariff.Rate previous,
      UtilityTariff.Rate next,
      SourceCorrection origin) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Tariff amendment requires a caller write transaction");
    Objects.requireNonNull(tariffId);
    Objects.requireNonNull(origin);
    if (previous.cancelled()
        || previous.revision() == Long.MAX_VALUE
        || next.revision() != previous.revision() + 1
        || !previous.assignmentId().equals(next.assignmentId())
        || previous.utility() != next.utility()
        || !previous.effectiveMonth().equals(next.effectiveMonth())
        || (next.cancelled() && previous.price().compareTo(next.price()) != 0)
        || !origin.sourceKind().equals("TARIFF")
        || !origin.sourceId().equals(tariffId)
        || !origin.previousRevision().equals(Long.toString(previous.revision()))
        || !origin.correctedRevision().equals(Long.toString(next.revision())))
      throw new IllegalArgumentException("Invalid tariff amendment origin or transition");
    UUID revisionId = UUID.randomUUID();
    var p =
        new MapSqlParameterSource("id", tariffId)
            .addValue("revisionId", revisionId)
            .addValue("assignment", previous.assignmentId())
            .addValue("utility", previous.utility().name())
            .addValue("month", previous.effectiveMonth())
            .addValue("oldPrice", previous.price())
            .addValue("oldRevision", previous.revision())
            .addValue("revision", next.revision())
            .addValue("price", next.price())
            .addValue("historyPrice", next.cancelled() ? null : next.price())
            .addValue("action", next.cancelled() ? "CANCEL_FUTURE" : "SUPERSEDE_FUTURE")
            .addValue("origin", origin.id())
            .addValue("previous", origin.previousRevision())
            .addValue("corrected", origin.correctedRevision())
            .addValue("evidence", origin.evidenceReference())
            .addValue("actor", origin.actorId())
            .addValue("reason", origin.reason())
            .addValue("at", Timestamp.from(origin.recordedAt()));
    int updated =
        jdbc.update(
            """
            UPDATE finance_tariff t SET current_revision=:revisionId,unit_price=:price,actor=:actor,recorded_at=:at
            FROM finance_tariff_revision r,finance_source_correction c
            WHERE t.id=:id AND t.assignment_scope=:assignment AND t.utility=:utility
              AND t.effective_month=:month AND t.unit_price=:oldPrice
              AND r.tariff_id=t.id AND r.id=t.current_revision AND r.revision=:oldRevision
              AND r.action<>'CANCEL_FUTURE' AND r.effective_month=t.effective_month
              AND r.unit_price=t.unit_price AND r.recorded_at<=:at
              AND c.id=:origin AND c.source_kind='TARIFF' AND c.source_id=t.id
              AND c.previous_revision=:previous AND c.corrected_revision=:corrected
              AND c.evidence_reference=:evidence AND c.actor_id=:actor AND c.reason=:reason AND c.recorded_at=:at
            """,
            p);
    if (updated != 1)
      throw new IllegalArgumentException("Stale tariff or unmatched retained correction origin");
    jdbc.update(
        """
        INSERT INTO finance_tariff_revision(id,tariff_id,revision,action,unit_price,effective_month,
          recorded_at,actor_id,source_correction_id,reason)
        VALUES(:revisionId,:id,:revision,:action,:historyPrice,:month,:at,:actor,:origin,:reason)
        """,
        p);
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
