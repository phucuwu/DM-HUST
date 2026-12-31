package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.EntityManager;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes audit rows (research R9). A success is recorded inside the business transaction, so it
 * commits or rolls back with the change (AC-S1-F01-005-01). Calling {@link #record} without a
 * transaction is an error. Rejections go through {@link AuditedOperations}.
 */
// TRACE: US-S1-F01-005 AC-S1-F01-005-01
@Component
public class AuditRecorder {

  private static final TimeOrderedIds IDS = new TimeOrderedIds();
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String INSERT_BATCH_SQL =
      "INSERT INTO audit_event (id, occurred_at, actor_type, actor_account_id, event_type,"
          + " target_type, target_id, outcome, reason, old_values, new_values, domain, actor_role,"
          + " effective_at, corrects_event_id)"
          + " SELECT u.id, u.occurred_at, u.actor_type, u.actor_account_id, u.event_type,"
          + " u.target_type, u.target_id, u.outcome, u.reason, u.old_values::jsonb,"
          + " u.new_values::jsonb, u.domain, u.actor_role, u.effective_at, u.corrects_event_id"
          + " FROM UNNEST(?::uuid[], ?::timestamptz[], ?::text[], ?::uuid[], ?::text[], ?::text[],"
          + " ?::text[], ?::text[], ?::text[], ?::text[], ?::text[], ?::text[], ?::text[],"
          + " ?::timestamptz[], ?::uuid[]) AS u(id, occurred_at, actor_type, actor_account_id,"
          + " event_type, target_type, target_id, outcome, reason, old_values, new_values, domain,"
          + " actor_role, effective_at, corrects_event_id)";

  private final EntityManager entityManager;
  private final Clock clock;

  // TRACE: US-S1-F01-005 AC-S1-F01-005-01
  public AuditRecorder(EntityManager entityManager, Clock clock) {
    this.entityManager = entityManager;
    this.clock = clock;
  }

  /** Records a successful action in the caller's transaction, which must exist. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(AuditEntry entry) {
    entityManager.persist(AuditEventEntity.success(IDS.next(), clock.instant(), entry));
  }

  /**
   * Records a batch of successful actions in one statement inside the caller's transaction, which
   * must exist. Ids are assigned in list order with the same {@code occurred_at}.
   */
  // TRACE: US-S1-F01-005 AC-S1-F01-005-01
  @Transactional(propagation = Propagation.MANDATORY)
  public void recordBatch(List<AuditEntry> entries) {
    Objects.requireNonNull(entries, "entries");
    if (entries.isEmpty()) {
      return;
    }
    int n = entries.size();
    Timestamp occurredAt = Timestamp.from(clock.instant());
    String success = AuditOutcome.SUCCESS.name();
    UUID[] ids = new UUID[n];
    Timestamp[] occurredAts = new Timestamp[n];
    String[] actorTypes = new String[n];
    UUID[] actorAccountIds = new UUID[n];
    String[] eventTypes = new String[n];
    String[] targetTypes = new String[n];
    String[] targetIds = new String[n];
    String[] outcomes = new String[n];
    String[] reasons = new String[n];
    String[] oldValues = new String[n];
    String[] newValues = new String[n];
    String[] domains = new String[n];
    String[] actorRoles = new String[n];
    Timestamp[] effectiveAts = new Timestamp[n];
    UUID[] correctsEventIds = new UUID[n];
    for (int i = 0; i < n; i++) {
      AuditEntry entry = Objects.requireNonNull(entries.get(i), "entry");
      AuditContext context = entry.context();
      ids[i] = IDS.next();
      occurredAts[i] = occurredAt;
      actorTypes[i] = entry.actorType().name();
      actorAccountIds[i] = entry.actorAccountId();
      eventTypes[i] = entry.eventType();
      targetTypes[i] = entry.targetType();
      targetIds[i] = entry.targetId();
      outcomes[i] = success;
      reasons[i] = entry.reason();
      oldValues[i] = jsonOrNull(entry.oldValues());
      newValues[i] = jsonOrNull(entry.newValues());
      domains[i] = context.domain();
      actorRoles[i] = context.actorRole();
      effectiveAts[i] = tsOrNull(context.effectiveAt());
      correctsEventIds[i] = context.correctsEventId();
    }
    entityManager
        .unwrap(Session.class)
        .doWork(connection -> {
          try (PreparedStatement ps = connection.prepareStatement(INSERT_BATCH_SQL)) {
            ps.setArray(1, connection.createArrayOf("uuid", ids));
            ps.setArray(2, connection.createArrayOf("timestamptz", occurredAts));
            ps.setArray(3, connection.createArrayOf("text", actorTypes));
            ps.setArray(4, connection.createArrayOf("uuid", actorAccountIds));
            ps.setArray(5, connection.createArrayOf("text", eventTypes));
            ps.setArray(6, connection.createArrayOf("text", targetTypes));
            ps.setArray(7, connection.createArrayOf("text", targetIds));
            ps.setArray(8, connection.createArrayOf("text", outcomes));
            ps.setArray(9, connection.createArrayOf("text", reasons));
            ps.setArray(10, connection.createArrayOf("text", oldValues));
            ps.setArray(11, connection.createArrayOf("text", newValues));
            ps.setArray(12, connection.createArrayOf("text", domains));
            ps.setArray(13, connection.createArrayOf("text", actorRoles));
            ps.setArray(14, connection.createArrayOf("timestamptz", effectiveAts));
            ps.setArray(15, connection.createArrayOf("uuid", correctsEventIds));
            ps.executeUpdate();
          }
        });
  }

  /** Records a rejection; {@link AuditedOperations} calls it in a fresh transaction only. */
  @Transactional(propagation = Propagation.MANDATORY)
  void recordRejected(AuditEntry entry, String reason) {
    entityManager.persist(AuditEventEntity.rejected(IDS.next(), clock.instant(), entry, reason));
  }

  private static String jsonOrNull(Map<String, Object> values) {
    return values == null ? null : JSON.writeValueAsString(values);
  }

  private static Timestamp tsOrNull(Instant instant) {
    return instant == null ? null : Timestamp.from(instant);
  }
}
