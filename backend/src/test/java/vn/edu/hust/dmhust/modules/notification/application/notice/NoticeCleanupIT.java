package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.notification.domain.ReminderOccurrence;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;

/** S2-F17 T134, quickstart wave 2 scenario 23: notices go after 12 months, nothing else does. */
class NoticeCleanupIT extends NotificationIT {

  private static final LocalDate TODAY = LocalDate.of(2027, 12, 15);

  @Test
  @Tag("AC-S2-F17-009-01")
  void onlyNoticesOlderThanTwelveMonthsAreDeleted() {
    Instant cutoff = TODAY.minusMonths(12).atStartOfDay(ReminderOccurrence.VIETNAM).toInstant();
    UUID older = notice(cutoff.minusSeconds(86_400));
    UUID younger = notice(cutoff.plusSeconds(86_400));
    UUID justAtCutoff = notice(cutoff);

    notices.cleanup(TODAY);

    assertThat(exists(older)).isFalse();
    assertThat(exists(younger)).isTrue();
    assertThat(exists(justAtCutoff)).isTrue();
  }

  @Test
  @Tag("AC-S2-F17-009-02")
  void cleanupLeavesAuditHistoryAndFeedPositionsUntouched() {
    notice(TODAY.minusYears(3).atStartOfDay(ReminderOccurrence.VIETNAM).toInstant());
    long audit = count("audit_event");
    long positions = count("notification_feed_position");
    String positionsBefore = positions();

    notices.cleanup(TODAY);

    assertThat(count("audit_event")).isEqualTo(audit);
    assertThat(count("notification_feed_position")).isEqualTo(positions);
    assertThat(positions()).isEqualTo(positionsBefore);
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
        "evt-" + id,
        at,
        at);
    return id;
  }

  private boolean exists(UUID id) {
    return jdbc.queryForObject("SELECT count(*) FROM notice WHERE id = ?", Long.class, id) == 1;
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
