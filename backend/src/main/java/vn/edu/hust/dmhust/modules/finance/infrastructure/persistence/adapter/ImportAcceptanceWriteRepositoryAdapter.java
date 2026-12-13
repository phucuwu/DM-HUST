package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImportAcceptance;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ImportAcceptanceWriteRepository;

@Repository
public class ImportAcceptanceWriteRepositoryAdapter implements ImportAcceptanceWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ImportAcceptanceWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-03 AC-S2-F15-002-07
  @Override
  public void store(ReadingImportAcceptance acceptance) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Acceptance mapping requires the caller's write transaction");
    var counts =
        jdbc.queryForList(
            "SELECT jsonb_array_length(row_report) FROM finance_import WHERE id=:id AND outcome='ACCEPTED'",
            new MapSqlParameterSource("id", acceptance.importId()),
            Integer.class);
    if (counts.size() != 1 || counts.getFirst() != acceptance.rows().size())
      throw new IllegalArgumentException("Acceptance must cover every row of its accepted import");
    var batch =
        acceptance.rows().stream()
            .map(r ->
                new MapSqlParameterSource("id", acceptance.importId())
                    .addValue("row", r.index())
                    .addValue("reading", r.canonicalReadingId())
                    .addValue("status", r.status().name()))
            .toArray(MapSqlParameterSource[]::new);
    var written =
        jdbc.batchUpdate(
            """
            INSERT INTO finance_import_accepted_row(import_id,row_index,reading_id,reading_revision_id,status)
            SELECT :id,:row,r.id,r.current_revision,:status FROM finance_reading r WHERE r.id=:reading
            """,
            batch);
    if (written.length != batch.length)
      throw new IllegalStateException("Missing accepted canonical revision results");
    for (int count : written)
      if (count != 1)
        throw new IllegalStateException("Incomplete accepted canonical revision mapping");
  }
}
