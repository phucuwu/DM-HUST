package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;

/**
 * S2-F17 T134, quickstart wave 2 scenario 23: a notice and its delivery rows go 12 months after
 * creation, counted from the start of the Vietnam day; nothing else does.
 */
class NoticeCleanupIT extends NotificationIT {

  /** A run date far from every other test's notices, so their rows are never in range. */
  private static final LocalDate TODAY = LocalDate.of(1990, 6, 15);

  private static final Instant CUTOFF =
      TODAY.minusMonths(12).atStartOfDay(ReminderOccurrence.VIETNAM).toInstant();

  @Test
  @Tag("AC-S2-F17-009-01")
  void onlyNoticesOlderThanTwelveMonthsGoAndTheirDeliveriesWithThem() {
    UUID older = notice(CUTOFF.minus(1, ChronoUnit.DAYS));
    UUID atCutoff = notice(CUTOFF);
    UUID younger = notice(CUTOFF.plus(1, ChronoUnit.DAYS));

    int deleted = notices.cleanup(TODAY, 300);

    assertThat(deleted).isEqualTo(1);
    assertThat(exists(older)).isFalse();
    assertThat(deliveries(older)).isZero();
    assertThat(exists(atCutoff)).isTrue();
    assertThat(exists(younger)).isTrue();
    assertThat(deliveries(younger)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F17-009-01")
  void aRunDeletesInBatchesUntilNoneIsLeft() {
    List<UUID> old = new ArrayList<>();
    for (int i = 0; i < 7; i++) {
      old.add(notice(CUTOFF.minus(30 + i, ChronoUnit.DAYS)));
    }

    int deleted = notices.cleanup(TODAY, 3);

    assertThat(deleted).isEqualTo(7);
    assertThat(old).noneMatch(this::exists);
  }

  @Test
  @Tag("AC-S2-F17-009-02")
  void cleanupLeavesAuditHistoryFeedPositionsAndProducerDataUntouched() {
    NotificationTestConfig.APPLICATIONS.publish(
        "APPLICATION_APPROVED", UUID.randomUUID(), "APPLICATION", "APP-KEEP");
    pollAll();
    notice(TODAY.minusYears(3).atStartOfDay(ReminderOccurrence.VIETNAM).toInstant());
    jdbc.update(
        "INSERT INTO audit_event (id, occurred_at, actor_type, event_type, target_type, target_id,"
            + " outcome) VALUES (?, ?, 'SYSTEM', 'CLEANUP_PROBE', 'TEST', ?, 'SUCCESS')",
        UUID.randomUUID(),
        CUTOFF.minus(400, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC),
        UUID.randomUUID().toString());
    long audit = count("audit_event");
    String positions = positions();
    int applications = NotificationTestConfig.APPLICATIONS.readAfter(0, 10_000).events().size();
    int residency = NotificationTestConfig.RESIDENCY.readAfter(0, 10_000).events().size();

    notices.cleanup(TODAY, 300);

    assertThat(count("audit_event")).isEqualTo(audit);
    assertThat(positions()).isEqualTo(positions);
    assertThat(NotificationTestConfig.APPLICATIONS.readAfter(0, 10_000).events())
        .hasSize(applications);
    assertThat(NotificationTestConfig.RESIDENCY.readAfter(0, 10_000).events()).hasSize(residency);
  }

  private UUID notice(Instant createdAt) {
    UUID id = UUID.randomUUID();
    OffsetDateTime at = createdAt.atOffset(ZoneOffset.UTC);
    jdbc.update(
        "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type,"
            + " record_ref, owning_team, outcome_recorded_at, created_at)"
            + " VALUES (?, ?, 'APPLICATION', ?, 'APPLICATION_APPROVED', 'APPLICATION', 'APP-OLD',"
            + " 'ACCOMMODATION', ?, ?)",
        id,
        UUID.randomUUID(),
        "cleanup-" + id,
        at,
        at);
    jdbc.update(
        "INSERT INTO notice_delivery (id, notice_id, channel, status, attempts, next_attempt_at,"
            + " updated_at, version) VALUES (?, ?, 'EMAIL', 'FAILED', 3, NULL, ?, 0)",
        UUID.randomUUID(),
        id,
        at);
    return id;
  }

  private boolean exists(UUID id) {
    return jdbc.queryForObject("SELECT count(*) FROM notice WHERE id = ?", Long.class, id) == 1;
  }

  private long deliveries(UUID noticeId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notice_delivery WHERE notice_id = ?", Long.class, noticeId);
  }

  private long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  private String positions() {
    return String.valueOf(
        jdbc.queryForList(
            "SELECT source, last_position FROM notification_feed_position ORDER BY source"));
  }
}
