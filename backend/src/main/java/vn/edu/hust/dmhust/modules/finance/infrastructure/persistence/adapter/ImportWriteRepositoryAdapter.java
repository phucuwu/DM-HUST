package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ImportWriteRepository;

@Repository
public class ImportWriteRepositoryAdapter implements ImportWriteRepository {
  private final NamedParameterJdbcOperations jdbc;
  private final ObjectWriter reports;

  public ImportWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.reports = json.writer();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  @Override
  public void insert(ReadingImport source) {
    requireTransaction();
    if (source.outcome() == ReadingImport.Outcome.ACCEPTED || source.revision() != 0)
      throw new IllegalArgumentException("Expected a new unaccepted source");
    var p =
        new MapSqlParameterSource("id", source.id())
            .addValue("parent", source.parentImportId())
            .addValue("source", source.sourceReference())
            .addValue("digest", source.sourceDigest())
            .addValue("actor", source.actor())
            .addValue("recorded", Timestamp.from(source.recordedAt()))
            .addValue("outcome", source.outcome().name())
            .addValue("report", reports.writeValueAsString(source.report()));
    int inserted =
        jdbc.update(
            """
                INSERT INTO finance_import(id,parent_import_id,source_reference,source_digest,actor,recorded_at,outcome,revision,row_report)
                SELECT :id,CAST(:parent AS uuid),:source,:digest,:actor,:recorded,:outcome,0,CAST(:report AS jsonb)
            FROM finance_evidence e WHERE e.id=:source AND e.sha256=:digest AND e.kind='READING_SOURCE'
                  AND (CAST(:parent AS uuid) IS NULL OR EXISTS(
                    SELECT 1 FROM finance_import p WHERE p.id=:parent AND p.source_digest<>:digest))
            """,
            p);
    if (inserted != 1)
      throw new IllegalArgumentException(
          "Missing source, digest mismatch or unchanged resubmission");
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  @Override
  public long markAccepted(UUID id, long expectedRevision, UUID acceptor, Instant acceptedAt) {
    requireTransaction();
    if (expectedRevision < 0) throw new IllegalArgumentException("Invalid expected revision");
    long next = Math.incrementExact(expectedRevision);
    var p =
        new MapSqlParameterSource("id", Objects.requireNonNull(id))
            .addValue("expected", expectedRevision)
            .addValue("actor", Objects.requireNonNull(acceptor))
            .addValue("accepted", Timestamp.from(acceptedAt));
    int changed =
        jdbc.update(
            """
            UPDATE finance_import SET outcome='ACCEPTED',revision=revision+1,accepted_at=:accepted,accepted_by=:actor
            WHERE id=:id AND revision=:expected AND outcome='VALIDATED'
              AND jsonb_array_length(row_report)>0
              AND NOT EXISTS(SELECT 1 FROM jsonb_array_elements(row_report) r WHERE r->>'status'='EXCEPTION')
            """,
            p);
    if (changed != 1) throw new IllegalStateException("Import is missing, stale or unresolved");
    return next;
  }

  private void requireTransaction() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Import writes require a read-write caller transaction");
  }
}
