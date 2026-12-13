package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MeterAssignmentWriteRepository;

@Repository
public class MeterAssignmentWriteRepositoryAdapter implements MeterAssignmentWriteRepository {
  private final NamedParameterJdbcOperations jdbc;

  public MeterAssignmentWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-06
  @Override
  public void close(
      UUID id,
      long expectedRevision,
      Assignment previous,
      Instant boundary,
      UUID evidence,
      String reason,
      UUID actor,
      Instant recordedAt) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Assignment closure requires a caller write transaction");
    Objects.requireNonNull(previous);
    if (expectedRevision < 1
        || expectedRevision == Long.MAX_VALUE
        || (previous.to() != null && !boundary.isBefore(previous.to()))
        || !boundary.isAfter(previous.from())
        || recordedAt.isBefore(boundary)
        || boundary.getNano() % 1000 != 0
        || recordedAt.getNano() % 1000 != 0
        || reason.isBlank()
        || reason.codePointCount(0, reason.length()) > 1000)
      throw new IllegalArgumentException("Invalid assignment closure");
    var p =
        new MapSqlParameterSource("id", Objects.requireNonNull(id))
            .addValue("expected", expectedRevision)
            .addValue("number", expectedRevision + 1)
            .addValue("child", UUID.randomUUID())
            .addValue("meter", previous.meterId())
            .addValue("room", previous.roomId())
            .addValue("utility", previous.utility().name())
            .addValue("start", Timestamp.from(previous.from()))
            .addValue("previousEnd", previous.to() == null ? null : Timestamp.from(previous.to()))
            .addValue("end", Timestamp.from(boundary))
            .addValue("evidence", Objects.requireNonNull(evidence))
            .addValue("reason", reason)
            .addValue("actor", Objects.requireNonNull(actor))
            .addValue("at", Timestamp.from(recordedAt));
    if (!Set.copyOf(MeterWriteRepositoryAdapter.lockRows(jdbc, Set.of(previous.meterId())))
        .equals(Set.of(previous.meterId()))) throw new IllegalArgumentException("Missing meter");
    jdbc.update(
        """
        INSERT INTO finance_room_utility_guard(room_id,utility) VALUES (:room,:utility)
        ON CONFLICT(room_id,utility) DO UPDATE SET utility=EXCLUDED.utility
        """,
        p);
    int changed =
        jdbc.update(
            """
            UPDATE finance_meter_assignment a SET effective_to=:end,current_revision=:child,evidence_reference=:evidence
                FROM finance_meter_assignment_revision r,finance_evidence e
                WHERE a.id=:id AND a.meter_id=:meter AND a.room_id=:room AND a.utility=:utility
                  AND a.effective_from=:start AND a.effective_to IS NOT DISTINCT FROM CAST(:previousEnd AS timestamptz)
                  AND r.id=a.current_revision AND r.assignment_id=a.id AND r.revision=:expected
                  AND r.meter_id=a.meter_id AND r.room_id=a.room_id AND r.utility=a.utility
                  AND r.effective_from=a.effective_from AND r.effective_to IS NOT DISTINCT FROM a.effective_to
                  AND r.evidence_reference=a.evidence_reference AND r.recorded_at<=:at
                  AND e.id=:evidence AND e.kind='REPLACEMENT' AND e.created_at<=:at
                  AND NOT EXISTS(SELECT 1 FROM finance_reading x WHERE x.meter_id=:meter AND x.observed_at>:end
                    AND (CAST(:previousEnd AS timestamptz) IS NULL OR x.observed_at<=CAST(:previousEnd AS timestamptz)))
            """,
            p);
    if (changed != 1)
      throw new IllegalArgumentException(
          "Stale assignment, unsupported boundary or replacement evidence");
    jdbc.update(
        """
        INSERT INTO finance_meter_assignment_revision(id,assignment_id,revision,effective_from,effective_to,
          meter_id,room_id,utility,evidence_reference,recorded_at,actor_id,reason)
        VALUES(:child,:id,:number,:start,:end,:meter,:room,:utility,:evidence,:at,:actor,:reason)
        """,
        p);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  @Override
  public void insert(
      UUID id, Assignment assignment, UUID evidence, UUID actor, Instant recordedAt) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException("Assignment requires a read-write caller transaction");
    if (assignment.from().getNano() % 1000 != 0
        || (assignment.to() != null && assignment.to().getNano() % 1000 != 0))
      throw new IllegalArgumentException("Assignment boundaries must be exact to microseconds");
    var p =
        new MapSqlParameterSource()
            .addValue("id", Objects.requireNonNull(id))
            .addValue("revision", UUID.randomUUID())
            .addValue("meter", assignment.meterId())
            .addValue("room", assignment.roomId())
            .addValue("utility", assignment.utility().name())
            .addValue("start", Timestamp.from(assignment.from()))
            .addValue("end", assignment.to() == null ? null : Timestamp.from(assignment.to()))
            .addValue("evidence", Objects.requireNonNull(evidence))
            .addValue("actor", Objects.requireNonNull(actor))
            .addValue("recorded", Timestamp.from(recordedAt));
    var meter =
        jdbc.queryForList(
            "SELECT id FROM finance_meter WHERE id=:meter AND utility=:utility FOR UPDATE",
            p,
            UUID.class);
    if (meter.isEmpty()) throw new IllegalArgumentException("Unknown meter or mismatched utility");
    jdbc.update(
        """
        INSERT INTO finance_room_utility_guard(room_id,utility) VALUES (:room,:utility)
        ON CONFLICT(room_id,utility) DO UPDATE SET utility=EXCLUDED.utility
        """,
        p);
    // A separate READ COMMITTED statement sees the winner after waiting for either guard.
    Boolean overlap =
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM finance_meter_assignment
              WHERE (meter_id=:meter OR (room_id=:room AND utility=:utility))
                AND tstzrange(effective_from,effective_to,'[)') &&
                    tstzrange(:start,:end,'[)'))
            """,
            p,
            Boolean.class);
    if (!Boolean.FALSE.equals(overlap))
      throw new IllegalArgumentException("Overlapping room/meter assignment");
    jdbc.update(
        """
        INSERT INTO finance_meter_assignment(id,meter_id,room_id,utility,effective_from,effective_to,evidence_reference,current_revision)
        VALUES (:id,:meter,:room,:utility,:start,:end,:evidence,:revision)
        """,
        p);
    jdbc.update(
        """
        INSERT INTO finance_meter_assignment_revision(id,assignment_id,revision,effective_from,effective_to,meter_id,room_id,utility,evidence_reference,recorded_at,actor_id)
        VALUES (:revision,:id,1,:start,:end,:meter,:room,:utility,:evidence,:recorded,:actor)
        """,
        p);
  }
}
