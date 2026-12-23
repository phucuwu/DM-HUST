package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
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
