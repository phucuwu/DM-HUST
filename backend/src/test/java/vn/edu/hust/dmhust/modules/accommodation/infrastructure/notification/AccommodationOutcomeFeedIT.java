package vn.edu.hust.dmhust.modules.accommodation.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.AssignmentOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentOutcome;
import vn.edu.hust.dmhust.modules.accommodation.domain.OutcomeType;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.AssignmentOutcomeWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomePage;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;
import vn.edu.hust.dmhust.modules.notification.support.FeedPositionPin;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * D's 2.05 outcome feed for 2.08 (S2-F14 T085 to T088, AC-S2-F14-009-04), implemented by A under
 * S2-F17 record 22 D-2 with the mapping of S2-F14 record 26 Q13-A-2 and Q13-A-3. Every outcome here
 * is written by D's real commands, except in the rollback and race tests, which call D's real
 * outcome writer directly; the notices are created by 2.08's real poller, so these are the
 * cross-owner checks of S2-F17 contracts N-01 and N-02 for the RESIDENCY source.
 */
class AccommodationOutcomeFeedIT extends ResidencyIT {

  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);

  @Autowired private AccommodationOutcomeFeed feed;
  @Autowired private ManageNoticeHandler notices;
  @Autowired private AssignmentOutcomeWriteRepository outcomeWriter;
  @Autowired private AssignmentOutcomeReadRepository stored;

  private long head() {
    return jdbc.queryForObject(
        "SELECT coalesce(max(sequence), 0) FROM assignment_outcome", Long.class);
  }

  /** One decided, one rejected, one staff-cancelled, one moved assignment, in that order. */
  private record Story(
      UUID approved,
      UUID approvedRequest,
      UUID rejected,
      UUID rejectedRequest,
      UUID moved,
      UUID created,
      UUID move) {}

  private Story story() {
    UUID approved = allocated(room);
    UUID approvedRequest = request(approved);
    asStaff(staff, () -> cancellations.approve(approvedRequest, "Fine"));
    UUID rejected = allocated(room);
    UUID rejectedRequest = request(rejected);
    asStaff(staff, () -> cancellations.reject(rejectedRequest, null));
    cancel(rejected);
    UUID moved = resident(room);
    UUID target = room(1);
    Instant move = hanoi(MAR_1, 14);
    clock.set(move.plus(Duration.ofHours(1)));
    UUID created = transfer(moved, target, move).created().assignment().id();
    UUID transferEvent = event(created, "TRANSFERRED_IN");
    return new Story(
        approved, approvedRequest, rejected, rejectedRequest, moved, created, transferEvent);
  }

  private static void isEvent(
      OutcomeEvent e, String kind, UUID student, String recordType, UUID recordRef) {
    assertThat(e.kind()).isEqualTo(kind);
    assertThat(e.studentAccountId()).isEqualTo(student);
    assertThat(e.recordType()).isEqualTo(recordType);
    assertThat(e.recordRef()).isEqualTo(recordRef.toString());
    assertThat(e.correctsEventId()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  @Tag("AC-S2-F17-001-01")
  void theFourNotifiedOutcomesAreSentWithTheirLinksAndTheOthersAreSkipped() {
    long head = head();
    Story s = story();

    OutcomePage page = feed.readAfter(head, 100);

    List<OutcomeEvent> events = page.events();
    assertThat(events).hasSize(7);
    isEvent(
        events.get(0), "ROOM_ALLOCATED", studentOf(s.approved()), "ROOM_ASSIGNMENT", s.approved());
    isEvent(
        events.get(1),
        "CANCELLATION_REQUEST_DECIDED",
        studentOf(s.approved()),
        "CANCELLATION_REQUEST",
        s.approvedRequest());
    isEvent(
        events.get(2), "ROOM_ALLOCATED", studentOf(s.rejected()), "ROOM_ASSIGNMENT", s.rejected());
    isEvent(
        events.get(3),
        "CANCELLATION_REQUEST_DECIDED",
        studentOf(s.rejected()),
        "CANCELLATION_REQUEST",
        s.rejectedRequest());
    isEvent(
        events.get(4),
        "ASSIGNMENT_CANCELLED",
        studentOf(s.rejected()),
        "ROOM_ASSIGNMENT",
        s.rejected());
    isEvent(events.get(5), "ROOM_ALLOCATED", studentOf(s.moved()), "ROOM_ASSIGNMENT", s.moved());
    isEvent(events.get(6), "ROOM_TRANSFERRED", studentOf(s.moved()), "RESIDENCY_EVENT", s.move());
    // a move links to its transfer event (record 34), the event of its outcome
    assertThat(events.get(6).eventId()).isEqualTo(s.move().toString());
    // the approved request is one event: no ASSIGNMENT_CANCELLED for it (DR-30, record 11 X-2)
    assertThat(outcomes(s.approved())).containsExactly("ALLOCATED", "CANCELLATION_DECIDED");
    // CHECKED_IN of the moved student is read but not sent; the page ends after the last row
    assertThat(outcomes(s.moved())).containsExactly("ALLOCATED", "CHECKED_IN");
    assertThat(page.highestPosition()).isEqualTo(head());
    assertThat(events).extracting(OutcomeEvent::position).isSorted().doesNotHaveDuplicates();
    for (OutcomeEvent e : events) {
      Map<String, Object> row =
          jdbc.queryForMap(
              "SELECT event_id, recorded_at FROM assignment_outcome WHERE sequence = ?",
              e.position());
      assertThat(e.eventId()).isEqualTo(row.get("event_id").toString());
      assertThat(e.recordedAt())
          .isEqualTo(((java.sql.Timestamp) row.get("recorded_at")).toInstant());
    }
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  void aPageIsLimitedAscendingAndEndsAtTheLastRowReadSentOrNot() {
    long head = head();
    UUID resident = resident(room); // ALLOCATED, then CHECKED_IN, which is not sent

    OutcomePage first = feed.readAfter(head, 1);
    assertThat(first.events()).extracting(OutcomeEvent::position).containsExactly(head + 1);
    assertThat(first.events().getFirst().recordRef()).isEqualTo(resident.toString());
    assertThat(first.highestPosition()).isEqualTo(head + 1);

    OutcomePage skipped = feed.readAfter(head + 1, 1);
    assertThat(skipped.events()).isEmpty();
    assertThat(skipped.highestPosition()).isEqualTo(head + 2);

    OutcomePage end = feed.readAfter(head + 2, 5);
    assertThat(end.events()).isEmpty();
    assertThat(end.highestPosition()).isEqualTo(head + 2);
    assertThatThrownBy(() -> feed.readAfter(-1, 1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> feed.readAfter(0, 0)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  void aRolledBackOutcomeLeavesNoEventAndNoGap() {
    UUID assignment = allocated(room);
    long head = head();

    new TransactionTemplate(transactions)
        .executeWithoutResult(status -> {
          outcomeWriter.create(synthetic(assignment));
          status.setRollbackOnly();
        });
    assertThat(feed.readAfter(head, 10).events()).isEmpty();
    assertThat(feed.readAfter(head, 10).highestPosition()).isEqualTo(head);

    allocated(room);

    assertThat(feed.readAfter(head, 10).events())
        .extracting(OutcomeEvent::position)
        .containsExactly(head + 1);
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  void everyCommandStoresOneOutcomeInItsTransactionAndNoneWhenRefusedOrRolledBack() {
    Applied applied = apply();
    oneOutcome("ALLOCATED", () -> allocate(room, applied), () -> allocate(room, applied));

    UUID approved = request(allocated(room(1)));
    oneOutcome(
        "CANCELLATION_DECIDED",
        () -> asStaff(staff, () -> cancellations.approve(approved, "Fine")),
        () -> asStaff(staff, () -> cancellations.approve(approved, "Fine")));
    UUID unwanted = allocated(room(1));
    UUID rejected = request(unwanted);
    oneOutcome(
        "CANCELLATION_DECIDED",
        () -> asStaff(staff, () -> cancellations.reject(rejected, null)),
        () -> asStaff(staff, () -> cancellations.reject(rejected, null)));
    oneOutcome("CANCELLED", () -> cancel(unwanted), () -> cancel(unwanted));

    UUID moving = allocated(room(1));
    UUID student = studying();
    UUID earlier = allocated(room(1), student, FEB_1, JUN_30);
    UUID next = allocated(room(1), student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(earlier, null);
    oneOutcome(
        "CHECKED_IN",
        () -> checkIn(moving, null),
        () -> checkIn(moving, ARRIVAL.minus(Duration.ofHours(1))));

    clock.set(hanoi(MAR_1, 14));
    UUID target = room(1);
    oneOutcome(
        "TRANSFERRED", () -> transfer(moving, target, null), () -> transfer(moving, target, null));
    UUID moved =
        jdbc.queryForObject(
            "SELECT id FROM room_assignment WHERE previous_assignment_id = ?", UUID.class, moving);
    clock.set(hanoi(MAR_1, 18));
    oneOutcome(
        "CHECKED_OUT",
        () -> checkOut(moved, hanoi(MAR_1, 17)),
        () -> checkOut(moved, hanoi(MAR_1, 17)));
    UUID departure = event(moved, "CHECKED_OUT");
    oneOutcome(
        "CORRECTED",
        () -> correct(departure, hanoi(MAR_1, 16)),
        () -> correct(departure, hanoi(MAR_1, 20)));

    clock.set(hanoi(JUL_1, 8));
    oneOutcome("CONTINUED", () -> checkIn(next, null), () -> checkIn(next, hanoi(JUL_1, 7)));
    UUID continuation = event(next, "CONTINUED_IN");
    oneOutcome("REVERSED", () -> reverse(continuation), () -> reverse(continuation));
  }

  /**
   * Runs {@code command} twice: first with its commit refused by the database, which must leave
   * nothing, then for real, which must append exactly one row with the facts of its own event.
   * {@code refused} is then refused and appends none.
   */
  private void oneOutcome(String type, Runnable command, Runnable refused) {
    long head = head();
    Map<String, Object> before = state();
    commitsFail(() -> assertThatThrownBy(command::run).hasStackTraceContaining("test: no commit"));
    assertThat(state()).as("%s rolled back", type).isEqualTo(before);
    assertThat(feed.readAfter(head, 10)).isEqualTo(new OutcomePage(List.of(), head));

    command.run();

    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT o.*, o.xmin::text AS tx, a.room_id AS its_room,"
                + " a.student_account_id AS its_student"
                + " FROM assignment_outcome o JOIN room_assignment a ON a.id = o.assignment_id"
                + " WHERE o.sequence > ?",
            head);
    assertThat(rows).as("one outcome of %s, with no gap", type).hasSize(1);
    Map<String, Object> outcome = rows.getFirst();
    assertThat(outcome)
        .containsEntry("sequence", head + 1)
        .containsEntry("outcome_type", type)
        .containsEntry("room_id", outcome.get("its_room"))
        .containsEntry("student_account_id", outcome.get("its_student"));
    assertThat(count("audit_event WHERE xmin::text = '" + outcome.get("tx") + "'"))
        .as("%s is stored in the transaction of its command", type)
        .isEqualTo(1);
    if ("REJECTED".equals(outcome.get("decision"))) {
      // a rejection changes no residency fact, so its record is the request
      assertThat(
              jdbc.queryForMap(
                  "SELECT assignment_id, decided_at AS effective_at, xmin::text AS tx"
                      + " FROM cancellation_request WHERE id = ?",
                  outcome.get("cancellation_request_id")))
          .satisfies(facts -> assertThat(outcome).containsAllEntriesOf(facts));
    } else {
      assertThat(
              jdbc.queryForMap(
                  "SELECT assignment_id, stay_id, stay_revision, effective_at, recorded_at,"
                      + " xmin::text AS tx FROM residency_event WHERE id = ?",
                  outcome.get("event_id")))
          .as("%s carries the facts of its event", type)
          .satisfies(facts -> assertThat(outcome).containsAllEntriesOf(facts));
    }
    assertThat(stored.readAfter(head, 10))
        .as("readable by cursor")
        .singleElement()
        .satisfies(r -> {
          assertThat(r.sequence()).isEqualTo(head + 1);
          assertThat(r.eventId()).isEqualTo(outcome.get("event_id"));
          assertThat(r.outcomeType()).isEqualTo(type);
        });
    assertThat(feed.readAfter(head, 10).highestPosition()).isEqualTo(head + 1);

    Map<String, Object> after = state();
    assertThatThrownBy(refused::run).isInstanceOf(DomainException.class);
    assertThat(state()).as("%s refused", type).isEqualTo(after);
    assertThat(head()).isEqualTo(head + 1);
  }

  /** Runs {@code action} while every transaction that stored an outcome fails at its commit. */
  private void commitsFail(Runnable action) {
    jdbc.execute(
        "CREATE FUNCTION test_no_commit() RETURNS trigger LANGUAGE plpgsql AS"
            + " $$ BEGIN RAISE EXCEPTION 'test: no commit'; END $$");
    try {
      jdbc.execute(
          "CREATE CONSTRAINT TRIGGER test_no_commit AFTER INSERT ON assignment_outcome"
              + " DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION test_no_commit()");
      action.run();
    } finally {
      jdbc.execute("DROP FUNCTION test_no_commit() CASCADE");
    }
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  @Tag("BR-S2-NOT-01")
  void aFailingNoticeNeverBlocksOrUndoesACommandAndIsDeliveredLater() {
    long head = head();
    try (FeedPositionPin pin = FeedPositionPin.at(jdbc, NoticeSource.RESIDENCY, head)) {
      UUID first = allocated(room);
      Map<String, Object> before = state();
      UUID second;
      jdbc.execute(
          "ALTER TABLE notice ADD CONSTRAINT ck_test_refuse CHECK (source <> 'RESIDENCY')"
              + " NOT VALID");
      try {
        assertThatThrownBy(() -> notices.poll(NoticeSource.RESIDENCY, 10))
            .hasStackTraceContaining("ck_test_refuse");
        assertThat(pin.position()).isEqualTo(head);
        assertThat(state()).as("the failed notice undoes nothing").isEqualTo(before);

        second = allocated(room);
        assertThat(outcomes(second)).containsExactly("ALLOCATED");
      } finally {
        jdbc.execute("ALTER TABLE notice DROP CONSTRAINT ck_test_refuse");
      }

      assertThat(notices.poll(NoticeSource.RESIDENCY, 10)).isEqualTo(2);
      for (UUID id : List.of(first, second)) {
        assertThat(noticesOf(studentOf(id)))
            .containsExactly("ROOM_ALLOCATED|ROOM_ASSIGNMENT|" + id);
      }
    }
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  @Tag("AC-S2-F17-001-03")
  void aReadNeverWaitsForA205CommandAndA205CommandNeverWaitsFor208() throws Exception {
    allocated(room); // the sequence row exists
    long head = head();

    // a 2.05 command holds the outcome sequence until it commits; 2.08's read does not wait
    OutcomePage page =
        whileLocked(
            "SELECT last_sequence FROM assignment_outcome_sequence WHERE id = 1 FOR UPDATE",
            () -> feed.readAfter(head - 1, 10));
    assertThat(page.events()).extracting(OutcomeEvent::position).containsExactly(head);

    // 2.08 holds its RESIDENCY position, as a poll does; a 2.05 command does not wait
    jdbc.update(
        "INSERT INTO notification_feed_position (source, last_position, updated_at)"
            + " VALUES ('RESIDENCY', 0, now()) ON CONFLICT (source) DO NOTHING");
    UUID allocated =
        whileLocked(
            "SELECT last_position FROM notification_feed_position WHERE source = 'RESIDENCY'"
                + " FOR UPDATE",
            () -> allocated(room));
    assertThat(outcomes(allocated)).containsExactly("ALLOCATED");
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  @Tag("AC-S2-F17-001-06")
  void readersSeeOnlyGaplessPrefixesWhileCommandsCommitConcurrently() throws Exception {
    UUID assignment = allocated(room);
    long head = head();
    int perWriter = 25;
    AtomicBoolean writing = new AtomicBoolean(true);
    ExecutorService pool = Executors.newFixedThreadPool(3);
    try (FeedPositionPin pin = FeedPositionPin.at(jdbc, NoticeSource.RESIDENCY, head)) {
      List<Future<?>> writers = new ArrayList<>();
      for (int w = 0; w < 2; w++) {
        writers.add(
            pool.submit(() -> {
              for (int i = 0; i < perWriter; i++) {
                new TransactionTemplate(transactions)
                    .executeWithoutResult(status -> {
                      outcomeWriter.create(synthetic(assignment));
                      pause();
                    });
              }
              return null;
            }));
      }
      Future<Integer> reader =
          pool.submit(() -> {
            int reads = 0;
            while (writing.get()) {
              List<Long> seen =
                  feed.readAfter(head, 1_000).events().stream()
                      .map(OutcomeEvent::position)
                      .toList();
              assertThat(seen)
                  .as("a prefix in commit order, with no hole")
                  .containsExactlyElementsOf(
                      LongStream.rangeClosed(head + 1, head + seen.size()).boxed().toList());
              notices.poll(NoticeSource.RESIDENCY, 7);
              reads++;
            }
            return reads;
          });
      for (Future<?> w : writers) {
        w.get(60, TimeUnit.SECONDS);
      }
      writing.set(false);
      assertThat(reader.get(60, TimeUnit.SECONDS)).isPositive();
      while (notices.poll(NoticeSource.RESIDENCY, ManageNoticeHandler.BATCH)
          == ManageNoticeHandler.BATCH) {
        // drain
      }

      List<String> written =
          jdbc.queryForList(
              "SELECT event_id::text FROM assignment_outcome WHERE sequence > ? ORDER BY sequence",
              String.class,
              head);
      assertThat(written).hasSize(2 * perWriter);
      assertThat(
              jdbc.queryForList(
                  "SELECT source_event_id FROM notice WHERE source = 'RESIDENCY'"
                      + " AND source_event_id = ANY (?::varchar[])",
                  String.class,
                  (Object) written.toArray(String[]::new)))
          .as("every committed outcome once, none skipped")
          .hasSize(written.size())
          .containsExactlyInAnyOrderElementsOf(written);
      assertThat(pin.position()).isEqualTo(head + 2L * perWriter);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F14-009-04")
  @Tag("AC-S2-F17-001-01")
  @Tag("AC-S2-F17-001-02")
  @Tag("AC-S2-F17-001-03")
  @Tag("AC-S2-F17-001-06")
  void thePollerNotifiesEachOwnerOnceInFeedOrderAfterAStopAndAReread() {
    long head = head();
    try (FeedPositionPin pin = FeedPositionPin.at(jdbc, NoticeSource.RESIDENCY, head)) {
      // 2.08 is stopped while D's commands commit
      Story s = story();
      List<String> fed =
          feed.readAfter(head, 100).events().stream().map(OutcomeEvent::eventId).toList();
      Map<String, Object> before = state();

      // it resumes, one outcome per poll
      List<String> appeared = new ArrayList<>();
      while (notices.poll(NoticeSource.RESIDENCY, 1) > 0) {
        appeared.addAll(newNotices(head, appeared));
      }

      assertThat(appeared).as("in D's order, each once").containsExactlyElementsOf(fed);
      assertThat(pin.position()).isEqualTo(head());
      assertThat(noticesOf(studentOf(s.approved())))
          .as("one notice covers the approved request and the cancelled assignment")
          .containsExactly(
              "ROOM_ALLOCATED|ROOM_ASSIGNMENT|" + s.approved(),
              "CANCELLATION_REQUEST_DECIDED|CANCELLATION_REQUEST|" + s.approvedRequest());
      assertThat(noticesOf(studentOf(s.rejected())))
          .containsExactly(
              "ROOM_ALLOCATED|ROOM_ASSIGNMENT|" + s.rejected(),
              "CANCELLATION_REQUEST_DECIDED|CANCELLATION_REQUEST|" + s.rejectedRequest(),
              "ASSIGNMENT_CANCELLED|ROOM_ASSIGNMENT|" + s.rejected());
      assertThat(noticesOf(studentOf(s.moved())))
          .containsExactly(
              "ROOM_ALLOCATED|ROOM_ASSIGNMENT|" + s.moved(),
              "ROOM_TRANSFERRED|RESIDENCY_EVENT|" + s.move());
      assertThat(recipientsOf(fed))
          .as("no other account receives them")
          .containsOnly(studentOf(s.approved()), studentOf(s.rejected()), studentOf(s.moved()));

      // the student reads one; then every outcome is read again, as after a crash or restart
      UUID read = noticeId(fed.getFirst());
      asStudent(
          studentOf(s.approved()),
          () -> {
            notices.markRead(read);
            return null;
          });
      Object readAt =
          jdbc.queryForObject("SELECT read_at FROM notice WHERE id = ?", Object.class, read);
      pin.rewindTo(head);
      while (notices.poll(NoticeSource.RESIDENCY, 2) > 0) {
        // read everything again
      }

      assertThat(recipientsOf(fed)).hasSize(fed.size());
      assertThat(jdbc.queryForObject("SELECT read_at FROM notice WHERE id = ?", Object.class, read))
          .as("its read state is kept")
          .isNotNull()
          .isEqualTo(readAt);
      assertThat(state()).as("D's records are unchanged by 2.08").isEqualTo(before);
    }
  }

  @Test
  @Tag("AC-S2-F17-008-06")
  void d2sRealEntriesDocumentItsOutcomesAndAnUnavailableEntryIsMarkedAsAGap() throws Exception {
    long head = head();
    try (FeedPositionPin pin = FeedPositionPin.at(jdbc, NoticeSource.RESIDENCY, head)) {
      Story s = story();
      while (notices.poll(NoticeSource.RESIDENCY, ManageNoticeHandler.BATCH)
          == ManageNoticeHandler.BATCH) {
        // drain
      }
      Session member = students.staff(RoleCode.ACCOMMODATION_STAFF);
      inScope(member.accountId(), building);

      for (String record :
          List.of(
              "ROOM_ASSIGNMENT&recordRef=" + s.approved(),
              "CANCELLATION_REQUEST&recordRef=" + s.approvedRequest(),
              "ROOM_ASSIGNMENT&recordRef=" + s.rejected(),
              "CANCELLATION_REQUEST&recordRef=" + s.rejectedRequest(),
              "RESIDENCY_EVENT&recordRef=" + s.move())) {
        JsonNode page = history(member, record);
        assertThat(page.get("gaps")).as("%s is documented", record).isEmpty();
      }
      assertThat(history(member, "ROOM_ASSIGNMENT&recordRef=" + s.approved()).get("items"))
          .extracting(i -> i.get("eventType").asText())
          .contains("ROOM_ALLOCATED");

      // an allocation whose entry is unavailable: the assignment exists, its notice too
      UUID unaudited = fixtures.assignment(room, studying(), "ALLOCATED", FEB_1, JUN_30);
      jdbc.update(
          "INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind,"
              + " record_type, record_ref, owning_team, outcome_recorded_at, created_at)"
              + " VALUES (?, ?, 'RESIDENCY', ?, 'ROOM_ALLOCATED', 'ROOM_ASSIGNMENT', ?,"
              + " 'ACCOMMODATION', ?, ?)",
          UUID.randomUUID(),
          studentOf(unaudited),
          "gap-" + unaudited,
          unaudited.toString(),
          java.sql.Timestamp.from(NOW),
          java.sql.Timestamp.from(NOW));

      JsonNode gap = history(member, "ROOM_ASSIGNMENT&recordRef=" + unaudited);
      assertThat(gap.get("items")).isEmpty();
      assertThat(gap.get("gaps")).hasSize(1);
      assertThat(gap.get("gaps").get(0).get("outcomeKind").asText()).isEqualTo("ROOM_ALLOCATED");
      assertThat(gap.get("gaps").get(0).get("expectedEventTypes"))
          .extracting(JsonNode::asText)
          .containsExactly("ROOM_ALLOCATED");
      assertThat(pin.position()).isEqualTo(head());
    }
  }

  private JsonNode history(Session member, String record) throws Exception {
    Response response =
        call(
            HttpMethod.GET,
            "/api/audit-history?domain=ACCOMMODATION&recordType=" + record,
            member,
            null);
    assertThat(response.status()).as("%s", response.body()).isEqualTo(200);
    return response.data();
  }

  private List<String> newNotices(long head, List<String> known) {
    return jdbc
        .queryForList(
            "SELECT n.source_event_id FROM notice n JOIN assignment_outcome o"
                + " ON o.event_id::text = n.source_event_id"
                + " WHERE n.source = 'RESIDENCY' AND o.sequence > ? ORDER BY o.sequence",
            String.class,
            head)
        .stream()
        .filter(id -> !known.contains(id))
        .toList();
  }

  private List<String> noticesOf(UUID student) {
    return jdbc.queryForList(
        "SELECT n.kind || '|' || n.record_type || '|' || n.record_ref FROM notice n"
            + " JOIN assignment_outcome o ON o.event_id::text = n.source_event_id"
            + " WHERE n.source = 'RESIDENCY' AND n.recipient_account_id = ? ORDER BY o.sequence",
        String.class,
        student);
  }

  private List<UUID> recipientsOf(List<String> eventIds) {
    return jdbc.queryForList(
        "SELECT recipient_account_id FROM notice WHERE source = 'RESIDENCY'"
            + " AND source_event_id = ANY (?::varchar[])",
        UUID.class,
        (Object) eventIds.toArray(String[]::new));
  }

  private UUID noticeId(String eventId) {
    return jdbc.queryForObject(
        "SELECT id FROM notice WHERE source = 'RESIDENCY' AND source_event_id = ?",
        UUID.class,
        eventId);
  }

  private AssignmentOutcome synthetic(UUID assignment) {
    return new AssignmentOutcome(
        UUID.randomUUID(),
        OutcomeType.ALLOCATED,
        assignment,
        studentOf(assignment),
        room,
        null,
        null,
        null,
        null,
        null,
        NOW,
        NOW);
  }

  private static void pause() {
    try {
      Thread.sleep(ThreadLocalRandom.current().nextInt(4));
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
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
      Future<T> result = pool.submit(action);
      T value = result.get(5, TimeUnit.SECONDS);
      release.countDown();
      holder.get(10, TimeUnit.SECONDS);
      return value;
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }
}
