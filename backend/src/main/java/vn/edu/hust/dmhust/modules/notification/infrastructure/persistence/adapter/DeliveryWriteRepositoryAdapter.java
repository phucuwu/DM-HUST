package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.domain.ClaimedDelivery;
import vn.edu.hust.dmhust.modules.notification.domain.DeliveryStatus;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository;

/** JDBC adapter for {@link DeliveryWriteRepository}. */
@Repository
public class DeliveryWriteRepositoryAdapter implements DeliveryWriteRepository {

  /**
   * Locks due rows with SKIP LOCKED, so concurrent runs never claim the same row, and moves each
   * one's next attempt to the end of its lease (record 19 Q-2).
   */
  private static final String CLAIM =
      "UPDATE notice_delivery d SET next_attempt_at = :leaseUntil, version = d.version + 1"
          + " FROM (SELECT id FROM notice_delivery"
          + "   WHERE status = :pending AND next_attempt_at <= :now"
          + "   ORDER BY next_attempt_at, id LIMIT :limit FOR UPDATE SKIP LOCKED) due, notice n"
          + " WHERE d.id = due.id AND n.id = d.notice_id"
          + " RETURNING d.id, d.version, d.attempts, n.recipient_account_id, n.kind, n.record_ref";

  private static final String OWN_CLAIM =
      " WHERE id = :id AND version = :version AND status = :pending";

  private static final String MARK_SENT =
      "UPDATE notice_delivery SET status = :sent, attempts = attempts + 1,"
          + " next_attempt_at = NULL, last_error_class = NULL, sent_at = :now,"
          + " updated_at = :now, version = version + 1"
          + OWN_CLAIM;

  private static final String MARK_SUPPRESSED =
      "UPDATE notice_delivery SET status = :suppressed, next_attempt_at = NULL,"
          + " updated_at = :now, version = version + 1"
          + OWN_CLAIM;

  private static final String MARK_FAILED =
      "UPDATE notice_delivery SET status = :status, attempts = attempts + 1,"
          + " next_attempt_at = :next, last_error_class = :errorClass,"
          + " updated_at = :now, version = version + 1"
          + OWN_CLAIM;

  private static final String RELEASE_CLAIMED =
      "UPDATE notice_delivery SET next_attempt_at = :next,"
          + " updated_at = :now, version = version + 1"
          + OWN_CLAIM;

  private static final String ACQUIRE_LEASE =
      "INSERT INTO notification_job_lease (job_key, owner_token, lease_until, updated_at)"
          + " VALUES (:jobKey, :ownerToken, :leaseUntil, :now)"
          + " ON CONFLICT (job_key) DO UPDATE"
          + " SET owner_token = EXCLUDED.owner_token,"
          + "     lease_until = EXCLUDED.lease_until,"
          + "     updated_at = EXCLUDED.updated_at"
          + " WHERE notification_job_lease.lease_until <= :now";

  private static final String RELEASE_LEASE =
      "DELETE FROM notification_job_lease WHERE job_key = :jobKey AND owner_token = :ownerToken";

  private final NamedParameterJdbcOperations jdbc;

  public DeliveryWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01
  @Override
  public List<ClaimedDelivery> claimDue(Instant now, Instant leaseUntil, int limit) {
    return jdbc.query(
        CLAIM,
        new MapSqlParameterSource()
            .addValue("leaseUntil", ts(leaseUntil))
            .addValue("pending", DeliveryStatus.PENDING.name())
            .addValue("now", ts(now))
            .addValue("limit", limit),
        (rs, i) ->
            new ClaimedDelivery(
                rs.getObject("id", UUID.class),
                rs.getLong("version"),
                rs.getInt("attempts"),
                rs.getObject("recipient_account_id", UUID.class),
                NoticeKind.valueOf(rs.getString("kind")),
                rs.getString("record_ref")));
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01
  @Override
  public boolean markSent(ClaimedDelivery delivery, Instant now) {
    return jdbc.update(
            "UPDATE notice_delivery SET status = :sent, attempts = attempts + 1,"
                + " next_attempt_at = NULL, last_error_class = NULL, sent_at = :now,"
                + " updated_at = :now, version = version + 1"
                + OWN_CLAIM,
            own(delivery, now).addValue("sent", DeliveryStatus.SENT.name()))
        == 1;
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-05
  @Override
  public boolean markSuppressed(ClaimedDelivery delivery, Instant now) {
    return jdbc.update(
            "UPDATE notice_delivery SET status = :suppressed, next_attempt_at = NULL,"
                + " updated_at = :now, version = version + 1"
                + OWN_CLAIM,
            own(delivery, now).addValue("suppressed", DeliveryStatus.SUPPRESSED.name()))
        == 1;
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-01
  @Override
  public boolean markFailed(
      ClaimedDelivery delivery, String errorClass, Optional<Instant> nextAttemptAt, Instant now) {
    DeliveryStatus status =
        nextAttemptAt.isPresent() ? DeliveryStatus.PENDING : DeliveryStatus.FAILED;
    return jdbc.update(
            "UPDATE notice_delivery SET status = :status, attempts = attempts + 1,"
                + " next_attempt_at = :next, last_error_class = :errorClass,"
                + " updated_at = :now, version = version + 1"
                + OWN_CLAIM,
            own(delivery, now)
                .addValue("status", status.name())
                .addValue(
                    "next", nextAttemptAt.map(DeliveryWriteRepositoryAdapter::ts).orElse(null))
                .addValue("errorClass", errorClass))
        == 1;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 US-S2-F17-005 AC-S2-F17-005-01 AC-S2-F17-005-05
  @Override
  public List<UUID> recordOutcomes(List<OutcomeUpdate> outcomes) {
    if (outcomes.isEmpty()) {
      return List.of();
    }
    List<OutcomeUpdate> sent = new ArrayList<>();
    List<OutcomeUpdate> suppressed = new ArrayList<>();
    List<OutcomeUpdate> failed = new ArrayList<>();
    List<OutcomeUpdate> released = new ArrayList<>();
    for (OutcomeUpdate outcome : outcomes) {
      switch (outcome.kind()) {
        case SENT -> sent.add(outcome);
        case SUPPRESSED -> suppressed.add(outcome);
        case FAILED -> failed.add(outcome);
        case RELEASED -> released.add(outcome);
      }
    }
    List<UUID> stale = new ArrayList<>();
    runBatch(
        MARK_SENT,
        sent,
        outcome ->
            own(outcome.delivery(), outcome.now()).addValue("sent", DeliveryStatus.SENT.name()),
        stale);
    runBatch(
        MARK_SUPPRESSED,
        suppressed,
        outcome ->
            own(outcome.delivery(), outcome.now())
                .addValue("suppressed", DeliveryStatus.SUPPRESSED.name()),
        stale);
    runBatch(
        MARK_FAILED,
        failed,
        outcome -> {
          DeliveryStatus status =
              outcome.nextAttemptAt().isPresent() ? DeliveryStatus.PENDING : DeliveryStatus.FAILED;
          return own(outcome.delivery(), outcome.now())
              .addValue("status", status.name())
              .addValue(
                  "next",
                  outcome.nextAttemptAt().map(DeliveryWriteRepositoryAdapter::ts).orElse(null),
                  Types.TIMESTAMP_WITH_TIMEZONE)
              .addValue("errorClass", outcome.errorClass(), Types.VARCHAR);
        },
        stale);
    runBatch(
        RELEASE_CLAIMED,
        released,
        outcome ->
            own(outcome.delivery(), outcome.now())
                .addValue(
                    "next",
                    outcome.nextAttemptAt().map(DeliveryWriteRepositoryAdapter::ts).orElse(null),
                    Types.TIMESTAMP_WITH_TIMEZONE),
        stale);
    return stale;
  }

  private void runBatch(
      String sql,
      List<OutcomeUpdate> items,
      java.util.function.Function<OutcomeUpdate, MapSqlParameterSource> mapper,
      List<UUID> stale) {
    if (items.isEmpty()) {
      return;
    }
    SqlParameterSource[] batch = new SqlParameterSource[items.size()];
    for (int i = 0; i < items.size(); i++) {
      batch[i] = mapper.apply(items.get(i));
    }
    int[] counts = jdbc.batchUpdate(sql, batch);
    for (int i = 0; i < counts.length; i++) {
      if (counts[i] == 0) {
        stale.add(items.get(i).delivery().deliveryId());
      }
    }
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 US-S2-F17-005 AC-S2-F17-005-01
  @Override
  public boolean acquireJobLease(String jobKey, UUID ownerToken, Instant now, Instant leaseUntil) {
    return jdbc.update(
            ACQUIRE_LEASE,
            new MapSqlParameterSource()
                .addValue("jobKey", jobKey)
                .addValue("ownerToken", ownerToken)
                .addValue("leaseUntil", ts(leaseUntil))
                .addValue("now", ts(now)))
        == 1;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 US-S2-F17-005 AC-S2-F17-005-01
  @Override
  public void releaseJobLease(String jobKey, UUID ownerToken) {
    jdbc.update(
        RELEASE_LEASE,
        new MapSqlParameterSource().addValue("jobKey", jobKey).addValue("ownerToken", ownerToken));
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-01
  @Override
  public int sentBetween(Instant from, Instant to) {
    Integer sent =
        jdbc.queryForObject(
            "SELECT count(*) FROM notice_delivery"
                + " WHERE status = :sent AND sent_at >= :from AND sent_at < :to",
            new MapSqlParameterSource()
                .addValue("sent", DeliveryStatus.SENT.name())
                .addValue("from", ts(from))
                .addValue("to", ts(to)),
            Integer.class);
    return sent == null ? 0 : sent;
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-04
  @Override
  public Optional<DeliveryStatus> requeueIfFailed(UUID deliveryId, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("id", deliveryId)
            .addValue("now", ts(now))
            .addValue("failed", DeliveryStatus.FAILED.name())
            .addValue("pending", DeliveryStatus.PENDING.name());
    List<String> locked =
        jdbc.queryForList(
            "SELECT status FROM notice_delivery WHERE id = :id FOR UPDATE", params, String.class);
    if (locked.isEmpty()) {
      return Optional.empty();
    }
    DeliveryStatus status = DeliveryStatus.valueOf(locked.get(0));
    if (status != DeliveryStatus.FAILED) {
      return Optional.of(status);
    }
    jdbc.update(
        "UPDATE notice_delivery SET status = :pending, next_attempt_at = :now,"
            + " updated_at = :now, version = version + 1"
            + " WHERE id = :id AND status = :failed",
        params);
    return Optional.of(DeliveryStatus.PENDING);
  }

  private static MapSqlParameterSource own(ClaimedDelivery delivery, Instant now) {
    return new MapSqlParameterSource()
        .addValue("id", delivery.deliveryId())
        .addValue("version", delivery.version())
        .addValue("pending", DeliveryStatus.PENDING.name())
        .addValue("now", ts(now));
  }

  private static OffsetDateTime ts(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
