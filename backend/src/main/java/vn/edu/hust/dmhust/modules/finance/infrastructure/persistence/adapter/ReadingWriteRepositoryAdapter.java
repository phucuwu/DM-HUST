package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository;

@Repository
public class ReadingWriteRepositoryAdapter implements ReadingWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReadingWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-03 AC-S2-F15-002-04
  @Override
  public List<UUID> insertAll(List<AcceptedReading> readings) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Reading batch requires a read-write caller transaction");
    var input = List.copyOf(readings);
    if (input.isEmpty() || input.size() > 50000)
      throw new IllegalArgumentException("Invalid batch size");
    var meters = input.stream().map(r -> r.reading().meterId()).collect(Collectors.toSet());
    var locked =
        jdbc.queryForList(
            "SELECT id FROM finance_meter WHERE id IN (:ids) ORDER BY id FOR UPDATE",
            new MapSqlParameterSource("ids", meters),
            UUID.class);
    if (!meters.equals(Set.copyOf(locked))) throw new IllegalArgumentException("Missing meter");
    var result = new ArrayList<UUID>();
    for (var accepted : input) result.add(insert(accepted));
    return List.copyOf(result);
  }

  private UUID insert(AcceptedReading accepted) {
    var reading = accepted.reading();
    var p =
        new MapSqlParameterSource("meter", reading.meterId())
            .addValue("observed", Timestamp.from(reading.observedAt()))
            .addValue("value", reading.value())
            .addValue("unit", reading.unit());
    var old =
        jdbc.query(
            """
            SELECT id,register_value,unit FROM finance_reading WHERE meter_id=:meter AND observed_at=:observed
            """,
            p,
            (rs, n) -> {
              if (rs.getBigDecimal("register_value").compareTo(reading.value()) != 0
                  || !rs.getString("unit").equals(reading.unit()))
                throw new IllegalArgumentException("Conflicting accepted reading");
              return rs.getObject("id", UUID.class);
            });
    if (!old.isEmpty()) return old.getFirst();
    var id = UUID.randomUUID();
    p.addValue("id", id)
        .addValue("revisionId", UUID.randomUUID())
        .addValue("evidence", accepted.evidenceId())
        .addValue("actor", accepted.actorId())
        .addValue("import", accepted.importId())
        .addValue("accepted", Timestamp.from(accepted.acceptedAt()));
    jdbc.update(
        """
        INSERT INTO finance_reading(id,meter_id,observed_at,current_revision,accepted_at,unit,register_value,source_revision,import_id)
        VALUES (:id,:meter,:observed,:revisionId,:accepted,:unit,:value,1,:import)
        """,
        p);
    jdbc.update(
        """
        INSERT INTO finance_reading_revision(id,reading_id,revision,register_value,observed_at,evidence_reference,recorded_at,actor_id)
        VALUES (:revisionId,:id,1,:value,:observed,:evidence,:accepted,:actor)
        """,
        p);
    return id;
  }
}
