package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository;

@Repository
public class ReadingWriteRepositoryAdapter implements ReadingWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReadingWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public void correct(
      UUID id,
      long expectedRevision,
      MeterReadingPolicy.Reading replacement,
      SourceCorrection origin,
      UUID revisionEvidence) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Reading correction requires a caller write transaction");
    Objects.requireNonNull(id);
    Objects.requireNonNull(replacement);
    Objects.requireNonNull(origin);
    Objects.requireNonNull(revisionEvidence);
    if (expectedRevision < 1
        || expectedRevision == Long.MAX_VALUE
        || replacement.observedAt().getNano() % 1000 != 0
        || origin.recordedAt().isBefore(replacement.observedAt())
        || !origin.sourceKind().equals("READING")
        || !origin.sourceId().equals(id)
        || !origin.previousRevision().equals(Long.toString(expectedRevision))
        || !origin.correctedRevision().equals(Long.toString(expectedRevision + 1)))
      throw new IllegalArgumentException("Invalid reading correction identity or time");
    if (!Set.copyOf(MeterWriteRepositoryAdapter.lockRows(jdbc, Set.of(replacement.meterId())))
        .equals(Set.of(replacement.meterId()))) throw new IllegalArgumentException("Missing meter");
    var p =
        new MapSqlParameterSource("id", id)
            .addValue("meter", replacement.meterId())
            .addValue("unit", replacement.unit())
            .addValue("observed", Timestamp.from(replacement.observedAt()))
            .addValue("value", replacement.value())
            .addValue("expected", expectedRevision)
            .addValue("revision", expectedRevision + 1)
            .addValue("revisionId", UUID.randomUUID())
            .addValue("origin", origin.id())
            .addValue("previous", origin.previousRevision())
            .addValue("corrected", origin.correctedRevision())
            .addValue("evidence", origin.evidenceReference())
            .addValue("revisionEvidence", revisionEvidence)
            .addValue("actor", origin.actorId())
            .addValue("reason", origin.reason())
            .addValue("at", Timestamp.from(origin.recordedAt()));
    int updated =
        jdbc.update(
            """
            UPDATE finance_reading t SET observed_at=:observed,register_value=:value,
              source_revision=:revision,current_revision=:revisionId
            FROM finance_reading_revision r,finance_source_correction c,finance_evidence e
            WHERE t.id=:id AND t.meter_id=:meter AND t.unit=:unit AND t.source_revision=:expected
              AND r.reading_id=t.id AND r.id=t.current_revision AND r.revision=t.source_revision
              AND r.register_value=t.register_value AND r.observed_at=t.observed_at AND r.recorded_at<=:at
              AND c.id=:origin AND c.source_kind='READING' AND c.source_id=t.id
              AND c.previous_revision=:previous AND c.corrected_revision=:corrected
              AND c.evidence_reference=:evidence AND c.actor_id=:actor AND c.reason=:reason AND c.recorded_at=:at
              AND e.id=c.evidence_reference AND e.kind='CORRECTION' AND e.created_at<=:at
              AND (CAST(:revisionEvidence AS uuid)=c.evidence_reference
                OR (EXISTS(SELECT 1 FROM finance_evidence x WHERE x.id=:revisionEvidence
                      AND x.kind='ROLLOVER' AND x.created_at<=:at)
                  AND (CAST(:revisionEvidence AS uuid)<>r.evidence_reference
                    OR (r.observed_at=:observed AND r.register_value=:value))))
            """,
            p);
    if (updated != 1)
      throw new IllegalArgumentException("Stale reading or unmatched retained correction origin");
    jdbc.update(
        """
        INSERT INTO finance_reading_revision(id,reading_id,revision,register_value,observed_at,
          evidence_reference,recorded_at,actor_id,source_correction_id)
        VALUES(:revisionId,:id,:revision,:value,:observed,:revisionEvidence,:at,:actor,:origin)
        """,
        p);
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
    var locked = MeterWriteRepositoryAdapter.lockRows(jdbc, meters);
    if (!meters.equals(Set.copyOf(locked))) throw new IllegalArgumentException("Missing meter");
    var result = new ArrayList<UUID>(input.size());
    for (int start = 0; start < input.size(); start += CHUNK_SIZE) {
      insertChunk(input.subList(start, Math.min(start + CHUNK_SIZE, input.size())), result);
    }
    return List.copyOf(result);
  }

  private static final int CHUNK_SIZE = 500;

  private record Observation(UUID meter, Instant observed) {}

  private record Canonical(UUID id, BigDecimal value, String unit) {}

  private void insertChunk(List<AcceptedReading> chunk, List<UUID> result) {
    var keys =
        chunk.stream()
            .map(AcceptedReading::reading)
            .map(r -> new Object[] {r.meterId(), r.observedAt().atOffset(ZoneOffset.UTC)})
            .toList();
    // The caller holds all meter locks. This query sees earlier chunks in the same transaction.
    // The unique observation index guarantees at most one match. LATERAL with LIMIT 1
    // keeps each probe on both columns even when all 500 keys share a meter.
    var known = new HashMap<Observation, Canonical>();
    jdbc.query(
        """
        SELECT meter_id,observed_at,id,register_value,unit
        FROM (VALUES :keys) AS requested(meter_id,observed_at)
        CROSS JOIN LATERAL (
          SELECT id,register_value,unit FROM finance_reading r
          WHERE r.meter_id=requested.meter_id AND r.observed_at=requested.observed_at
          LIMIT 1
        ) AS matched
        """,
        new MapSqlParameterSource("keys", keys),
        rs -> {
          var key =
              new Observation(
                  rs.getObject("meter_id", UUID.class), rs.getTimestamp("observed_at").toInstant());
          known.put(
              key,
              new Canonical(
                  rs.getObject("id", UUID.class),
                  rs.getBigDecimal("register_value"),
                  rs.getString("unit")));
        });

    var rows = new ArrayList<Object[]>();
    var revisions = new ArrayList<Object[]>();
    for (var accepted : chunk) {
      var reading = accepted.reading();
      var key = new Observation(reading.meterId(), reading.observedAt());
      var existing = known.get(key);
      if (existing != null) {
        if (existing.value().compareTo(reading.value()) != 0
            || !existing.unit().equals(reading.unit()))
          throw new IllegalArgumentException("Conflicting accepted reading");
        result.add(existing.id());
        continue;
      }

      var id = UUID.randomUUID();
      var revision = UUID.randomUUID();
      var observed = Timestamp.from(reading.observedAt());
      var at = Timestamp.from(accepted.acceptedAt());
      known.put(key, new Canonical(id, reading.value(), reading.unit()));
      result.add(id);
      rows.add(
          new Object[] {
            id,
            reading.meterId(),
            observed,
            revision,
            at,
            reading.unit(),
            reading.value(),
            1,
            accepted.importId()
          });
      revisions.add(
          new Object[] {
            revision,
            id,
            1,
            reading.value(),
            observed,
            accepted.evidenceId(),
            at,
            accepted.actorId()
          });
    }
    if (rows.isEmpty()) return;
    jdbc.update(
        """
        INSERT INTO finance_reading(id,meter_id,observed_at,current_revision,accepted_at,unit,register_value,source_revision,import_id)
        VALUES :rows
        """,
        new MapSqlParameterSource("rows", rows));
    jdbc.update(
        """
        INSERT INTO finance_reading_revision(id,reading_id,revision,register_value,observed_at,evidence_reference,recorded_at,actor_id)
        VALUES :rows
        """,
        new MapSqlParameterSource("rows", revisions));
  }
}
