package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.metering.RolloverEvidenceDecoder;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.*;

@Repository
public class ReadingSnapshotReadRepositoryAdapter implements ReadingSnapshotReadRepository {
  private static final int CHUNK = 1000;
  private final NamedParameterJdbcOperations jdbc;
  private final RolloverEvidenceDecoder decoder;

  private record Point(UUID meter, Instant at) {}

  public ReadingSnapshotReadRepositoryAdapter(
      NamedParameterJdbcOperations jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.decoder = new RolloverEvidenceDecoder(json);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public Snapshot readForCorrection(List<SourceRow> source, UUID replacedReadingId) {
    return snapshot(source, Objects.requireNonNull(replacedReadingId), null);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08 AC-S2-F15-002-06
  @Override
  public Snapshot readForCorrection(
      List<SourceRow> source, UUID replacedReadingId, UUID replacementRollover) {
    return snapshot(
        source,
        Objects.requireNonNull(replacedReadingId),
        Objects.requireNonNull(replacementRollover));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-05 AC-S2-F15-002-06
  @Override
  public Snapshot readFor(List<SourceRow> source) {
    return snapshot(source, null, null);
  }

  private Snapshot snapshot(
      List<SourceRow> source, UUID replacedReadingId, UUID replacementRollover) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Snapshot requires the caller's guarded command transaction");
    var input = List.copyOf(source);
    if (input.isEmpty() || input.size() > 50000)
      throw new IllegalArgumentException("Invalid source row count");
    var ids = input.stream().map(r -> r.reading().meterId()).distinct().sorted().toList();
    Point originalPoint = null;
    if (replacedReadingId != null) {
      if (input.size() != 1)
        throw new IllegalArgumentException("One canonical reading per correction snapshot");
      var owner =
          jdbc.query(
              "SELECT meter_id,observed_at FROM finance_reading WHERE id=:id",
              new MapSqlParameterSource("id", replacedReadingId),
              (rs, n) ->
                  new Point(
                      rs.getObject("meter_id", UUID.class),
                      rs.getTimestamp("observed_at").toInstant()));
      if (owner.size() != 1 || !ids.equals(List.of(owner.getFirst().meter())))
        throw new IllegalArgumentException("Missing or foreign corrected reading");
      originalPoint = owner.getFirst();
    }
    var evidenceIds =
        new ArrayList<>(input.stream().map(SourceRow::evidenceReference).distinct().toList());
    if (replacementRollover != null && !evidenceIds.contains(replacementRollover))
      evidenceIds.add(replacementRollover);
    evidenceIds.sort(Comparator.naturalOrder());
    var points =
        new ArrayList<>(
            input.stream()
                .map(r -> new Point(r.reading().meterId(), r.reading().observedAt()))
                .distinct()
                .toList());
    if (originalPoint != null && !points.contains(originalPoint)) points.add(originalPoint);
    var meters = meters(ids);
    var assignments = assignments(ids);
    var accepted = accepted(points, ids, replacedReadingId);
    var verified = new HashSet<UUID>();
    var proofs = new HashMap<UUID, RolloverProof>();
    evidence(evidenceIds, verified, proofs);
    if (replacementRollover != null && !proofs.containsKey(replacementRollover))
      // A named replacement proof that is missing, corrupt or not a decodable cycle never falls
      // back to an ordinary interval.
      throw context(CorrectionContextProblem.ROLLOVER_PROOF_UNAVAILABLE, replacementRollover);
    if (originalPoint != null) {
      var own =
          retainedCorrectionEvidence(
              originalPoint, input.getFirst().reading().observedAt(), accepted, verified, proofs);
      // The named replacement supersedes the target's own retained proof, so the policy validates
      // the corrected interval against the replacement alone.
      if (replacementRollover != null && own != null && !own.equals(replacementRollover))
        proofs.remove(own);
    }
    return new Snapshot(meters, assignments, accepted, Set.copyOf(ids), verified, proofs);
  }

  /**
   * Retain proofs for removed and surviving touched closes, never unrelated sparse/latest edges.
   * Returns the evidence of the target's current revision when it is a ROLLOVER proof.
   */
  private UUID retainedCorrectionEvidence(
      Point original,
      Instant replacement,
      List<MeterReadingPolicy.Reading> accepted,
      Set<UUID> verified,
      Map<UUID, RolloverProof> proofs) {
    var anchors = new TreeSet<Instant>();
    for (var reading : accepted)
      if (reading.meterId().equals(original.meter())) anchors.add(reading.observedAt());
    var times = new LinkedHashSet<Instant>();
    times.add(original.at());
    var oldSuccessor = anchors.higher(original.at());
    var newSuccessor = anchors.higher(replacement);
    if (oldSuccessor != null) times.add(oldSuccessor);
    if (newSuccessor != null) times.add(newSuccessor);
    var timestamps = times.stream().map(Timestamp::from).toList();
    var seen = new HashSet<Instant>();
    var own = new AtomicReference<UUID>();
    jdbc.query(
        """
        SELECT t.id AS reading_id,t.observed_at,t.register_value,r.evidence_reference,r.recorded_at,
               (r.id IS NOT NULL AND r.reading_id=t.id AND r.revision=t.source_revision
                AND r.observed_at=t.observed_at AND r.register_value=t.register_value) AS consistent,
               (c.id IS NOT NULL AND c.source_kind='READING' AND c.source_id=t.id
                AND c.corrected_revision=CAST(t.source_revision AS varchar)
                AND c.evidence_reference=r.evidence_reference AND c.actor_id=r.actor_id
                AND c.recorded_at=r.recorded_at) AS correction_lineage,
               (r.source_correction_id IS NULL OR (c.id IS NOT NULL AND c.source_kind='READING'
                AND c.source_id=t.id AND c.corrected_revision=CAST(t.source_revision AS varchar)
                AND c.actor_id=r.actor_id AND c.recorded_at=r.recorded_at
                AND ce.kind='CORRECTION')) AS rollover_lineage,
               e.id AS evidence_id,e.kind,e.content,e.sha256,e.size_bytes,e.media_type,e.actor_id,e.created_at
        FROM finance_reading t
        LEFT JOIN finance_reading_revision r ON r.id=t.current_revision
        LEFT JOIN finance_source_correction c ON c.id=r.source_correction_id
        LEFT JOIN finance_evidence ce ON ce.id=c.evidence_reference
        LEFT JOIN finance_evidence e ON e.id=r.evidence_reference
        WHERE t.meter_id=:meter AND t.observed_at IN (:times)
        ORDER BY t.observed_at,t.id
        """,
        new MapSqlParameterSource("meter", original.meter()).addValue("times", timestamps),
        (RowCallbackHandler)
            rs -> {
              var reference = rs.getObject("evidence_reference", UUID.class);
              if (!rs.getBoolean("consistent")
                  || !seen.add(rs.getTimestamp("observed_at").toInstant()))
                throw context(CorrectionContextProblem.CURRENT_REVISION_UNAVAILABLE, reference);
              if (rs.getObject("evidence_id", UUID.class) == null)
                throw context(CorrectionContextProblem.EVIDENCE_UNAVAILABLE, reference);
              FinanceEvidence file;
              try {
                file =
                    FinanceEvidence.create(
                        reference,
                        FinanceEvidence.Kind.valueOf(rs.getString("kind")),
                        rs.getString("media_type"),
                        rs.getBytes("content"),
                        rs.getObject("actor_id", UUID.class),
                        rs.getTimestamp("created_at").toInstant());
              } catch (IllegalArgumentException invalid) {
                throw context(CorrectionContextProblem.EVIDENCE_INTEGRITY, reference);
              }
              if (file.sizeBytes() != rs.getInt("size_bytes")
                  || !file.sha256().equals(rs.getString("sha256"))
                  || file.createdAt().isAfter(rs.getTimestamp("recorded_at").toInstant()))
                throw context(CorrectionContextProblem.EVIDENCE_INTEGRITY, reference);
              if (file.kind() == FinanceEvidence.Kind.ROLLOVER) {
                // A corrected revision keeps a ROLLOVER proof only next to a retained CORRECTION
                // origin for this reading and revision (decision ROLL-1); the proof itself is
                // checked against the corrected observation below.
                if (!rs.getBoolean("rollover_lineage"))
                  throw context(CorrectionContextProblem.EVIDENCE_PURPOSE_UNSUPPORTED, reference);
                var proof =
                    decoder
                        .decode(file)
                        .orElseThrow(() ->
                            context(
                                CorrectionContextProblem.ROLLOVER_PROOF_UNAVAILABLE, reference));
                if (!proof.meterId().equals(original.meter())
                    || !proof.to().equals(rs.getTimestamp("observed_at").toInstant())
                    || proof.closing().compareTo(rs.getBigDecimal("register_value")) != 0)
                  throw context(CorrectionContextProblem.ROLLOVER_PROOF_UNAVAILABLE, reference);
                proofs.put(reference, proof);
                if (rs.getTimestamp("observed_at").toInstant().equals(original.at()))
                  own.set(reference);
              } else if (file.kind() == FinanceEvidence.Kind.CORRECTION) {
                // Only the current revision of a retained reading correction may carry CORRECTION
                // evidence: its origin must name this reading, this revision, the same evidence,
                // actor and recording time. A corrected revision that closes a retained cycle keeps
                // its ROLLOVER proof instead (branch above), so a CORRECTION-evidenced revision
                // closes an ordinary interval and no full cycle is lost. Any other CORRECTION
                // reference stays opaque.
                if (!rs.getBoolean("correction_lineage"))
                  throw context(CorrectionContextProblem.EVIDENCE_PURPOSE_UNSUPPORTED, reference);
              } else if (file.kind() != FinanceEvidence.Kind.READING_SOURCE
                  && file.kind() != FinanceEvidence.Kind.REPLACEMENT) {
                // An opaque correction/attachment does not establish how an older full cycle
                // survived.
                throw context(CorrectionContextProblem.EVIDENCE_PURPOSE_UNSUPPORTED, reference);
              }
              verified.add(reference);
            });
    if (!seen.equals(times))
      throw context(CorrectionContextProblem.CURRENT_REVISION_UNAVAILABLE, null);
    return own.get();
  }

  private static CorrectionContextUnavailableException context(
      CorrectionContextProblem problem, UUID evidence) {
    return new CorrectionContextUnavailableException(problem, evidence);
  }

  private Map<UUID, Meter> meters(List<UUID> ids) {
    var result = new HashMap<UUID, Meter>();
    for (int start = 0; start < ids.size(); start += CHUNK) {
      var part = ids.subList(start, Math.min(start + CHUNK, ids.size()));
      jdbc.query(
          "SELECT id,utility,unit,register_identity,normalized_identity,register_limit FROM finance_meter WHERE id IN (:ids)",
          new MapSqlParameterSource("ids", part),
          (RowCallbackHandler)
              rs -> {
                var meter =
                    new Meter(
                        rs.getObject("id", UUID.class),
                        Meter.Utility.valueOf(rs.getString("utility")),
                        rs.getString("unit"),
                        rs.getString("register_identity"),
                        rs.getString("normalized_identity"),
                        rs.getBigDecimal("register_limit"));
                result.put(meter.id(), meter);
              });
    }
    return result;
  }

  private List<MeterAssignmentPolicy.Assignment> assignments(List<UUID> ids) {
    var result = new LinkedHashMap<UUID, MeterAssignmentPolicy.Assignment>();
    for (int start = 0; start < ids.size(); start += CHUNK) {
      var part = ids.subList(start, Math.min(start + CHUNK, ids.size()));
      jdbc.query(
          """
          SELECT DISTINCT a.id,a.meter_id,a.room_id,a.utility,a.effective_from,a.effective_to
          FROM finance_meter_assignment a JOIN finance_meter_assignment own
            ON a.room_id=own.room_id AND a.utility=own.utility
          WHERE own.meter_id IN (:ids)
            AND (a.meter_id=own.meter_id OR
              tstzrange(a.effective_from,a.effective_to,'[)') && tstzrange(own.effective_from,own.effective_to,'[)'))
          """,
          new MapSqlParameterSource("ids", part),
          (RowCallbackHandler)
              rs ->
                  result.put(
                      rs.getObject("id", UUID.class),
                      new MeterAssignmentPolicy.Assignment(
                          rs.getObject("meter_id", UUID.class),
                          rs.getObject("room_id", UUID.class),
                          Meter.Utility.valueOf(rs.getString("utility")),
                          rs.getTimestamp("effective_from").toInstant(),
                          rs.getTimestamp("effective_to") == null
                              ? null
                              : rs.getTimestamp("effective_to").toInstant())));
    }
    return List.copyOf(result.values());
  }

  private List<MeterReadingPolicy.Reading> accepted(
      List<Point> points, List<UUID> meters, UUID excluded) {
    var result = new LinkedHashMap<Point, MeterReadingPolicy.Reading>();
    for (int start = 0; start < points.size(); start += CHUNK) {
      var part = points.subList(start, Math.min(start + CHUNK, points.size()));
      var parameters = new MapSqlParameterSource("excluded", excluded);
      var values = new ArrayList<String>();
      for (int i = 0; i < part.size(); i++) {
        values.add("(CAST(:m" + i + " AS uuid),CAST(:t" + i + " AS timestamptz))");
        parameters
            .addValue("m" + i, part.get(i).meter())
            .addValue("t" + i, Timestamp.from(part.get(i).at()));
      }
      String sql =
          """
          WITH points(meter_id,observed_at) AS (VALUES REQUEST_POINTS)
          SELECT r.meter_id,r.observed_at,r.register_value,r.unit
          FROM points p JOIN LATERAL (
            (SELECT meter_id,observed_at,register_value,unit FROM finance_reading
             WHERE meter_id=p.meter_id AND observed_at<=p.observed_at
               AND (CAST(:excluded AS uuid) IS NULL OR id<>CAST(:excluded AS uuid)) ORDER BY observed_at DESC LIMIT 1)
            UNION
            (SELECT meter_id,observed_at,register_value,unit FROM finance_reading
             WHERE meter_id=p.meter_id AND observed_at>p.observed_at
               AND (CAST(:excluded AS uuid) IS NULL OR id<>CAST(:excluded AS uuid)) ORDER BY observed_at ASC LIMIT 1)
          ) r ON TRUE ORDER BY r.meter_id,r.observed_at
          """
              .replace("REQUEST_POINTS", String.join(",", values));
      jdbc.query(
          sql,
          parameters,
          (RowCallbackHandler)
              rs -> {
                var row =
                    new MeterReadingPolicy.Reading(
                        rs.getObject("meter_id", UUID.class),
                        rs.getTimestamp("observed_at").toInstant(),
                        rs.getBigDecimal("register_value"),
                        rs.getString("unit"));
                result.put(new Point(row.meterId(), row.observedAt()), row);
              });
    }
    for (int start = 0; start < meters.size(); start += CHUNK) {
      var part = meters.subList(start, Math.min(start + CHUNK, meters.size()));
      jdbc.query(
          """
          SELECT r.meter_id,r.observed_at,r.register_value,r.unit
          FROM unnest(CAST(ARRAY[:ids] AS uuid[])) AS m(meter_id)
          CROSS JOIN LATERAL (
            SELECT meter_id,observed_at,register_value,unit FROM finance_reading
            WHERE meter_id=m.meter_id
              AND (CAST(:excluded AS uuid) IS NULL OR id<>CAST(:excluded AS uuid))
            ORDER BY observed_at DESC LIMIT 1
          ) r ORDER BY r.meter_id
          """,
          new MapSqlParameterSource("ids", part).addValue("excluded", excluded),
          (RowCallbackHandler)
              rs -> {
                var row =
                    new MeterReadingPolicy.Reading(
                        rs.getObject("meter_id", UUID.class),
                        rs.getTimestamp("observed_at").toInstant(),
                        rs.getBigDecimal("register_value"),
                        rs.getString("unit"));
                result.put(new Point(row.meterId(), row.observedAt()), row);
              });
    }
    return List.copyOf(result.values());
  }

  private void evidence(List<UUID> ids, Set<UUID> verified, Map<UUID, RolloverProof> proofs) {
    for (int start = 0; start < ids.size(); start += CHUNK) {
      var part = ids.subList(start, Math.min(start + CHUNK, ids.size()));
      String sql =
          "SELECT id,kind,content,sha256,size_bytes,media_type,actor_id,created_at FROM finance_evidence WHERE id IN ("
              + String.join(",", Collections.nCopies(part.size(), "?"))
              + ")";
      // A transactional PostgreSQL cursor keeps even maximal evidence bodies bounded to one row.
      jdbc.getJdbcOperations()
          .query(
              sql,
              statement -> {
                statement.setFetchSize(1);
                for (int i = 0; i < part.size(); i++) statement.setObject(i + 1, part.get(i));
              },
              (RowCallbackHandler)
                  rs -> {
                    try {
                      var file =
                          FinanceEvidence.create(
                              rs.getObject("id", UUID.class),
                              FinanceEvidence.Kind.valueOf(rs.getString("kind")),
                              rs.getString("media_type"),
                              rs.getBytes("content"),
                              rs.getObject("actor_id", UUID.class),
                              rs.getTimestamp("created_at").toInstant());
                      if (file.sizeBytes() != rs.getInt("size_bytes")
                          || !file.sha256().equals(rs.getString("sha256"))) return;
                      if (file.kind() == FinanceEvidence.Kind.ROLLOVER) {
                        var proof = decoder.decode(file);
                        if (proof.isEmpty()) return;
                        proofs.put(file.id(), proof.get());
                      }
                      verified.add(file.id());
                    } catch (IllegalArgumentException invalidEvidence) {
                      // An invalid retained source stays unverified; database/transport failures
                      // propagate.
                    }
                  });
    }
  }
}
