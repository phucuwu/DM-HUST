package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;

/**
 * S2-F17 T110 to T112 on real PostgreSQL: each new notice gets one email delivery row, created in
 * the poll's transaction. Recipients are synthetic ids. No email is sent here; sending is T118.
 */
class NoticeDeliveryRowsIT extends NotificationIT {

  @Test
  @Tag("AC-S2-F17-001-06")
  @Tag("AC-S2-F17-003-01")
  void deliveryFailureRollsBackTheWholePageAndRetryCreatesEachDeliveryOnce() {
    pollAll();
    long before = applicationPosition();
    UUID enabled = UUID.randomUUID();
    UUID disabled = UUID.randomUUID();
    preference(disabled, false);
    String first =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_APPROVED", enabled, "APPLICATION", "APP-FIRST");
    String second =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_APPROVED", disabled, "APPLICATION", "APP-SECOND");

    // Reject only the second delivery after the first pending row has been attempted.
    jdbc.execute(
        "ALTER TABLE notice_delivery ADD CONSTRAINT ck_test_reject_suppressed"
            + " CHECK (status <> 'SUPPRESSED') NOT VALID");
    try {
      assertThatThrownBy(() -> notices.poll(NoticeSource.APPLICATION, 2))
          .isInstanceOf(DataIntegrityViolationException.class)
          .hasStackTraceContaining("ck_test_reject_suppressed");
    } finally {
      jdbc.execute("ALTER TABLE notice_delivery DROP CONSTRAINT ck_test_reject_suppressed");
    }

    assertThat(applicationPosition()).isEqualTo(before);
    assertThat(noticesOf(enabled)).isZero();
    assertThat(noticesOf(disabled)).isZero();
    assertThat(notices.poll(NoticeSource.APPLICATION, 2)).isEqualTo(2);
    assertThat(applicationPosition()).isEqualTo(before + 2);
    assertThat(deliveriesOf(first)).extracting(row -> row.get("status")).containsExactly("PENDING");
    assertThat(deliveriesOf(second))
        .extracting(row -> row.get("status"))
        .containsExactly("SUPPRESSED");
  }

  private long applicationPosition() {
    return jdbc.queryForObject(
        "SELECT last_position FROM notification_feed_position WHERE source = 'APPLICATION'",
        Long.class);
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  void aNewNoticeGetsOnePendingEmailDeliveryDueAtOnce() {
    UUID owner = UUID.randomUUID();
    String eventId =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_APPROVED", owner, "APPLICATION", "APP-DELIVERY");

    pollAll();

    List<Map<String, Object>> rows = deliveriesOf(eventId);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("channel")).isEqualTo("EMAIL");
    assertThat(row.get("status")).isEqualTo("PENDING");
    assertThat(((Number) row.get("attempts")).intValue()).isZero();
    assertThat(row.get("last_error_class")).isNull();
    assertThat(row.get("sent_at")).isNull();
    assertThat(((Number) row.get("version")).longValue()).isZero();
    Instant created = ((Timestamp) row.get("created_at")).toInstant();
    assertThat(((Timestamp) row.get("next_attempt_at")).toInstant()).isEqualTo(created);
    assertThat(((Timestamp) row.get("updated_at")).toInstant()).isEqualTo(created);
  }

  @Test
  @Tag("AC-S2-F17-003-02")
  @Tag("AC-S2-F17-005-05")
  void anOptedOutStudentGetsTheNoticeAndASuppressedDeliveryThatIsNeverDue() {
    UUID owner = UUID.randomUUID();
    preference(owner, false);
    String eventId =
        NotificationTestConfig.RESIDENCY.publish(
            "ROOM_ALLOCATED", owner, "ASSIGNMENT", "ASG-SUPPRESSED");

    pollAll();

    assertThat(noticesOf(owner)).isEqualTo(1);
    List<Map<String, Object>> rows = deliveriesOf(eventId);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("status")).isEqualTo("SUPPRESSED");
    assertThat(rows.get(0).get("next_attempt_at")).isNull();
    assertThat(((Number) rows.get(0).get("attempts")).intValue()).isZero();
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  void aStudentWhoKeptEmailsOnIsPending() {
    UUID owner = UUID.randomUUID();
    preference(owner, true);
    String eventId =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPEAL_DECIDED", owner, "APPEAL", "APL-ENABLED");

    pollAll();

    assertThat(deliveriesOf(eventId))
        .singleElement()
        .satisfies(row -> assertThat(row.get("status")).isEqualTo("PENDING"));
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  void anOutcomeReadAgainGetsNoSecondDelivery() {
    UUID owner = UUID.randomUUID();
    String eventId =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_REJECTED", owner, "APPLICATION", "APP-AGAIN-DELIVERY");
    pollAll();
    for (int i = 0; i < 3; i++) {
      // as after a crash between insert and position update: the same event is read again
      jdbc.update(
          "UPDATE notification_feed_position SET last_position = last_position - 1"
              + " WHERE source = 'APPLICATION'");
      pollAll();
    }

    assertThat(noticesOf(owner)).isEqualTo(1);
    assertThat(deliveriesOf(eventId)).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F17-009-01")
  void deletingANoticeDeletesItsDelivery() {
    UUID owner = UUID.randomUUID();
    String eventId =
        NotificationTestConfig.RESIDENCY.publish(
            "ASSIGNMENT_CANCELLED", owner, "ASSIGNMENT", "ASG-CASCADE");
    pollAll();
    UUID noticeId =
        jdbc.queryForObject("SELECT id FROM notice WHERE source_event_id = ?", UUID.class, eventId);
    assertThat(deliveriesOf(eventId)).hasSize(1);

    jdbc.update("DELETE FROM notice WHERE id = ?", noticeId);

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM notice_delivery WHERE notice_id = ?", Long.class, noticeId))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F17-001-01")
  @Tag("AC-S2-F17-004-01")
  @Tag("AC-S2-F17-004-02")
  void theNoticeKindCheckListsExactlyTheDomainKinds() {
    String check =
        jdbc.queryForObject(
            "SELECT pg_get_constraintdef(c.oid) FROM pg_constraint c"
                + " JOIN pg_class t ON t.oid = c.conrelid"
                + " WHERE t.relname = 'notice' AND c.conname = 'ck_notice_kind'",
            String.class);
    Matcher quoted = Pattern.compile("'([A-Z_]+)'").matcher(check);
    List<String> allowed = quoted.results().map(m -> m.group(1)).toList();

    assertThat(allowed)
        .containsExactlyInAnyOrderElementsOf(
            Arrays.stream(NoticeKind.values()).map(Enum::name).toList());
  }

  private List<Map<String, Object>> deliveriesOf(String eventId) {
    return jdbc.queryForList(
        "SELECT d.*, n.created_at FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.source_event_id = ?",
        eventId);
  }

  private void preference(UUID account, boolean enabled) {
    jdbc.update(
        "INSERT INTO business_email_preference (account_id, emails_enabled, updated_at, version)"
            + " VALUES (?, ?, now(), 0)",
        account,
        enabled);
  }
}
