package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.support.AllocationIT;
import vn.edu.hust.dmhust.modules.housing.application.room.ManageRoomHandler;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsAuthentication;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.Race;

/**
 * S2-F14 T063, T064 and T066: allocations racing each other, a deactivation and a room status
 * change, as real concurrent PostgreSQL transactions. A lock timeout is not a DomainException, so
 * it fails the race.
 */
class AllocationRaceIT extends AllocationIT {

  private static final int REPETITIONS = 20;

  @Autowired private AccountLifecycle accounts;
  @Autowired private ManageRoomHandler rooms;

  private UUID manager;

  @BeforeEach
  void housingManager() {
    manager = staffOf();
  }

  /** Runs both allocations at once, each by its own staff member; returns ids or codes. */
  private List<Object> race(UUID firstRoom, Applied first, UUID secondRoom, Applied second) {
    UUID other = staffOf(building);
    ConcurrentLinkedQueue<Object> answers = new ConcurrentLinkedQueue<>();
    Race.run(
        () -> answers.add(answer(staff, firstRoom, first)),
        () -> answers.add(answer(other, secondRoom, second)));
    return List.copyOf(answers);
  }

  private Object answer(UUID account, UUID roomId, Applied application) {
    return codeOr(() -> allocateAs(account, roomId, application));
  }

  @Test
  @Tag("AC-S2-F14-001-08")
  @Tag("BR-RM-01")
  void oneOfTwoAllocationsTakesTheLastBed() {
    for (int i = 0; i < REPETITIONS; i++) {
      queue.reset();
      UUID last = room(1);
      Applied first = apply();
      Applied second = apply(studying(), 0, FEB_1.plusDays(30), JUN_30.plusDays(30));

      List<Object> answers = race(last, first, last, second);

      // The second candidate either waits for the first one's bed or is out of order without it.
      assertThat(answers).as("repetition %d", i).hasSize(2);
      List<Object> refused = answers.stream().filter(String.class::isInstance).toList();
      assertThat(refused).as("repetition %d", i).hasSize(1);
      assertThat(refused.getFirst()).isIn("ROOM_CAPACITY_EXCEEDED", "CANDIDATE_OUT_OF_ORDER");
      assertThat(peak(last)).as("repetition %d: independent tally", i).isEqualTo(1);
      assertThat(count("assignment_outcome WHERE room_id = '" + last + "'")).isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F14-001-08")
  @Tag("BR-RM-01")
  void theSecondInLineLosesTheLastBedToTheFirstHeldUnderTheRoomLock() throws Exception {
    UUID last = room(1);
    Applied first = apply();
    Applied second = apply();

    // The first allocation has written and not committed; the second waits for the room.
    Object answer =
        whileHolding(
            () -> {
              jdbc.queryForList("SELECT id FROM room WHERE id = ? FOR UPDATE", last);
              fixtures.assignment(last, first.student(), "ALLOCATED", FEB_1, JUN_30);
              jdbc.update(
                  "UPDATE accommodation_application SET allocated_at = now() WHERE id = ?",
                  first.id());
            },
            () -> allocate(last, second),
            () -> {});

    assertThat(answer).isEqualTo("ROOM_CAPACITY_EXCEEDED");
    assertThat(peak(last)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-001-08")
  @Tag("BR-RM-01")
  void anAllocationWaitsForAnotherOnesRoomAndSeesItsBedTaken() throws Exception {
    UUID last = room(1);
    Applied first = apply();
    Applied second = apply();
    UUID other = staffOf(building);

    Object answer = afterAnAllocation(last, first, () -> allocateAs(other, last, second));

    assertThat(answer).isEqualTo("ROOM_CAPACITY_EXCEEDED");
    assertThat(peak(last)).isEqualTo(1);
  }

  /**
   * What {@code second} answers when it reaches the room while a real allocation holds it. The
   * allocation has written its assignment and waits for its last lock, the outcome sequence.
   */
  private Object afterAnAllocation(UUID roomId, Applied application, Supplier<Object> second)
      throws Exception {
    CompletableFuture<Object> answer = new CompletableFuture<>();
    Object allocated =
        whileHolding(
            () -> jdbc.execute("LOCK TABLE assignment_outcome_sequence IN SHARE MODE"),
            () -> allocate(roomId, application),
            () -> {
              answer.completeAsync(() -> codeOr(second));
              LockWaits.awaitWaiters(jdbc, 2);
            });
    assertThat(allocated).isInstanceOf(StaffAssignmentResult.class);
    return answer.get(20, TimeUnit.SECONDS);
  }

  private static Object codeOr(Supplier<Object> command) {
    try {
      return command.get();
    } catch (DomainException refused) {
      return refused.code();
    }
  }

  /** The most assignments of the room that hold a bed at one instant, counted by SQL alone. */
  private int peak(UUID roomId) {
    return jdbc.queryForObject(
        "SELECT COALESCE(max(n), 0) FROM (SELECT (SELECT count(*) FROM room_assignment b"
            + " WHERE b.room_id = a.room_id AND b.status IN ('ALLOCATED', 'CHECKED_IN')"
            + " AND tstzrange(b.effective_start_at, b.reserved_until, '[)')"
            + " @> a.effective_start_at) AS n FROM room_assignment a WHERE a.room_id = ?) counts",
        Integer.class,
        roomId);
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void oneOfTwoOverlappingAllocationsOfAStudentCommits() {
    for (int i = 0; i < REPETITIONS; i++) {
      queue.reset();
      UUID student = studying();
      Applied first = apply(student, 0, FEB_1, JUN_30);
      Applied second = apply(student, 0, JUN_30, JUN_30.plusDays(60));

      List<Object> answers = race(room(1), first, room(1), second);

      assertThat(answers.stream().filter(StaffAssignmentResult.class::isInstance))
          .as("repetition %d: %s", i, answers)
          .hasSize(1);
      assertThat(answers.stream().filter(String.class::isInstance).toList())
          .as("repetition %d", i)
          .allMatch(code ->
              code.equals("STUDENT_ASSIGNMENT_OVERLAP") || code.equals("CANDIDATE_OUT_OF_ORDER"));
      assertThat(count("room_assignment WHERE student_account_id = '" + student + "'"))
          .isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F14-001-12")
  @Tag("AC-S2-F14-001-05")
  void anAllocationThatWaitsForADeactivationSeesTheInactiveAccount() throws Exception {
    Applied candidate = apply();

    Object answer =
        whileHolding(
            () ->
                jdbc.update(
                    "UPDATE user_account SET is_active = false, deactivated_at = now()"
                        + " WHERE id = ?",
                    candidate.student()),
            () -> allocate(room, candidate),
            () -> {});

    assertThat(answer).isEqualTo("STUDENT_ACCOUNT_INACTIVE");
    assertThat(count("room_assignment WHERE room_id = '" + room + "'")).isZero();
  }

  @Test
  @Tag("AC-S2-F14-001-12")
  void aRealDeactivationAndAnAllocationTakeOneSerialOrder() {
    for (int i = 0; i < REPETITIONS; i++) {
      queue.reset();
      Applied candidate = apply();
      UUID target = room(1);
      ConcurrentLinkedQueue<Object> answers = new ConcurrentLinkedQueue<>();

      Race.run(
          () -> answers.add(answer(staff, target, candidate)),
          () ->
              asStaff(
                  staff,
                  () -> accounts.deactivate(staff, candidate.student(), "Left the university")));

      // Allocated and then deactivated, or refused after the deactivation: never in between.
      Object answer = answers.element();
      if (answer instanceof StaffAssignmentResult allocated) {
        assertThat(
                jdbc.queryForObject(
                    "SELECT u.deactivated_at IS NOT NULL FROM user_account u WHERE u.id = ?",
                    Boolean.class,
                    allocated.assignment().studentAccountId()))
            .isTrue();
      } else {
        assertThat(answer).as("repetition %d", i).isEqualTo("STUDENT_ACCOUNT_INACTIVE");
        assertThat(count("room_assignment WHERE room_id = '" + target + "'")).isZero();
      }
    }
  }

  @Test
  @Tag("AC-S2-F14-001-05")
  void anAllocationThatWaitsForAnEnrollmentChangeSeesIt() throws Exception {
    Applied candidate = apply();

    Object answer =
        whileHolding(
            () -> enrollment(candidate.student(), "WITHDRAWN"),
            () -> allocate(room, candidate),
            () -> {});

    assertThat(answer).isEqualTo("STUDENT_NOT_STUDYING");
    assertThat(count("room_assignment WHERE room_id = '" + room + "'")).isZero();
  }

  @Test
  @Tag("AC-S2-F14-001-06")
  @Tag("BR-RM-05")
  void anAllocationThatWaitsForAStatusChangeSeesTheNewStatus() throws Exception {
    Applied candidate = apply();

    Object answer =
        whileHolding(
            () -> jdbc.update("UPDATE room SET status = 'UNDER_MAINTENANCE' WHERE id = ?", room),
            () -> allocate(room, candidate),
            () -> {});

    assertThat(answer).isEqualTo("ROOM_NOT_ALLOCATABLE");
    assertThat(count("room_assignment WHERE room_id = '" + room + "'")).isZero();
  }

  @Test
  @Tag("AC-S2-F14-001-06")
  @Tag("BR-RM-05")
  void anAllocationThatWaitsForTheManagerClosingTheRoomIsRefused() throws Exception {
    Applied candidate = apply();

    Object answer = whileHolding(() -> close(room), () -> allocate(room, candidate), () -> {});

    assertThat(answer).isEqualTo("ROOM_NOT_ALLOCATABLE");
    assertThat(count("room_assignment WHERE room_id = '" + room + "'")).isZero();
  }

  @Test
  @Tag("AC-S2-F14-001-06")
  @Tag("BR-RM-05")
  void aManagerClosingTheRoomWaitsForTheAllocationAndSeesIt() throws Exception {
    Applied candidate = apply();

    Object answer = afterAnAllocation(room, candidate, () -> close(room));

    assertThat(answer).isEqualTo("ROOM_HAS_RESERVATIONS");
    assertThat(roomStatus(room)).isEqualTo("AVAILABLE");
    assertThat(peak(room)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F14-001-06")
  @Tag("BR-RM-05")
  void anAllocationAndTheManagerClosingTheRoomTakeOneSerialOrder() {
    for (int i = 0; i < REPETITIONS; i++) {
      queue.reset();
      Applied candidate = apply();
      UUID target = room(1);
      ConcurrentLinkedQueue<Object> answers = new ConcurrentLinkedQueue<>();

      Race.run(
          () -> answers.add(answer(staff, target, candidate)),
          () -> answers.add(codeOr(() -> close(target))));

      // Never both: a closed room with a reservation is the counterexample of DR-07.
      boolean closed = roomStatus(target).equals("INACTIVE");
      assertThat(answers.stream().filter(String.class::isInstance).toList())
          .as("repetition %d", i)
          .containsExactly(closed ? "ROOM_NOT_ALLOCATABLE" : "ROOM_HAS_RESERVATIONS");
      assertThat(count("room_assignment WHERE room_id = '" + target + "'"))
          .isEqualTo(closed ? 0 : 1);
    }
  }

  /** The Housing Manager's real command. */
  private Object close(UUID roomId) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new DmsAuthentication(
                new CurrentAccount(
                    manager,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.HOUSING_MANAGER),
                    false)));
    try {
      return rooms.changeStatus(roomId, RoomStatus.INACTIVE);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  private String roomStatus(UUID roomId) {
    return jdbc.queryForObject("SELECT status FROM room WHERE id = ?", String.class, roomId);
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void aBuildingRemovedWhileTheAllocationWaitsHidesTheRoom() throws Exception {
    Applied candidate = apply();

    Object answer =
        whileHolding(
            () -> {
              jdbc.queryForList(
                  "SELECT account_id FROM staff_scope WHERE account_id = ? FOR UPDATE", staff);
              jdbc.update(
                  "UPDATE staff_building_assignment SET ended_at = now(), ended_by = account_id,"
                      + " end_reason = 'REMOVED' WHERE account_id = ?",
                  staff);
            },
            () -> allocate(room, candidate),
            () -> {});

    assertThat(answer).isEqualTo("NOT_FOUND");
    assertThat(count("room_assignment WHERE room_id = '" + room + "'")).isZero();
  }
}
