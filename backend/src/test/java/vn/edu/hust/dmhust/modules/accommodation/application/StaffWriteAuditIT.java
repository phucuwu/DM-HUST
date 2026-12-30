package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;

/**
 * AC-S2-F14-009-03 for the staff writes: each leaves exactly one audit entry, written in the
 * transaction of the write, with who did what to which record, the values before and after, the
 * reason and both times. The student's own writes are in {@code CancellationRequestIT}, the
 * clearance ones in the S5 tests.
 */
class StaffWriteAuditIT extends ResidencyIT {

  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);

  /** An audit entry with its values as text. */
  private record Entry(Map<String, String> before, Map<String, String> after) {}

  @Test
  @Tag("AC-S2-F14-009-03")
  void anAllocationAndTheCandidatesItSkippedAreOneEntry() {
    Applied skipped = apply(studying(), 2, FEB_1, JUN_30);
    enrollment(skipped.student(), "ON_LEAVE");
    Applied chosen = apply(studying(), 1, FEB_1, JUN_30);

    Entry entry =
        audited(
            "ROOM_ALLOCATED",
            "ROOM_ASSIGNMENT",
            null,
            NOW,
            () -> allocate(room, chosen).assignment().id());

    assertThat(entry.before()).isEmpty();
    assertThat(entry.after())
        .containsEntry("status", "ALLOCATED")
        .containsEntry("roomId", room.toString())
        .containsEntry("applicationId", chosen.id().toString())
        .containsEntry("startDate", "2027-02-01")
        .containsEntry("expectedEndDate", "2027-06-30");
    assertThat(entry.after().get("skips"))
        .contains(skipped.id().toString(), "NOT_STUDYING")
        .doesNotContain(chosen.id().toString());
  }

  @Test
  @Tag("AC-S2-F14-009-03")
  void anArrivalAMoveAndADepartureShowBothSidesAndBothTimes() {
    UUID id = allocated(room);
    UUID target = room(1);
    clock.set(hanoi(FEB_1, 12));

    Entry arrival =
        audited(
            "CHECK_IN_RECORDED",
            "ROOM_ASSIGNMENT",
            null,
            ARRIVAL,
            () -> {
              checkIn(id, ARRIVAL);
              return id;
            });
    assertThat(arrival.before()).containsEntry("status", "ALLOCATED");
    assertThat(arrival.after())
        .containsEntry("status", "CHECKED_IN")
        .containsEntry("checkedInAt", ARRIVAL.toString());

    clock.set(hanoi(MAR_1, 12));
    UUID[] created = new UUID[1];
    Entry move =
        audited(
            "ROOM_TRANSFERRED",
            "RESIDENCY_EVENT",
            "Broken heater",
            hanoi(MAR_1, 9),
            () -> {
              created[0] = transfer(id, target, hanoi(MAR_1, 9)).created().assignment().id();
              return event(created[0], "TRANSFERRED_IN");
            });
    assertThat(move.before())
        .containsEntry("assignmentId", id.toString())
        .containsEntry("roomId", room.toString())
        .containsEntry("status", "CHECKED_OUT");
    assertThat(move.after())
        .containsEntry("assignmentId", created[0].toString())
        .containsEntry("roomId", target.toString())
        .containsEntry("status", "CHECKED_IN");

    clock.set(hanoi(MAR_1, 18));
    Entry departure =
        audited(
            "CHECK_OUT_RECORDED",
            "ROOM_ASSIGNMENT",
            "Leaves early",
            hanoi(MAR_1, 15),
            () -> {
              checkOut(created[0], hanoi(MAR_1, 15));
              return created[0];
            });
    assertThat(departure.before()).containsEntry("status", "CHECKED_IN");
    assertThat(departure.after())
        .containsEntry("status", "CHECKED_OUT")
        .containsEntry("checkedOutAt", hanoi(MAR_1, 15).toString())
        .containsEntry("clearanceStatus", "PENDING");
  }

  @Test
  @Tag("AC-S2-F14-009-03")
  void aCancellationAndADecisionShowWhatBecameOfTheAssignment() {
    UUID cancelled = allocated(room);
    Entry cancellation =
        audited(
            "ASSIGNMENT_CANCELLED",
            "ROOM_ASSIGNMENT",
            "Never came",
            NOW,
            () -> {
              cancel(cancelled);
              return cancelled;
            });
    assertThat(cancellation.before()).containsEntry("status", "ALLOCATED");
    assertThat(cancellation.after())
        .containsEntry("status", "CANCELLED")
        .containsEntry("cancellationKind", "STAFF");

    UUID wanted = allocated(room);
    UUID request = request(wanted);
    Entry approval =
        audited(
            "CANCELLATION_REQUEST_APPROVED",
            "CANCELLATION_REQUEST",
            "Agreed",
            NOW,
            () -> {
              asStaff(staff, () -> cancellations.approve(request, "Agreed"));
              return request;
            });
    assertThat(approval.before()).containsEntry("status", "PENDING");
    assertThat(approval.after())
        .containsEntry("status", "APPROVED")
        .containsEntry("assignmentId", wanted.toString())
        .containsEntry("assignmentStatus", "CANCELLED");

    UUID kept = allocated(room);
    UUID refused = request(kept);
    Entry rejection =
        audited(
            "CANCELLATION_REQUEST_REJECTED",
            "CANCELLATION_REQUEST",
            "Too late",
            NOW,
            () -> {
              asStaff(staff, () -> cancellations.reject(refused, "Too late"));
              return refused;
            });
    assertThat(rejection.before()).containsEntry("status", "PENDING");
    assertThat(rejection.after())
        .containsEntry("status", "REJECTED")
        .containsEntry("assignmentStatus", "ALLOCATED");
  }

  @Test
  @Tag("AC-S2-F14-009-03")
  @Tag("AC-S2-F14-007-07")
  void aContinuationAndItsReversalShowBothStayPeriods() {
    UUID student = studying();
    UUID previous = allocated(room, student, FEB_1, JUN_30);
    UUID next = allocated(room(1), student, JUL_1, DEC_31);
    clock.set(ARRIVAL);
    checkIn(previous, null);
    Instant move = hanoi(JUL_1, 10);
    clock.set(hanoi(JUL_1, 12));

    Entry continuation =
        audited(
            "STAY_CONTINUED",
            "RESIDENCY_EVENT",
            null,
            move,
            () -> {
              checkIn(next, move);
              return event(next, "CONTINUED_IN");
            });
    assertThat(continuation.before())
        .containsEntry("assignmentId", previous.toString())
        .containsEntry("status", "CHECKED_OUT");
    assertThat(continuation.after())
        .containsEntry("assignmentId", next.toString())
        .containsEntry("status", "CHECKED_IN");

    Entry reversal = reversed(event(next, "CONTINUED_IN"), move, "CHECKED_IN", "ALLOCATED");
    assertThat(reversal.before())
        .containsEntry("previousAssignmentId", previous.toString())
        .containsEntry("previousStatus", "CHECKED_OUT");
    assertThat(reversal.after()).containsEntry("previousStatus", "CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F14-009-03")
  @Tag("AC-S2-F14-007-04")
  @Tag("AC-S2-F14-007-05")
  @Tag("AC-S2-F14-007-06")
  void everyKindOfReversalNamesTheEventItUndoesAndTheValuesItRestores() {
    UUID cancelled = allocated(room);
    cancel(cancelled);
    reversed(event(cancelled, "CANCELLED"), NOW, "CANCELLED", "ALLOCATED");

    clock.set(NOW);
    UUID source = resident(room);
    clock.set(hanoi(MAR_1, 9));
    UUID created = transfer(source, room(1), null).created().assignment().id();
    clock.set(hanoi(MAR_1, 14));
    checkOut(created, null);

    clock.set(hanoi(MAR_1, 18));
    reversed(event(created, "CHECKED_OUT"), hanoi(MAR_1, 14), "CHECKED_OUT", "CHECKED_IN");
    Entry move =
        reversed(event(created, "TRANSFERRED_IN"), hanoi(MAR_1, 9), "CHECKED_IN", "REVERSED");
    assertThat(move.before())
        .containsEntry("previousAssignmentId", source.toString())
        .containsEntry("previousStatus", "CHECKED_OUT");
    assertThat(move.after()).containsEntry("previousStatus", "CHECKED_IN");
    reversed(event(source, "CHECKED_IN"), ARRIVAL, "CHECKED_IN", "ALLOCATED");
  }

  @Test
  @Tag("AC-S2-F14-009-03")
  void aRefusedAllocationLeavesOnlyItsRejectedEntry() {
    apply(studying(), 2, FEB_1, JUN_30);
    Applied later = apply(studying(), 1, FEB_1, JUN_30);
    assertRefusal("ROOM_ALLOCATED", room, "CANDIDATE_OUT_OF_ORDER", () -> allocate(room, later));
  }

  @Test
  @Tag("AC-S2-F14-009-03")
  void aRefusedReversalLeavesOnlyItsRejectedEntry() {
    UUID source = resident(room);
    clock.set(hanoi(MAR_1, 9));
    transfer(source, room(1), null);
    UUID arrival = event(source, "CHECKED_IN");
    assertRefusal(
        "RESIDENCY_EVENT_REVERSED",
        arrival,
        "REVERSAL_BLOCKED_BY_LATER_EVENT",
        () -> reverse(arrival));
  }

  /** Reverses the event and checks its entry; the reversal takes effect when the event did. */
  private Entry reversed(UUID event, Instant effectiveAt, String from, String to) {
    Entry entry =
        audited(
            "RESIDENCY_EVENT_REVERSED",
            "RESIDENCY_EVENT",
            "Recorded by mistake",
            effectiveAt,
            () -> {
              ResidencyEvent reversal = reverse(event);
              return reversal.id();
            });
    assertThat(entry.before()).containsEntry("status", from);
    assertThat(entry.after())
        .containsEntry("status", to)
        .containsEntry("targetEventId", event.toString());
    return entry;
  }

  /** Runs one staff write, which returns the record it is about, and checks its one entry. */
  private Entry audited(
      String event, String targetType, String reason, Instant effectiveAt, Supplier<UUID> write) {
    long entries = count("audit_event");
    UUID target = write.get();
    assertThat(count("audit_event")).as("one entry for %s", event).isEqualTo(entries + 1);

    List<Map<String, Object>> found = fixtures.auditRows(event, target, "SUCCESS");
    assertThat(found).hasSize(1);
    Map<String, Object> audit = found.getFirst();
    assertThat(audit)
        .containsEntry("actor_type", "USER")
        .containsEntry("actor_account_id", staff)
        .containsEntry("actor_role", "ACCOMMODATION_STAFF")
        .containsEntry("domain", "RESIDENCY")
        .containsEntry("target_type", targetType)
        .containsEntry("reason", reason)
        .containsEntry("effective_at", Timestamp.from(effectiveAt))
        .containsEntry("occurred_at", Timestamp.from(clock.instant()));
    UUID id = (UUID) audit.get("id");
    // xmin is the transaction that wrote a row; every staff write appends one outcome.
    assertThat(
            count(
                "assignment_outcome o JOIN audit_event a ON a.xmin::text = o.xmin::text"
                    + " WHERE a.id = '"
                    + id
                    + "'"))
        .as("%s is written in the transaction of its outcome", event)
        .isEqualTo(1);
    return new Entry(values(id, "old_values"), values(id, "new_values"));
  }

  private Map<String, String> values(UUID audit, String column) {
    Map<String, String> values = new LinkedHashMap<>();
    jdbc.query(
        "SELECT v.key, v.value FROM audit_event a, jsonb_each_text(a."
            + column
            + ") v"
            + " WHERE a.id = ?",
        r -> {
          values.put(r.getString("key"), r.getString("value"));
        },
        audit);
    return values;
  }
}
