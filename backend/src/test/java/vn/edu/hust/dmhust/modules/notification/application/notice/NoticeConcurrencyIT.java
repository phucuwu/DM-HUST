package vn.edu.hust.dmhust.modules.notification.application.notice;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.notification.domain.Notice;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.NoticeWriteRepository;
import vn.edu.hust.dmhust.modules.notification.support.NotificationIT;
import vn.edu.hust.dmhust.modules.notification.support.NotificationTestConfig;
import vn.edu.hust.dmhust.support.Race;

/** S2-F17 T012, quickstart wave 1 scenarios 2 and 6, on real PostgreSQL. */
class NoticeConcurrencyIT extends NotificationIT {

  private static final int RUNS = 20;

  @Autowired private NoticeWriteRepository writes;

  @Test
  @Tag("AC-S2-F17-001-02")
  void largeBatchReturnsOnlyNewIdsInFirstOccurrenceOrder() {
    UUID owner = UUID.randomUUID();
    Notice existing = application(owner, "existing");
    writes.createIfAbsent(List.of(existing));
    writes.markRead(existing.id(), owner, Instant.now());

    List<Notice> input = new ArrayList<>();
    List<UUID> expected = new ArrayList<>();
    for (int i = 0; i < 405; i++) {
      Notice notice = application(owner, "event-" + i);
      input.add(notice);
      expected.add(notice.id());
    }
    input.add(1, application(owner, "event-0"));
    input.add(2, input.getFirst());
    input.add(200, application(owner, "existing"));
    input.add(application(owner, "event-0"));

    assertThat(writes.createIfAbsent(List.of())).isEmpty();
    assertThat(writes.createIfAbsent(input)).containsExactlyElementsOf(expected);
    assertThat(writes.createIfAbsent(input)).isEmpty();
    assertThat(noticesOf(owner)).isEqualTo(406);
    assertThat(
            jdbc.queryForObject(
                "SELECT read_at IS NOT NULL FROM notice WHERE id = ?",
                Boolean.class,
                existing.id()))
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F17-001-02")
  void concurrentBatchesReturnTheSharedEventOnlyToItsWinner() {
    UUID owner = UUID.randomUUID();
    Notice first = application(owner, "first");
    Notice shared = application(owner, "shared");
    Notice replay = application(owner, "shared");
    Notice last = application(owner, "last");
    List<UUID> left = new ArrayList<>();
    List<UUID> right = new ArrayList<>();

    // Bypass the poller's position lock so the two inserts compete on the unique key.
    Race.run(
        () -> left.addAll(writes.createIfAbsent(List.of(first, shared))),
        () -> right.addAll(writes.createIfAbsent(List.of(replay, last))));

    UUID winner =
        jdbc.queryForObject(
            "SELECT id FROM notice WHERE recipient_account_id = ? AND source_event_id = 'shared'",
            UUID.class,
            owner);
    assertThat(winner).isIn(shared.id(), replay.id());
    if (shared.id().equals(winner)) {
      assertThat(left).containsExactly(first.id(), shared.id());
      assertThat(right).containsExactly(last.id());
    } else {
      assertThat(left).containsExactly(first.id());
      assertThat(right).containsExactly(replay.id(), last.id());
    }
    assertThat(noticesOf(owner)).isEqualTo(3);
  }

  private static Notice application(UUID owner, String event) {
    Instant now = Instant.now();
    return new Notice(
        UUID.randomUUID(),
        owner,
        NoticeSource.APPLICATION,
        event,
        NoticeKind.APPLICATION_APPROVED,
        "APPLICATION",
        event,
        Optional.empty(),
        OwningTeam.ACCOMMODATION,
        now,
        now,
        Optional.empty());
  }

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
