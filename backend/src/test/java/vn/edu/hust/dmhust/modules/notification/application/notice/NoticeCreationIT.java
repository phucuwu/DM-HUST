package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.support.FakeOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/** S2-F17 T011, quickstart wave 1 scenarios 1, 3 and 4. Recipients are synthetic ids. */
class NoticeCreationIT extends NotificationIT {

  @Test
  @Tag("AC-S2-F17-001-01")
  void missingFeedsSkipLocksUntilRegistered() {
    var beans = new DefaultListableBeanFactory();
    var locks = mock(SingleRunJobs.class);
    var jobs = new NoticeFeedJobs(notices, locks, beans, false);
    jobs.pollApplications();
    jobs.pollResidency();
    verifyNoInteractions(locks);

    beans.registerSingleton(
        "applications", (ApplicationOutcomeFeed) NotificationTestConfig.APPLICATIONS::readAfter);
    jobs.pollApplications();
    jobs.pollResidency();
    verify(locks).runOnce(eq("notification.poll.APPLICATION"), any(Runnable.class));
    verifyNoMoreInteractions(locks);
  }

  @Test
  @Tag("AC-S2-F17-001-01")
  void scheduledFeedsDrainFullBatchesAndDeliverBothSources(
      @Autowired ListableBeanFactory beans, @Autowired SingleRunJobs locks) {
    var jobs = new NoticeFeedJobs(notices, locks, beans, false);
    UUID owner = UUID.randomUUID();
    for (int i = 0; i < ManageNoticeHandler.BATCH; i++) {
      NotificationTestConfig.APPLICATIONS.publish(
          "APPLICATION_WITHDRAWN", owner, "APPLICATION", "APP-" + i);
    }
    NotificationTestConfig.APPLICATIONS.publish(
        "APPLICATION_APPROVED", owner, "APPLICATION", "APP-LAST");
    NotificationTestConfig.RESIDENCY.publish("ROOM_ALLOCATED", owner, "ASSIGNMENT", "ASG-FIRST");
    jobs.pollApplications();
    jobs.pollResidency();
    assertThat(noticesOf(owner)).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F17-001-01")
  void everyKindOfBAndDGivesOneNoticeForItsOwnerOnly() {
    UUID owner = UUID.randomUUID();
    UUID other = UUID.randomUUID();
    FakeOutcomeFeed b = NotificationTestConfig.APPLICATIONS;
    FakeOutcomeFeed d = NotificationTestConfig.RESIDENCY;
    for (String kind : List.of("APPLICATION_APPROVED", "APPLICATION_REJECTED", "APPEAL_DECIDED")) {
      b.publish(kind, owner, "APPLICATION", "APP-" + kind);
    }
    for (String kind :
        List.of(
            "ROOM_ALLOCATED",
            "ROOM_TRANSFERRED",
            "ASSIGNMENT_CANCELLED",
            "CANCELLATION_REQUEST_DECIDED")) {
      d.publish(kind, owner, "ASSIGNMENT", "ASG-" + kind);
    }
    b.publish("APPLICATION_WITHDRAWN", owner, "APPLICATION", "APP-OTHER");

    pollAll();

    assertThat(noticesOf(owner)).isEqualTo(7);
    assertThat(noticesOf(other)).isZero();
    List<String> kinds =
        jdbc.queryForList(
            "SELECT kind FROM notice WHERE recipient_account_id = ?", String.class, owner);
    assertThat(kinds)
        .containsExactlyInAnyOrder(
            "APPLICATION_APPROVED",
            "APPLICATION_REJECTED",
            "APPEAL_DECIDED",
            "ROOM_ALLOCATED",
            "ROOM_TRANSFERRED",
            "ASSIGNMENT_CANCELLED",
            "CANCELLATION_REQUEST_DECIDED");
  }

  @Test
  @Tag("AC-S2-F17-001-03")
  void aNoticeKeepsTheRecordedTimeOfItsOutcome() {
    UUID owner = UUID.randomUUID();
    String eventId =
        NotificationTestConfig.APPLICATIONS.publish(
            "APPLICATION_REJECTED", owner, "APPLICATION", "APP-TIME");

    pollAll();

    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT outcome_recorded_at, created_at, owning_team FROM notice"
                + " WHERE source_event_id = ?",
            eventId);
    Instant recorded = ((Timestamp) row.get("outcome_recorded_at")).toInstant();
    assertThat(recorded).isBefore(((Timestamp) row.get("created_at")).toInstant());
    assertThat(recorded).isAfter(Instant.parse("2026-12-01T03:00:00Z"));
    assertThat(row.get("owning_team")).isEqualTo("ACCOMMODATION");
  }

  @Test
  @Tag("AC-S2-F17-001-04")
  void aCorrectionIsANewNoticeAndTheEarlierOneStays() {
    UUID owner = UUID.randomUUID();
    String first =
        NotificationTestConfig.RESIDENCY.publish("ROOM_ALLOCATED", owner, "ASSIGNMENT", "ASG-1");
    pollAll();
    String correction =
        NotificationTestConfig.RESIDENCY.publishCorrection(
            "ROOM_TRANSFERRED", owner, "ASSIGNMENT", "ASG-2", first);

    pollAll();

    assertThat(noticesOf(owner)).isEqualTo(2);
    assertThat(
            jdbc.queryForObject(
                "SELECT corrects_event_id FROM notice WHERE source_event_id = ?",
                String.class,
                correction))
        .isEqualTo(first);
  }
}
