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
