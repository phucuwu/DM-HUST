package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.application.domain.AppealDeadline;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.notification.application.delivery.ManageDeliveryHandler;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.NoticeEmailText;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.DeliveryWriteRepository;
import vn.edu.hust.dmhust.modules.notification.support.FeedPositionPin;
import vn.edu.hust.dmhust.modules.notification.support.RecordingMailPort;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.Race;

/**
 * 2.08's notices from B's real 2.04 feed ({@code ApplicationOutcomeFeedAdapter}): the outcomes are
 * written by B's real review and appeal commands over HTTP, and read by 2.08's real poller. These
 * are the cross-owner checks of S2-F17 contracts N-01 and N-02 for the APPLICATION source, which
 * {@code NotificationTestConfig}'s double stands in for elsewhere.
 */
class ApplicationNoticeIT extends ApplicationWebIT {

  @Autowired private ManageNoticeHandler notices;
  @Autowired private ApplicationOutcomeFeed feed;
  @Autowired private DeliveryWriteRepository deliveryWrites;
  @Autowired private AccountDirectory directory;
  @Autowired private AccountStatusQuery accounts;
  @Autowired private NoticeEmailText texts;
  @Autowired private PlatformTransactionManager transactions;

  private long head() {
    return count("SELECT coalesce(max(position), 0) FROM application_outcome");
  }

  @Test
  @Tag("AC-S2-F17-001-01")
  @Tag("AC-S2-F17-001-04")
  @Tag("AC-S2-F17-001-06")
  void eachDecisionNotifiesOnlyItsOwnerOnceInB2sOrderAfterAStop() {
    long head = head();
    try (FeedPositionPin pin = FeedPositionPin.at(jdbc, NoticeSource.APPLICATION, head)) {
      // 2.08 is stopped while B's commands commit
      var staff = HousingPrincipals.ACCOMMODATION_STAFF.auth();
      Student first = eligibleStudent();
      Response approved = submitted(first, openIntake());
      assertThat(approve(approved.id(), revision(approved), 0, 0).status()).isEqualTo(200);
      Appealed upheld = appealed(openIntake());
      assertThat(uphold(staff, upheld.appeal(), 0, 0).status()).isEqualTo(200);
      Appealed dismissed = appealed(openIntake());
      assertThat(dismiss(staff, dismissed.appeal(), "Không đủ").status()).isEqualTo(200);
      Student waiting = eligibleStudent();
      submitted(waiting, openIntake()); // submitted, not decided: no outcome
      List<String> fed =
          feed.readAfter(head, 100).events().stream().map(OutcomeEvent::eventId).toList();

      // it resumes, one outcome per poll
      List<String> appeared = new ArrayList<>();
      while (notices.poll(NoticeSource.APPLICATION, 1) > 0) {
        appeared.addAll(newNotices(head, appeared));
      }

      assertThat(fed).hasSize(5);
      assertThat(appeared).as("in B's order, each once").containsExactlyElementsOf(fed);
      assertThat(pin.position()).isEqualTo(head());
      assertThat(noticesOf(first.id()))
          .containsExactly("APPLICATION_APPROVED|APPLICATION|" + approved.id());
      // the appeal decision is a new notice on the appeal; the rejection's notice stays
      assertThat(noticesOf(upheld.student().id()))
          .containsExactly(
              "APPLICATION_REJECTED|APPLICATION|" + upheld.application(),
              "APPEAL_DECIDED|APPEAL|" + upheld.appeal());
      assertThat(noticesOf(dismissed.student().id()))
          .containsExactly(
              "APPLICATION_REJECTED|APPLICATION|" + dismissed.application(),
              "APPEAL_DECIDED|APPEAL|" + dismissed.appeal());
      assertThat(noticesOf(waiting.id())).as("any other outcome creates none").isEmpty();
      assertThat(recipientsOf(fed))
          .as("no other account receives them")
          .hasSize(fed.size())
          .containsOnly(first.id(), upheld.student().id(), dismissed.student().id());
    }
  }

  @Test
  @Tag("AC-S2-F17-001-02")
  void anOutcomeReadAgainOrByTwoPollersKeepsOneNoticeAndItsReadState() {
    long head = head();
    try (FeedPositionPin pin = FeedPositionPin.at(jdbc, NoticeSource.APPLICATION, head)) {
      Student student = eligibleStudent();
      Response s = submitted(student, openIntake());
      assertThat(approve(s.id(), revision(s), 0, 0).status()).isEqualTo(200);
      notices.poll(NoticeSource.APPLICATION, 10);
      UUID notice =
          jdbc.queryForObject(
              "SELECT id FROM notice WHERE source = 'APPLICATION' AND recipient_account_id = ?",
              UUID.class,
              student.id());
      assertThat(
              call(HttpMethod.POST, "/api/me/notices/" + notice + "/read", null, student.auth())
                  .status())
          .isEqualTo(204);
      Object readAt =
          jdbc.queryForObject("SELECT read_at FROM notice WHERE id = ?", Object.class, notice);

      for (int i = 0; i < 3; i++) {
        pin.rewindTo(head); // as after a crash before the position was saved, or a restart
        if (i == 2) {
          Race.run(
              () -> notices.poll(NoticeSource.APPLICATION, 10),
              () -> notices.poll(NoticeSource.APPLICATION, 10));
        } else {
          notices.poll(NoticeSource.APPLICATION, 10);
        }
      }

      assertThat(noticesOf(student.id())).hasSize(1);
      assertThat(
              jdbc.queryForObject("SELECT read_at FROM notice WHERE id = ?", Object.class, notice))
          .as("its read state is kept")
          .isNotNull()
          .isEqualTo(readAt);
    }
  }

  @Test
  @Tag("AC-S2-F17-001-03")
  void noticesAndFailedDeliveriesLeaveTheRejectionAndItsAppealPeriodUnchanged() throws Exception {
    long head = head();
    try (FeedPositionPin pin = FeedPositionPin.at(jdbc, NoticeSource.APPLICATION, head)) {
      Student student = eligibleStudent();
      Response s = submitted(student, openIntake());
      assertThat(reject(s.id(), revision(s), "Thiếu giấy tờ").status()).isEqualTo(200);
      Map<String, Object> review =
          jdbc.queryForMap("SELECT * FROM application_review WHERE application_id = ?", s.id());
      assertThat(review.get("appeal_open_until"))
          .as("the appeal period runs from the recorded rejection")
          .isEqualTo(
              java.sql.Timestamp.from(
                  AppealDeadline.openUntil(
                      ((java.sql.Timestamp) review.get("decided_at")).toInstant(),
                      new BusinessCalendar(Clock.fixed(NOW, ZoneOffset.UTC)))));
      Map<String, Object> before = b2State(s.id());

      notices.poll(NoticeSource.APPLICATION, 10);
      failEveryAttempt(student.id());

      assertThat(b2State(s.id())).as("B's records are unchanged by 2.08").isEqualTo(before);
      assertThat(fileAppeal(student, s.id(), "Tôi có giấy tờ").status())
          .as("the appeal is still in time")
          .isEqualTo(201);

      // 2.08 holds its APPLICATION position, as a poll does; B's command does not wait for it
      Student other = eligibleStudent();
      Response next = submitted(other, openIntake());
      Response decided =
          whileLocked(
              "SELECT last_position FROM notification_feed_position"
                  + " WHERE source = 'APPLICATION' FOR UPDATE",
              () -> approve(next.id(), revision(next), 0, 0));
      assertThat(decided.status()).isEqualTo(200);
      assertThat(pin.position()).isEqualTo(head + 1);
    }
  }

  /** Every delivery of the student's notices fails three times, so each ends FAILED. */
  private void failEveryAttempt(UUID student) {
    jdbc.update(
        "UPDATE notice_delivery SET status = 'SUPPRESSED', next_attempt_at = NULL"
            + " WHERE status = 'PENDING' AND notice_id NOT IN"
            + " (SELECT id FROM notice WHERE recipient_account_id = ?)",
        student);
    RecordingMailPort mail = new RecordingMailPort();
    mail.failNext(100);
    MutableClock clock = new MutableClock(NOW.plusSeconds(1));
    ManageDeliveryHandler run =
        new ManageDeliveryHandler(
            deliveryWrites,
            directory,
            accounts,
            texts,
            mail,
            clock,
            new BusinessCalendar(clock),
            transactions,
            Duration.ofMinutes(5),
            100);
    for (Duration step :
        List.of(Duration.ZERO, Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofDays(1))) {
      clock.advance(step);
      run.deliverDue(50);
    }
    assertThat(
            jdbc.queryForList(
                "SELECT d.status FROM notice_delivery d JOIN notice n ON n.id = d.notice_id"
                    + " WHERE n.recipient_account_id = ?",
                String.class,
                student))
        .isNotEmpty()
        .containsOnly("FAILED");
  }

  private Map<String, Object> b2State(UUID application) {
    return Map.of(
        "application",
        jdbc.queryForMap("SELECT * FROM accommodation_application WHERE id = ?", application),
        "reviews",
        jdbc.queryForList(
            "SELECT * FROM application_review WHERE application_id = ? ORDER BY decided_at",
            application),
        "outcomes",
        jdbc.queryForList(
            "SELECT * FROM application_outcome WHERE record_ref = ? ORDER BY position",
            application.toString()));
  }

  private List<String> newNotices(long head, List<String> known) {
    return jdbc
        .queryForList(
            "SELECT n.source_event_id FROM notice n JOIN application_outcome o"
                + " ON o.event_id::text = n.source_event_id"
                + " WHERE n.source = 'APPLICATION' AND o.position > ? ORDER BY o.position",
            String.class,
            head)
        .stream()
        .filter(id -> !known.contains(id))
        .toList();
  }

  private List<String> noticesOf(UUID student) {
    return jdbc.queryForList(
        "SELECT n.kind || '|' || n.record_type || '|' || n.record_ref FROM notice n"
            + " JOIN application_outcome o ON o.event_id::text = n.source_event_id"
            + " WHERE n.source = 'APPLICATION' AND n.recipient_account_id = ? ORDER BY o.position",
        String.class,
        student);
  }

  private List<UUID> recipientsOf(List<String> eventIds) {
    return jdbc.queryForList(
        "SELECT recipient_account_id FROM notice WHERE source = 'APPLICATION'"
            + " AND source_event_id = ANY (?::varchar[])",
        UUID.class,
        (Object) eventIds.toArray(String[]::new));
  }

  /**
   * Runs {@code action} while another transaction holds the row lock {@code lockSql} takes, and
   * fails when it does not finish within five seconds: it waited for that lock.
   */
  private <T> T whileLocked(String lockSql, Callable<T> action) throws Exception {
    CountDownLatch held = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<?> holder =
          pool.submit(() ->
              new TransactionTemplate(transactions)
                  .executeWithoutResult(status -> {
                    jdbc.queryForList(lockSql);
                    held.countDown();
                    try {
                      release.await(30, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                      Thread.currentThread().interrupt();
                    }
                  }));
      assertThat(held.await(10, TimeUnit.SECONDS)).as("the lock is held").isTrue();
      T value = pool.submit(action).get(5, TimeUnit.SECONDS);
      release.countDown();
      holder.get(10, TimeUnit.SECONDS);
      return value;
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }
}
