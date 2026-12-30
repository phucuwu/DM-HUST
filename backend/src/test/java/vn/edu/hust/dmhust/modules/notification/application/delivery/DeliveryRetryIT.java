package vn.edu.hust.dmhust.modules.notification.application.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.NoticeEmailText;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.Race;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S2-F17 T121, quickstart wave 2 scenarios 20 and 21: attempts at 0, 5 and 30 minutes, then the
 * owning team's queue, and a staff retry of the same delivery. The delivery runs here use a {@link
 * MutableClock}; every other pending delivery is set aside first, so only this test's rows are due.
 *
 * <p>The Spring beans that create deliveries (the feed poll, the staff retry route) stamp {@code
 * next_attempt_at} with the real clock. Before the test clock reads them, {@link #catchUp()} moves
 * it to the latest stamp, so a slow setup can no longer leave a fresh delivery "not yet due"
 * (S3-F20 DEF-01).
 */
class DeliveryRetryIT extends NotificationIT {

  @Autowired private DeliveryWriteRepository deliveryWrites;
  @Autowired private NoticeWriteRepository noticeWrites;
  @Autowired private AccountDirectory directory;
  @Autowired private AccountStatusQuery accounts;
  @Autowired private NoticeEmailText texts;
  @Autowired private PlatformTransactionManager transactions;

  private MutableClock clock;
  private ManageDeliveryHandler run;

  @BeforeEach
  void onlyThisTestsDeliveriesAreDue() {
    NotificationTestConfig.MAIL.reset();
    jdbc.update(
        "UPDATE notice_delivery SET status = 'SUPPRESSED', next_attempt_at = NULL"
            + " WHERE status = 'PENDING'");
    clock = new MutableClock(Instant.now().plusSeconds(1));
    run =
        new ManageDeliveryHandler(
            deliveryWrites,
            directory,
            accounts,
            texts,
            NotificationTestConfig.MAIL,
            clock,
            new BusinessCalendar(clock),
            transactions,
            Duration.ofMinutes(5),
            100);
  }

  @Test
  @Tag("AC-S3-F20-002-01")
  void aDeliveryStampedAfterASlowSetupIsStillDueOnTheTestClock() throws Exception {
    // The test clock was taken before a setup that lasted longer than its one-second margin.
    clock.set(Instant.now().minusSeconds(3));
    Session student = fx.approved("rty-slow");
    String address = emailOf(student.accountId());
    String eventId = allocation(student, "ASG-RTY-SLOW");

    run.deliverDue(50);

    assertThat(delivery(eventId)).containsEntry("status", "SENT");
    assertThat(attempts(eventId)).isEqualTo(1);
    assertThat(NotificationTestConfig.MAIL.sentTo(address)).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  @Tag("AC-S3-F20-002-01")
  void aFailedAttemptIsRetriedOnlyAfterFiveMinutesAndASuccessEndsIt() throws Exception {
    Session student = fx.approved("rty-ok");
    String address = emailOf(student.accountId());
    String eventId = allocation(student, "ASG-RTY-OK");

    NotificationTestConfig.MAIL.failNext(1);
    run.deliverDue(50);
    assertThat(delivery(eventId))
        .containsEntry("status", "PENDING")
        .containsEntry("last_error_class", "CONNECT");
    assertThat(attempts(eventId)).isEqualTo(1);

    clock.advance(Duration.ofMinutes(5).minusSeconds(1));
    run.deliverDue(50);
    assertThat(attempts(eventId)).isEqualTo(1);
    assertThat(NotificationTestConfig.MAIL.sentTo(address)).isEmpty();

    clock.advance(Duration.ofSeconds(1));
    run.deliverDue(50);
    assertThat(delivery(eventId)).containsEntry("status", "SENT");
    assertThat(attempts(eventId)).isEqualTo(2);
    assertThat(NotificationTestConfig.MAIL.sentTo(address)).hasSize(1);
  }

  @Test
  @Tag("AC-S2-F17-005-01")
  @Tag("AC-S2-F17-005-02")
  @Tag("AC-S3-F20-002-01")
  void threeFailedAttemptsAtZeroFiveAndThirtyFiveMinutesPutTheDeliveryInItsTeamsQueue()
      throws Exception {
    Session student = fx.approved("rty-fail");
    String allocation = allocation(student, "ASG-RTY-FAIL");
    String invoice = invoiceReminder(student, "INV-RTY-FAIL");
    NotificationTestConfig.MAIL.failNext(6);

    run.deliverDue(50);
    clock.advance(Duration.ofMinutes(5).minusSeconds(1));
    run.deliverDue(50);
    assertThat(attempts(allocation)).isEqualTo(1);
    clock.advance(Duration.ofSeconds(1));
    run.deliverDue(50);
    assertThat(attempts(allocation)).isEqualTo(2);
    clock.advance(Duration.ofMinutes(30).minusSeconds(1));
    run.deliverDue(50);
    assertThat(attempts(allocation)).isEqualTo(2);
    clock.advance(Duration.ofSeconds(1));
    run.deliverDue(50);

    for (String eventId : List.of(allocation, invoice)) {
      assertThat(delivery(eventId))
          .containsEntry("status", "FAILED")
          .containsEntry("next_attempt_at", null);
      assertThat(attempts(eventId)).isEqualTo(3);
    }
    clock.advance(Duration.ofDays(1));
    run.deliverDue(50);
    assertThat(attempts(allocation)).isEqualTo(3);

    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    assertThat(queueIds("FINANCE", finance))
        .containsOnlyOnce(deliveryId(invoice))
        .doesNotContain(deliveryId(allocation));
    Session accommodation = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    NotificationTestConfig.RESIDENCY_RECORDS_IN_SCOPE.add(
        accommodation.accountId() + ":ASSIGNMENT:ASG-RTY-FAIL");
    assertThat(queueIds("ACCOMMODATION", accommodation))
        .containsOnlyOnce(deliveryId(allocation))
        .doesNotContain(deliveryId(invoice));
  }

  @Test
  @Tag("AC-S2-F17-005-04")
  @Tag("AC-S3-F20-002-01")
  void twoConcurrentRetriesSendOneEmailOfTheSameNoticeAndClearTheEntry() throws Exception {
    Session student = fx.approved("rty-race");
    String address = emailOf(student.accountId());
    String invoice = invoiceReminder(student, "INV-RTY-RACE");
    failForGood(invoice);
    UUID id = deliveryId(invoice);
    long notices = noticesOf(student.accountId());
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    ConcurrentLinkedQueue<String> statuses = new ConcurrentLinkedQueue<>();
    Runnable retry =
        () -> {
          try {
            MockHttpServletResponse response =
                post("/api/notice-failures/" + id + "/retry", finance, null);
            assertThat(response.getStatus()).isEqualTo(200);
            statuses.add(data(response).get("status").asText());
          } catch (Exception e) {
            throw new IllegalStateException(e);
          }
        };

    Race.run(retry, retry);
    catchUp();
    run.deliverDue(50);
    run.deliverDue(50);

    assertThat(statuses).containsExactlyInAnyOrder("PENDING", "PENDING");
    assertThat(NotificationTestConfig.MAIL.sentTo(address)).hasSize(1);
    assertThat(delivery(invoice)).containsEntry("status", "SENT");
    assertThat(deliveryId(invoice)).isEqualTo(id);
    assertThat(noticesOf(student.accountId())).isEqualTo(notices);
    assertThat(queueIds("FINANCE", finance)).doesNotContain(id);
    JsonNode again = data(post("/api/notice-failures/" + id + "/retry", finance, null));
    assertThat(again.get("status").asText()).isEqualTo("SENT");
  }

  @Test
  @Tag("AC-S2-F17-005-04")
  @Tag("AC-S3-F20-002-01")
  void aFailedStaffRetryMakesOneAttemptAndReturnsToTheQueue() throws Exception {
    Session student = fx.approved("rty-again");
    String invoice = invoiceReminder(student, "INV-RTY-AGAIN");
    failForGood(invoice);
    Session finance = fx.staff(RoleCode.FINANCE_STAFF);
    UUID id = deliveryId(invoice);

    assertThat(post("/api/notice-failures/" + id + "/retry", finance, null).getStatus())
        .isEqualTo(200);
    catchUp();
    NotificationTestConfig.MAIL.failNext(1);
    run.deliverDue(50);
    clock.advance(Duration.ofDays(1));
    run.deliverDue(50);

    assertThat(delivery(invoice)).containsEntry("status", "FAILED");
    assertThat(attempts(invoice)).isEqualTo(4);
    assertThat(queueIds("FINANCE", finance)).containsOnlyOnce(id);
  }

  private String allocation(Session student, String ref) {
    String eventId =
        NotificationTestConfig.RESIDENCY.publish(
            "ROOM_ALLOCATED", student.accountId(), "ASSIGNMENT", ref);
    pollAll();
    catchUp();
    return eventId;
  }

  /**
   * Moves the test clock up to the latest {@code next_attempt_at} that a Spring bean stamped with
   * the real clock, never back. Only this test's deliveries are pending (see the set-up).
   */
  private void catchUp() {
    OffsetDateTime latest =
        jdbc.queryForObject(
            "SELECT max(next_attempt_at) FROM notice_delivery WHERE status = 'PENDING'",
            OffsetDateTime.class);
    if (latest != null && latest.toInstant().isAfter(clock.instant())) {
      clock.set(latest.toInstant());
    }
  }

  private String invoiceReminder(Session student, String invoice) {
    String eventId = invoice + ":" + NoticeKind.REMINDER_BEFORE_DUE.name();
    Instant now = clock.instant().minusSeconds(1);
    List<UUID> created =
        noticeWrites.createIfAbsent(
            List.of(
                new Notice(
                    UUID.randomUUID(),
                    student.accountId(),
                    NoticeSource.REMINDER,
                    eventId,
                    NoticeKind.REMINDER_BEFORE_DUE,
                    "INVOICE",
                    invoice,
                    Optional.empty(),
                    OwningTeam.FINANCE,
                    now,
                    now,
                    Optional.empty())));
    noticeWrites.createDeliveries(created, now);
    return eventId;
  }

  private void failForGood(String eventId) {
    jdbc.update(
        "UPDATE notice_delivery SET status = 'FAILED', attempts = 3, next_attempt_at = NULL,"
            + " last_error_class = 'CONNECT'"
            + " WHERE notice_id = (SELECT id FROM notice WHERE source_event_id = ?)",
        eventId);
  }

  private List<UUID> queueIds(String team, Session staff) throws Exception {
    List<UUID> ids = new ArrayList<>();
    int page = 0;
    JsonNode body;
    do {
      body = data(get("/api/notice-failures?team=" + team + "&size=100&page=" + page, staff));
      body.get("items").forEach(item -> ids.add(UUID.fromString(item.get("id").asText())));
      page++;
    } while (page < body.get("totalPages").asInt());
    return ids;
  }

  private Map<String, Object> delivery(String eventId) {
    return jdbc.queryForMap(
        "SELECT d.* FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
            + " WHERE n.source_event_id = ?",
        eventId);
  }

  private int attempts(String eventId) {
    return ((Number) delivery(eventId).get("attempts")).intValue();
  }

  private UUID deliveryId(String eventId) {
    return (UUID) delivery(eventId).get("id");
  }
}
