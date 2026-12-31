package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.CannotAcquireLockException;
import vn.edu.hust.dmhust.modules.accommodation.support.RealQueueIT;
import vn.edu.hust.dmhust.modules.application.application.application.ApplicationInput;
import vn.edu.hust.dmhust.modules.application.application.application.ManageApplicationHandler;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.Race;

/**
 * S2-F14 T065: the cross-owner rows of contract r2 §7, 2.05's allocation on 2.04's real queue,
 * claim, submission and withdrawal. {@code AllocateRoomIT} and {@code AllocationRaceIT} prove
 * 2.05's own rules with a double of 2.04.
 */
class RealQueueAllocationIT extends RealQueueIT {

  private static final int REPETITIONS = 20;
  private static final String DONE = "DONE";

  @Autowired private ManageApplicationHandler applications;

  @Test
  @Tag("AC-S2-F14-001-01")
  @Tag("AC-S2-F14-001-02")
  void anAllocationClaimsTheCandidateAndRecordsTheSkipsOfTheRealQueue() {
    Applied skipped = ranked(1);
    Applied candidate = ranked(0);
    Applied next = ranked(0);
    enrollment(skipped.student(), "ON_LEAVE");
    assertRefused(room, next, "CANDIDATE_OUT_OF_ORDER");

    UUID assignment = allocate(room, candidate).assignment().id();

    assertThat(application(candidate))
        .containsEntry("status", "APPROVED")
        .containsEntry("revision", candidate.revision() + 1)
        .containsEntry("allocated_at", Timestamp.from(NOW));
    assertThat(skipsOf(assignment))
        .singleElement()
        .satisfies(skip ->
            assertThat(skip)
                .containsEntry("skipped_application_id", skipped.id())
                .containsEntry("queue_position", 1)
                .containsEntry("reason_code", "NOT_STUDYING"));
    assertThat(queued(skipped, candidate, next))
        .as("the skipped candidate keeps their place")
        .containsExactly(skipped.id(), next.id());
  }

  @Test
  @Tag("AC-S2-F14-001-01")
  void theStudentCanNoLongerChangeAnAllocatedApplication() {
    Applied candidate = ranked(0);
    allocate(room, candidate);
    Map<String, Object> before = trace(room, candidate);
    Applied current = new Applied(candidate.id(), candidate.student(), candidate.revision() + 1);

    assertThat(answer(() -> edit(current))).isEqualTo("APPLICATION_ALLOCATED");
    assertThat(answer(() -> withdraw(current))).isEqualTo("APPLICATION_ALLOCATED");

    assertThat(trace(room, candidate)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F14-001-05")
  @Tag("AC-S2-F14-001-10")
  void theRealClaimsRefusalsKeepTheirCodesAndChangeNothing() {
    Applied candidate = ranked(0);
    assertRefused(
        room,
        new Applied(candidate.id(), candidate.student(), candidate.revision() - 1),
        "APPLICATION_REVISION_CHANGED");

    enrollment(candidate.student(), "GRADUATED");
    assertRefused(room, candidate, "STUDENT_NOT_STUDYING");
    enrollment(candidate.student(), "STUDYING");

    allocate(room, candidate);
    assertRefused(
        room,
        new Applied(candidate.id(), candidate.student(), candidate.revision() + 1),
        "APPLICATION_ALREADY_ALLOCATED");

    Applied withdrawn = ranked(0);
    withdraw(withdrawn);
    assertRefused(
        room,
        new Applied(withdrawn.id(), withdrawn.student(), withdrawn.revision() + 1),
        "APPLICATION_NOT_APPROVED");
  }

  @Test
  @Tag("AC-S2-F14-001-12")
  void anInactiveAccountIsRefusedKeepsItsPlaceAndIsAllocatedOnceReactivated() {
    Applied candidate = ranked(1);
    Applied next = ranked(0);
    active(candidate.student(), false);

    assertRefused(room, candidate, "STUDENT_ACCOUNT_INACTIVE");

    assertThat(queued(candidate, next)).containsExactly(candidate.id(), next.id());
    active(candidate.student(), true);
    allocate(room, candidate);
  }

  @Test
  @Tag("AC-S2-F14-001-04")
  void theRealCutoffIsExclusive() {
    Applied early = ranked(0);
    Applied late = ranked(0);
    clock.set(CLOSES.minusSeconds(1));
    allocate(room, early);

    clock.set(CLOSES);

    assertRefused(room, late, "ALLOCATION_CLOSED");
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  @Tag("AC-S2-F14-001-04")
  void theCutoffEndsTheQueueButNotTheAssignmentsMadeBeforeIt() {
    Applied allocated = ranked(0);
    Applied waiting = ranked(0);
    clock.set(CLOSES.minusSeconds(1));
    UUID assignment = allocate(room, allocated).assignment().id();
    assertThat(queued(waiting)).as("queued until the cutoff").containsExactly(waiting.id());

    clock.set(CLOSES);
    assertThat(queued(waiting)).isEmpty();
    clock.set(ARRIVAL);
    checkIn(assignment, null);

    assertThat(status(assignment)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-001-04")
  void aWaitForTheApplicationCannotCarryAnAllocationPastTheCutoff() throws Exception {
    Applied candidate = ranked(0);
    clock.set(CLOSES.minusSeconds(1));
    Map<String, Object> before = trace(room, candidate);

    Object answer =
        whileHolding(
            () ->
                jdbc.queryForList(
                    "SELECT id FROM accommodation_application WHERE id = ? FOR UPDATE",
                    candidate.id()),
            () -> allocate(room, candidate),
            () -> clock.set(CLOSES));

    assertThat(answer).isEqualTo("ALLOCATION_CLOSED");
    assertThat(trace(room, candidate)).isEqualTo(before);
  }

  /** The claim itself does not ask whether the intake has been ranked; 2.05 must not allocate. */
  @Test
  @Tag("AC-S2-F14-001-02")
  @Tag("AC-S2-F14-001-10")
  void anApprovedApplicationOfAnUnrankedIntakeIsNotAllocated() {
    Applied candidate = ranked(0);
    Applied waiting = apply();
    jdbc.update(
        "UPDATE accommodation_application SET status = 'SUBMITTED' WHERE id = ?", waiting.id());
    jdbc.update(
        "UPDATE intake SET review_deadline = ? WHERE id ="
            + " (SELECT intake_id FROM accommodation_application WHERE id = ?)",
        Timestamp.from(NOW.plus(Duration.ofDays(1))),
        candidate.id());
    assertThat(queued(candidate)).isEmpty();
    Map<String, Object> before = trace(room, candidate);

    assertThatThrownBy(() -> allocate(room, candidate))
        .isInstanceOf(CannotAcquireLockException.class);

    assertThat(trace(room, candidate)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F14-001-10")
  void aFailureAfterTheRealClaimPutsTheApplicationBackInItsPlace() {
    Applied first = ranked(1);
    Applied second = ranked(0);
    Map<String, Object> before = trace(room, first);
    // The last write of the transaction fails.
    jdbc.execute(
        "ALTER TABLE assignment_outcome ADD CONSTRAINT ck_test_refuse CHECK (room_id <> '"
            + room
            + "') NOT VALID");
    try {
      assertThatThrownBy(() -> allocate(room, first)).isInstanceOf(RuntimeException.class);
    } finally {
      jdbc.execute("ALTER TABLE assignment_outcome DROP CONSTRAINT ck_test_refuse");
    }

    assertThat(trace(room, first)).as("same revision, not allocated").isEqualTo(before);
    assertThat(count("audit_event WHERE target_id = '" + first.id() + "'"))
        .as("no claim in the audit trail")
        .isZero();
    assertThat(queued(first, second)).containsExactly(first.id(), second.id());
    allocate(room, first);
  }

  @Test
  @Tag("AC-S2-F14-001-05")
  @Tag("AC-S2-F14-001-08")
  void oneOfTwoAllocationsOfOneApplicationSucceeds() {
    UUID other = staffOf(building);
    for (int i = 0; i < REPETITIONS; i++) {
      Applied candidate = ranked(0);
      UUID left = room(1);
      UUID right = room(1);

      List<String> answers =
          race(() -> allocateAs(staff, left, candidate), () -> allocateAs(other, right, candidate));

      assertThat(answers)
          .as("repetition %d", i)
          .containsExactlyInAnyOrder(DONE, "APPLICATION_REVISION_CHANGED");
      assertThat(assignments(candidate)).isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void twoStaffAllocatingTheFirstTwoInLineNeverPassOverTheFirst() {
    UUID other = staffOf(building);
    for (int i = 0; i < REPETITIONS; i++) {
      Applied first = ranked(1);
      Applied second = ranked(0);
      UUID left = room(1);
      UUID right = room(1);

      List<String> answers =
          race(() -> allocateAs(staff, left, first), () -> allocateAs(other, right, second));

      // The second waits its turn: refused while the first still qualifies, allocated after.
      assertThat(answers).as("repetition %d", i).contains(DONE);
      assertThat(answers)
          .as("repetition %d", i)
          .allMatch(answer -> answer.equals(DONE) || answer.equals("CANDIDATE_OUT_OF_ORDER"));
      assertThat(assignments(first)).as("repetition %d", i).isEqualTo(1);
      if (assignments(second) == 0) {
        assertThat(answers).contains("CANDIDATE_OUT_OF_ORDER");
        allocate(right, second);
      }
    }
  }

  @Test
  @Tag("AC-S2-F14-001-05")
  void aWithdrawalAndAnAllocationTakeOneSerialOrder() {
    for (int i = 0; i < REPETITIONS; i++) {
      Applied candidate = ranked(0);
      UUID target = room(1);

      List<String> answers = race(() -> allocate(target, candidate), () -> withdraw(candidate));

      assertThat(answers)
          .as("repetition %d", i)
          .containsExactlyInAnyOrder(DONE, "APPLICATION_REVISION_CHANGED");
      boolean allocated = assignments(candidate) == 1;
      assertThat(application(candidate).get("status"))
          .isEqualTo(allocated ? "APPROVED" : "WITHDRAWN");
      assertThat(application(candidate).get("allocated_at") != null).isEqualTo(allocated);
    }
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void aSubmissionThatWaitedDuringAnAllocationSeesTheNewAssignment() throws Exception {
    Applied candidate = ranked(0);
    UUID open = openIntake();

    Object answer =
        whileHolding(
            () -> jdbc.queryForList("SELECT id FROM intake WHERE id = ? FOR UPDATE", open),
            () -> submit(candidate.student(), open, JUN_30),
            () -> allocate(room, candidate));

    assertThat(answer).isEqualTo("ASSIGNMENT_STAY_OVERLAP");
    assertThat(assignments(candidate)).isEqualTo(1);
    assertThat(submissions(open)).isZero();
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void aSubmissionAndAnAllocationOfOneStudentTakeOneSerialOrder() {
    UUID open = openIntake();
    for (int i = 0; i < REPETITIONS; i++) {
      Applied candidate = ranked(0);
      UUID target = room(1);
      long submitted = submissions(open);

      List<String> answers =
          race(() -> allocate(target, candidate), () -> submit(candidate.student(), open, JUN_30));

      // Neither blocks the other; a submission after the allocation sees the assignment.
      assertThat(assignments(candidate)).as("repetition %d: %s", i, answers).isEqualTo(1);
      assertThat(answers).as("repetition %d", i).contains(DONE);
      boolean refused = answers.contains("ASSIGNMENT_STAY_OVERLAP");
      assertThat(answers.stream().filter(DONE::equals)).hasSize(refused ? 1 : 2);
      assertThat(submissions(open) - submitted).isEqualTo(refused ? 0 : 1);
    }
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void anAllocationNeverOverlapsAMoveOfTheSameStudent() {
    for (int i = 0; i < REPETITIONS; i++) {
      UUID student = studying();
      UUID current =
          fixtures.assignment(room(1), student, "CHECKED_IN", FEB_1.minusDays(40), JUN_30);
      Applied candidate = ranked(student, 0, JUN_30, DEC_31);
      UUID target = room(1);
      UUID other = room(1);

      List<String> answers =
          race(() -> transfer(current, target, null), () -> allocate(other, candidate));

      assertThat(answers)
          .as("repetition %d", i)
          .containsExactlyInAnyOrder(DONE, "STUDENT_ASSIGNMENT_OVERLAP");
      assertThat(status(current)).isEqualTo("CHECKED_OUT");
      assertThat(roomsHeldBy(student)).containsExactly(target);
      emptyRealQueue();
    }
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void anAllocationNeverOverlapsAContinuationOfTheSameStudent() {
    LocalDate today = LocalDate.of(2027, 1, 10);
    for (int i = 0; i < REPETITIONS; i++) {
      UUID student = studying();
      UUID previous =
          fixtures.assignment(
              room(1), student, "CHECKED_IN", today.minusDays(40), today.minusDays(1));
      UUID continued = room(1);
      UUID next = fixtures.assignment(continued, student, "ALLOCATED", today, JUN_30);
      Applied candidate = ranked(student, 0, JUN_30, DEC_31);
      UUID other = room(1);

      List<String> answers = race(() -> checkIn(next, null), () -> allocate(other, candidate));

      assertThat(answers)
          .as("repetition %d", i)
          .containsExactlyInAnyOrder(DONE, "STUDENT_ASSIGNMENT_OVERLAP");
      assertThat(status(previous)).isEqualTo("CHECKED_OUT");
      assertThat(status(next)).isEqualTo("CHECKED_IN");
      assertThat(roomsHeldBy(student)).containsExactly(continued);
      emptyRealQueue();
    }
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void aStudentMayApplyForALaterStayAfterTheAllocation() {
    Applied candidate = ranked(0);
    UUID open = openIntake();
    allocate(room, candidate);

    submit(candidate.student(), open, JUL_1);

    assertThat(submissions(open)).isEqualTo(1);
  }

  /** Runs both at once; {@link #DONE} or the code of each. */
  private List<String> race(Supplier<?> first, Supplier<?> second) {
    ConcurrentLinkedQueue<String> answers = new ConcurrentLinkedQueue<>();
    Race.run(() -> answers.add(answer(first)), () -> answers.add(answer(second)));
    return List.copyOf(answers);
  }

  private static String answer(Supplier<?> command) {
    try {
      command.get();
      return DONE;
    } catch (DomainException refused) {
      return refused.code();
    }
  }

  private List<UUID> roomsHeldBy(UUID student) {
    return jdbc.queryForList(
        "SELECT room_id FROM room_assignment WHERE student_account_id = ?"
            + " AND status IN ('ALLOCATED', 'CHECKED_IN')",
        UUID.class,
        student);
  }

  private Object edit(Applied application) {
    return asStudent(
        application.student(),
        () ->
            applications.edit(
                application.id(),
                application.revision(),
                new ApplicationInput(FEB_1, JUN_30, "Any room", false, false)));
  }

  private Object withdraw(Applied application) {
    return asStudent(
        application.student(),
        () -> applications.withdraw(application.id(), application.revision(), null));
  }

  private Object submit(UUID student, UUID intake, LocalDate start) {
    return asStudent(
        student,
        () ->
            applications.submit(
                intake, new ApplicationInput(start, DEC_31, null, false, false), true));
  }

  /** A published intake that is open now, for stays from 30 June to 31 December. */
  private UUID openIntake() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO intake (id, name, opens_at, closes_at, stay_start, stay_end, review_deadline,"
            + " allocation_closes_at, eligibility_text, published_at, published_by, created_at,"
            + " created_by) VALUES (?, 'Next intake', ?, ?, ?, ?, ?, ?, 'Studying', ?, ?, now(),"
            + " ?)",
        id,
        Timestamp.from(NOW.minus(Duration.ofDays(1))),
        Timestamp.from(NOW.plus(Duration.ofDays(30))),
        JUN_30,
        DEC_31,
        Timestamp.from(NOW.plus(Duration.ofDays(40))),
        Timestamp.from(NOW.plus(Duration.ofDays(50))),
        Timestamp.from(NOW.minus(Duration.ofDays(2))),
        staff,
        staff);
    return id;
  }

  private long submissions(UUID intake) {
    return count("accommodation_application WHERE intake_id = '" + intake + "'");
  }

  private long assignments(Applied application) {
    return count("room_assignment WHERE application_id = '" + application.id() + "'");
  }

  private Map<String, Object> application(Applied application) {
    return jdbc.queryForMap(
        "SELECT * FROM accommodation_application WHERE id = ?", application.id());
  }

  private void active(UUID account, boolean active) {
    jdbc.update(
        "UPDATE user_account SET is_active = ?, deactivated_at = CASE WHEN ? THEN NULL ELSE now()"
            + " END WHERE id = ?",
        active,
        active,
        account);
  }
}
