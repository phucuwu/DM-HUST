package vn.edu.hust.dmhust.modules.notification.application.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T118 with record 19 Q-2, Q-5 and Q-7: the 5-minute lease of a claimed delivery, and the
 * daily sending limit (here 2, set by the test; 100 in production). A send refused by the limit is
 * a failed attempt of class {@code DAILY_LIMIT}. The clock is on days no other test sends on.
 */
@Import(MutableClockConfig.class)
@TestPropertySource(
    properties = {
      "dms.notification.delivery.daily-limit=2",
      "dms.notification.delivery.lease=PT5M"
    })
class DeliveryDailyLimitIT extends NotificationIT {

  /** 10:00 Vietnam time. */
  private static final Instant DAY = Instant.parse("2031-03-10T03:00:00Z");

  @Autowired private ManageDeliveryHandler deliveries;
  @Autowired private MutableClock clock;

  @BeforeEach
  void onlyThisTestsDeliveriesAreDue() {
    // Deliveries left PENDING by other test classes in the shared database would be due on the
    // far-future day; they are not this test's.
    jdbc.update(
        "UPDATE notice_delivery SET status = 'SUPPRESSED', next_attempt_at = NULL"
            + " WHERE status = 'PENDING'");
    NotificationTestConfig.MAIL.reset();
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void aSendBeyondTheDailyLimitIsAFailedAttemptAndTheNextVietnamDaySendsIt() throws Exception {
    clock.set(DAY);
    Session student = fx.approved("lim-student");
    String address = emailOf(student.accountId());
    for (int i = 1; i <= 3; i++) {
      NotificationTestConfig.APPLICATIONS.publish(
          "APPLICATION_APPROVED", student.accountId(), "APPLICATION", "APP-LIM-" + i);
    }
    pollAll();

    assertThat(deliveries.deliverDue(10)).isEqualTo(3);

    assertThat(NotificationTestConfig.MAIL.sentTo(address)).hasSize(2);
    List<Map<String, Object>> refused = rows(student, "PENDING");
    assertThat(refused).hasSize(1);
    assertThat(refused.get(0).get("last_error_class")).isEqualTo("DAILY_LIMIT");
    assertThat(((Number) refused.get(0).get("attempts")).intValue()).isEqualTo(1);
    assertThat(((Timestamp) refused.get(0).get("next_attempt_at")).toInstant())
        .isEqualTo(DAY.plus(Duration.ofMinutes(5)));

    // Still the same Vietnam day 5 minutes later: refused again.
    clock.advance(Duration.ofMinutes(5));
    deliveries.deliverDue(10);
    assertThat(NotificationTestConfig.MAIL.sentTo(address)).hasSize(2);
    assertThat(((Number) rows(student, "PENDING").get(0).get("attempts")).intValue()).isEqualTo(2);

    // 00:10 the next Vietnam day (17:10 UTC): the limit starts again.
    clock.set(Instant.parse("2031-03-10T17:10:00Z"));
    deliveries.deliverDue(10);
    assertThat(NotificationTestConfig.MAIL.sentTo(address)).hasSize(3);
    assertThat(rows(student, "PENDING")).isEmpty();
    assertThat(rows(student, "SENT")).hasSize(3);
  }

  /**
   * Codex review of PR #150 (P2): a batch that crosses Vietnam midnight kept the old day's
   * allowance, so deliveries after midnight were refused although the new day had room.
   */
  @Test
  @Tag("AC-S2-F17-005-01")
  void aBatchCrossingVietnamMidnightUsesTheNewDaysAllowance() throws Exception {
    // 23:00 Vietnam time on 2031-05-06: one email already sent that day (limit 2 in tests).
    clock.set(Instant.parse("2031-05-06T16:00:00Z"));
    Session student = fx.approved("lim-midnight");
    String address = emailOf(student.accountId());
    NotificationTestConfig.APPLICATIONS.publish(
        "APPLICATION_APPROVED", student.accountId(), "APPLICATION", "APP-MID-0");
    pollAll();
    assertThat(deliveries.deliverDue(10)).isEqualTo(1);
    for (int i = 1; i <= 3; i++) {
      NotificationTestConfig.APPLICATIONS.publish(
          "APPLICATION_APPROVED", student.accountId(), "APPLICATION", "APP-MID-" + i);
    }
    pollAll();
    // 23:59:59; the first send of the batch ends after midnight.
    clock.set(Instant.parse("2031-05-06T16:59:59Z"));
    NotificationTestConfig.MAIL.afterEachSend(
        () -> clock.set(Instant.parse("2031-05-06T17:00:30Z")));

    assertThat(deliveries.deliverDue(10)).isEqualTo(3);

    assertThat(NotificationTestConfig.MAIL.sentTo(address)).hasSize(3);
    List<Map<String, Object>> refused = rows(student, "PENDING");
    assertThat(refused).hasSize(1);
    assertThat(refused.get(0).get("last_error_class")).isEqualTo("DAILY_LIMIT");
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  void aClaimedDeliveryIsLeasedForFiveMinutes() throws Exception {
    clock.set(Instant.parse("2031-04-02T03:00:00Z"));
    Session student = fx.approved("lim-lease");
    NotificationTestConfig.APPLICATIONS.publish(
        "APPLICATION_REJECTED", student.accountId(), "APPLICATION", "APP-LEASE");
    pollAll();
    // A run that crashed after its claim: the row was leased and never recorded.
    jdbc.update(
        "UPDATE notice_delivery SET next_attempt_at = ?, version = version + 1"
            + " WHERE status = 'PENDING'",
        Timestamp.from(clock.instant().plus(Duration.ofMinutes(5))));

    clock.advance(Duration.ofMinutes(4));
    assertThat(deliveries.deliverDue(10)).isZero();

    clock.advance(Duration.ofMinutes(1));
    assertThat(deliveries.deliverDue(10)).isEqualTo(1);
    assertThat(NotificationTestConfig.MAIL.sentTo(emailOf(student.accountId()))).hasSize(1);
    assertThat(rows(student, "SENT")).hasSize(1);
  }

  private List<Map<String, Object>> rows(Session student, String status) {
    return jdbc.queryForList(
        "SELECT d.* FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE d.status = ? AND n.recipient_account_id = ?",
        status,
        student.accountId());
  }
}
