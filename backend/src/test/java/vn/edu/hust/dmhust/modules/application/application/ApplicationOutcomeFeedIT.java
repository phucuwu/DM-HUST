package vn.edu.hust.dmhust.modules.application.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.application.application.review.ManageReviewHandler;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationOutcome;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.application.support.Race;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomePage;

/** S2-F13 T102: the outcomes 2.08 reads (notification-producer r1 §3). */
class ApplicationOutcomeFeedIT extends ApplicationWebIT {

  @Autowired private ApplicationOutcomeFeed feed;
  @Autowired private ManageReviewHandler reviews;
  @Autowired private ApplicationWriteRepository applications;
  @Autowired private PlatformTransactionManager transactions;

  private long head() {
    return count("SELECT coalesce(max(position), 0) FROM application_outcome");
  }

  private static void isEvent(
      OutcomeEvent e, String kind, UUID student, String type, UUID record, Instant at) {
    assertThat(e.kind()).isEqualTo(kind);
    assertThat(e.studentAccountId()).isEqualTo(student);
    assertThat(e.recordType()).isEqualTo(type);
    assertThat(e.recordRef()).isEqualTo(record.toString());
    assertThat(e.recordedAt()).isEqualTo(at);
    assertThat(e.correctsEventId()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F13-009-04")
  void eachReviewAndAppealDecisionIsOneEventWithItsDecisionTime() {
    var staff = HousingPrincipals.ACCOMMODATION_STAFF.auth();
    long start = head();
    Student first = eligibleStudent();
    Response approved = submitted(first, openIntake());
    approve(approved.id(), 1, 0, 1);
    Appealed upheld = appealed(openIntake());
    uphold(staff, upheld.appeal(), 0, 0);
    Appealed dismissed = appealed(openIntake());
    dismiss(staff, dismissed.appeal(), "Không đủ");

    List<OutcomeEvent> events = feed.readAfter(start, 100).events();

    assertThat(events).hasSize(5);
    isEvent(events.get(0), "APPLICATION_APPROVED", first.id(), "APPLICATION", approved.id(), NOW);
    UUID a = upheld.student().id();
    isEvent(events.get(1), "APPLICATION_REJECTED", a, "APPLICATION", upheld.application(), NOW);
    isEvent(events.get(2), "APPEAL_DECIDED", a, "APPEAL", upheld.appeal(), NOW);
    UUID b = dismissed.student().id();
    isEvent(events.get(3), "APPLICATION_REJECTED", b, "APPLICATION", dismissed.application(), NOW);
    isEvent(events.get(4), "APPEAL_DECIDED", b, "APPEAL", dismissed.appeal(), NOW);
    assertThat(events).extracting(OutcomeEvent::eventId).doesNotHaveDuplicates();
  }

  @Test
  @Tag("AC-S2-F13-009-04")
  void theAutomaticRejectionIsOneEventAtTheReviewDeadline() {
    UUID intake = openIntake();
    Student student = eligibleStudent();
    Response s = submitted(student, intake);
    Instant deadline = NOW.minusSeconds(86_400);
    closeWindow(intake, NOW.minusSeconds(8 * 86_400), deadline);
    long start = head();
    while (reviews.rejectOverdue(100) == 100) {
      // drain
    }

    List<OutcomeEvent> own =
        feed.readAfter(start, 1_000).events().stream()
            .filter(e -> e.recordRef().equals(s.id().toString()))
            .toList();

    assertThat(own).hasSize(1);
    isEvent(own.getFirst(), "APPLICATION_REJECTED", student.id(), "APPLICATION", s.id(), deadline);
  }

  @Test
  @Tag("AC-S2-F13-009-04")
  void aRefusedOrRolledBackDecisionLeavesNoEventAndNoGap() {
    Student student = eligibleStudent();
    Response s = submitted(student, openIntake());
    long start = head();
    approve(s.id(), 7, 0, 0);
    reject(s.id(), 1, " ");
    new TransactionTemplate(transactions)
        .executeWithoutResult(status -> {
          applications.createOutcomes(List.of(outcome(student.id())));
          status.setRollbackOnly();
        });
    assertThat(feed.readAfter(start, 10).events()).isEmpty();

    approve(s.id(), 1, 0, 0);

    assertThat(feed.readAfter(start, 10).events())
        .extracting(OutcomeEvent::position)
        .containsExactly(start + 1);
  }

  @Test
  @Tag("AC-S2-F13-009-04")
  void aPageIsAscendingAndLimitedAndNamesItsHighestPosition() {
    long start = head();
    record(3);

    OutcomePage page = feed.readAfter(start, 2);
    assertThat(page.events())
        .extracting(OutcomeEvent::position)
        .containsExactly(start + 1, start + 2);
    assertThat(page.highestPosition()).isEqualTo(start + 2);
    assertThat(feed.readAfter(start + 2, 2).highestPosition()).isEqualTo(start + 3);

    OutcomePage end = feed.readAfter(start + 3, 2);
    assertThat(end.events()).isEmpty();
    assertThat(end.highestPosition()).isEqualTo(start + 3);
    assertThatThrownBy(() -> feed.readAfter(-1, 1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> feed.readAfter(0, 0)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F13-009-04")
  void concurrentDecisionsGetGaplessPositions() throws Exception {
    long start = head();
    int rounds = 25;
    List<Callable<Boolean>> writers = new ArrayList<>();
    for (int writer = 0; writer < 2; writer++) {
      writers.add(() -> {
        for (int round = 0; round < rounds; round++) {
          record(1 + round % 2);
        }
        return true;
      });
    }

    Race.run(writers);

    int written = 2 * (13 + 2 * 12);
    assertThat(feed.readAfter(start, 1_000).events())
        .extracting(OutcomeEvent::position)
        .containsExactlyElementsOf(
            LongStream.rangeClosed(start + 1, start + written).boxed().toList());
  }

  private void record(int events) {
    List<ApplicationOutcome> batch = new ArrayList<>();
    for (int i = 0; i < events; i++) {
      batch.add(outcome(UUID.randomUUID()));
    }
    new TransactionTemplate(transactions)
        .executeWithoutResult(status -> applications.createOutcomes(batch));
  }

  private static ApplicationOutcome outcome(UUID student) {
    return new ApplicationOutcome(
        UUID.randomUUID(),
        ApplicationOutcome.Kind.APPLICATION_APPROVED,
        student,
        UUID.randomUUID(),
        NOW);
  }
}
