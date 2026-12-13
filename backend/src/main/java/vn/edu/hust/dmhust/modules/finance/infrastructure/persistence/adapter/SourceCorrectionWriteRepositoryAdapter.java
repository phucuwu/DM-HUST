package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.util.Objects;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.SourceCorrectionWriteRepository;

@Repository
public class SourceCorrectionWriteRepositoryAdapter implements SourceCorrectionWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public SourceCorrectionWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public void insert(SourceCorrection correction) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Correction origin requires a caller write transaction");
    var c = Objects.requireNonNull(correction);
    var p =
        new MapSqlParameterSource("id", c.id())
            .addValue("kind", c.sourceKind())
            .addValue("source", c.sourceId())
            .addValue("previous", c.previousRevision())
            .addValue("corrected", c.correctedRevision())
            .addValue("evidence", c.evidenceReference())
            .addValue("reason", c.reason())
            .addValue("actor", c.actorId())
            .addValue("at", Timestamp.from(c.recordedAt()));
    int changed =
        jdbc.update(
            """
            INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,
              evidence_reference,reason,actor_id,recorded_at)
            SELECT :id,:kind,:source,:previous,:corrected,:evidence,:reason,:actor,:at
            FROM finance_evidence e WHERE e.id=:evidence AND e.kind='CORRECTION' AND e.created_at<=:at
            """,
            p);
    if (changed != 1)
      throw new IllegalArgumentException("Missing, wrong-purpose or later correction evidence");
  }
}
