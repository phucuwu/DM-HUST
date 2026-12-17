package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.support.Race;

/** S2-F17 T012, quickstart wave 1 scenarios 2 and 6, on real PostgreSQL. */
class NoticeConcurrencyIT extends NotificationIT {

  private static final int RUNS = 20;

  @Test
  @Tag("AC-S2-F17-001-02")
  void anOutcomeReadAgainStillGivesOneNotice() {
    UUID owner = UUID.randomUUID();
    NotificationTestConfig.APPLICATIONS.publish(
        "APPLICATION_APPROVED", owner, "APPLICATION", "APP-AGAIN");
    pollAll();
    for (int i = 0; i < 3; i++) {
      // as after a crash between insert and position update: the same event is read again
      jdbc.update(
          "UPDATE notification_feed_position SET last_position = last_position - 1"
              + " WHERE source = 'APPLICATION'");
      pollAll();
    }

    assertThat(noticesOf(owner)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F17-001-02")
  void twoPollersStartedTogetherCreateOneNotice() {
    for (int run = 0; run < RUNS; run++) {
      UUID owner = UUID.randomUUID();
      NotificationTestConfig.RESIDENCY.publish("ROOM_ALLOCATED", owner, "ASSIGNMENT", "R-" + run);

      // Race.run rethrows any failure, so a deadlock (40P01) or lock timeout fails the test.
      Race.run(
          () -> notices.poll(NoticeSource.RESIDENCY, ManageNoticeHandler.BATCH),
          () -> notices.poll(NoticeSource.RESIDENCY, ManageNoticeHandler.BATCH));

      assertThat(noticesOf(owner)).as("run %d", run).isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F17-001-06")
  void outcomesCommittedWhileStoppedAreAllNotifiedOnceAfterRestart() {
    UUID owner = UUID.randomUUID();
    Set<String> published = new HashSet<>();
    for (int i = 0; i < 50; i++) {
      published.add(
          NotificationTestConfig.APPLICATIONS.publish(
              "APPLICATION_REJECTED", owner, "APPLICATION", "APP-" + i));
    }

    notices.poll(NoticeSource.APPLICATION, 20); // stopped after one batch
    pollAll(); // restarted
    pollAll(); // and again

    List<String> created =
        jdbc.queryForList(
            "SELECT source_event_id FROM notice WHERE recipient_account_id = ?",
            String.class,
            owner);
    assertThat(created).hasSize(50).doesNotHaveDuplicates();
    assertThat(new HashSet<>(created)).isEqualTo(published);
  }
}
