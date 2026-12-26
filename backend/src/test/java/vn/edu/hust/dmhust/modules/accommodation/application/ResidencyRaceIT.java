package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.Race;

/** Real races of the residency commands (AC-S2-F14-003-05): never over capacity, no deadlock. */
class ResidencyRaceIT extends ResidencyIT {

  private static final int REPETITIONS = 20;

  private List<Object> race(Supplier<Object> first, Supplier<Object> second) {
    ConcurrentLinkedQueue<Object> answers = new ConcurrentLinkedQueue<>();
    Race.run(() -> answers.add(answer(first)), () -> answers.add(answer(second)));
    return List.copyOf(answers);
  }

  private static Object answer(Supplier<Object> command) {
    try {
      return command.get();
    } catch (DomainException refused) {
      return refused.code();
    }
  }

  private static List<Object> codes(List<Object> answers) {
    return answers.stream().filter(String.class::isInstance).toList();
  }

  @Test
  @Tag("AC-S2-F14-003-05")
  @Tag("BR-RM-01")
  void oppositeMovesBetweenTwoRoomsBothFinish() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID left = room(2);
      UUID right = room(2);
      UUID a = allocated(left);
      UUID b = allocated(right);
      clock.set(ARRIVAL);
      checkIn(a, null);
      checkIn(b, null);

      List<Object> answers = race(() -> transfer(a, right, null), () -> transfer(b, left, null));

      assertThat(codes(answers)).as("repetition %d", i).isEmpty();
      assertThat(peak(left)).isLessThanOrEqualTo(2);
      assertThat(peak(right)).isLessThanOrEqualTo(2);
      assertThat(status(a)).isEqualTo("CHECKED_OUT");
      assertThat(status(b)).isEqualTo("CHECKED_OUT");
    }
  }

  @Test
  @Tag("AC-S2-F14-003-05")
  @Tag("BR-RM-01")
  void aMoveAndAnAllocationShareOneLastBed() {
    for (int i = 0; i < REPETITIONS; i++) {
      queue.reset();
      clock.set(NOW);
      UUID last = room(1);
      // Already a resident on 10 January, so that the queue is still open for the other student.
      UUID mover =
          fixtures.assignment(room(1), studying(), "CHECKED_IN", FEB_1.minusDays(40), JUN_30);
      Applied applicant = apply();

      List<Object> answers =
          race(() -> transfer(mover, last, null), () -> allocate(last, applicant));

      assertThat(codes(answers)).as("repetition %d", i).containsExactly("ROOM_CAPACITY_EXCEEDED");
      assertThat(peak(last)).isEqualTo(1);
      assertThat(count("room_assignment WHERE room_id = '" + last + "'")).isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F14-002-02")
  @Tag("AC-S2-F14-002-03")
  void anArrivalAndARequestTakeOneSerialOrder() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID id = allocated(room(1));
      clock.set(ARRIVAL);

      List<Object> answers = race(() -> checkIn(id, null), () -> request(id));

      assertThat(codes(answers)).as("repetition %d", i).hasSize(1);
      boolean arrived = status(id).equals("CHECKED_IN");
      assertThat(codes(answers).getFirst())
          .isEqualTo(arrived ? "ASSIGNMENT_STATE_CONFLICT" : "CHECK_IN_PENDING_CANCELLATION");
      assertThat(fixtures.requests(id)).isEqualTo(arrived ? 0 : 1);
    }
  }

  @Test
  @Tag("AC-S2-F14-002-02")
  void twoClicksRecordOneArrival() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID id = allocated(room(1));
      clock.set(ARRIVAL);

      List<Object> answers = race(() -> checkIn(id, null), () -> checkIn(id, null));

      assertThat(codes(answers)).as("repetition %d", i).isEmpty();
      assertThat(events(id)).containsExactly("ALLOCATED", "CHECKED_IN");
      assertThat(outcomes(id)).containsExactly("ALLOCATED", "CHECKED_IN");
    }
  }

  @Test
  @Tag("AC-S2-F14-006-01")
  @Tag("AC-S2-F14-003-05")
  void aMoveAndADepartureOfOneResidentTakeOneSerialOrder() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID id = allocated(room(1));
      clock.set(ARRIVAL);
      checkIn(id, null);
      UUID target = room(1);

      List<Object> answers = race(() -> transfer(id, target, null), () -> checkOut(id, null));

      assertThat(codes(answers))
          .as("repetition %d", i)
          .containsExactly("ASSIGNMENT_STATE_CONFLICT");
      assertThat(count("room_assignment WHERE student_account_id = '" + studentOf(id) + "'"))
          .isEqualTo("TRANSFER".equals(row(id).get("end_reason")) ? 2 : 1);
    }
  }

  @Test
  @Tag("AC-S2-F14-007-04")
  void twoReversalsOfOneDepartureGiveOne() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID id = resident(room(1));
      checkOut(id, null);
      UUID departure = event(id, "CHECKED_OUT");

      List<Object> answers = race(() -> reverse(departure), () -> reverse(departure));

      assertThat(codes(answers))
          .as("repetition %d", i)
          .containsExactly("RESIDENCY_EVENT_NOT_CORRECTABLE");
      assertThat(status(id)).isEqualTo("CHECKED_IN");
    }
  }

  @Test
  @Tag("AC-S2-F14-007-05")
  @Tag("BR-RM-01")
  void aReversedCancellationAndAMoveShareOneLastBed() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID last = room(1);
      UUID cancelled = allocated(last);
      cancel(cancelled);
      UUID mover = resident(room(1));
      UUID cancellation = event(cancelled, "CANCELLED");

      List<Object> answers = race(() -> reverse(cancellation), () -> transfer(mover, last, null));

      assertThat(codes(answers)).as("repetition %d", i).containsExactly("ROOM_CAPACITY_EXCEEDED");
      assertThat(peak(last)).isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F14-004-04")
  void anApprovalAndAWithdrawalDecideTheRequestOnce() {
    for (int i = 0; i < REPETITIONS; i++) {
      clock.set(NOW);
      UUID id = allocated(room(1));
      UUID student = studentOf(id);
      UUID request = request(id);

      List<Object> answers =
          race(
              () -> asStaff(staff, () -> cancellations.approve(request, null)),
              () -> asStudent(student, () -> studentRequests.withdraw(request)));

      assertThat(codes(answers))
          .as("repetition %d", i)
          .containsExactly("CANCELLATION_REQUEST_STATE_CONFLICT");
      String decided =
          jdbc.queryForObject(
              "SELECT status FROM cancellation_request WHERE id = ?", String.class, request);
      assertThat(status(id)).isEqualTo(decided.equals("APPROVED") ? "CANCELLED" : "ALLOCATED");
    }
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  void aBuildingRemovedWhileACommandWaitsEndsItsScope() throws Exception {
    UUID id = allocated(room);
    clock.set(ARRIVAL);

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
            () -> checkIn(id, null),
            () -> {});

    assertThat(answer).isEqualTo("NOT_FOUND");
    assertThat(status(id)).isEqualTo("ALLOCATED");
  }
}
