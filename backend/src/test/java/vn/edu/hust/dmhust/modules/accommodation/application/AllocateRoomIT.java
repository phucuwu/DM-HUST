package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.support.AllocationIT;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * S2-F14 T062: one allocation at a time, on PostgreSQL. 2.04 is a test-scope double, so the
 * application changes shown here are not evidence of 2.04's own behavior (T065).
 */
class AllocateRoomIT extends AllocationIT {

  private static final Instant JAN_31 = Instant.parse("2027-01-31T17:00:00Z");

  @Test
  @Tag("AC-S2-F14-001-01")
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-RM-40")
  void anAllocationWritesTheAssignmentItsEventAuditAndOutcomeTogether() {
    Applied candidate = apply();
    long sequence =
        jdbc.queryForObject(
            "SELECT COALESCE(max(sequence), 0) FROM assignment_outcome", Long.class);

    StaffAssignmentResult result = allocate(room, candidate);

    UUID id = result.assignment().id();
    Map<String, Object> row = fixtures.assignmentRow(id);
    assertThat(row)
        .containsEntry("status", "ALLOCATED")
        .containsEntry("room_id", room)
        .containsEntry("student_account_id", candidate.student())
        .containsEntry("application_id", candidate.id())
        .containsEntry("created_by", staff)
        .containsEntry("stay_id", null);
    assertThat(row.get("start_date")).hasToString("2027-02-01");
    assertThat(row.get("expected_end_date")).hasToString("2027-06-30");
    assertThat(result.assignment().reservation().from()).isEqualTo(JAN_31);
    assertThat(result.assignment().reservation().until())
        .isEqualTo(Instant.parse("2027-06-30T17:00:00Z"));
    assertThat(result.skips()).isEmpty();

    Map<String, Object> event =
        jdbc.queryForMap("SELECT * FROM residency_event WHERE assignment_id = ?", id);
    assertThat(event)
        .containsEntry("event_type", "ALLOCATED")
        .containsEntry("actor_account_id", staff);
    Map<String, Object> outcome =
        jdbc.queryForMap("SELECT * FROM assignment_outcome WHERE assignment_id = ?", id);
    assertThat(outcome)
        .containsEntry("outcome_type", "ALLOCATED")
        .containsEntry("event_id", event.get("id"))
        .containsEntry("sequence", sequence + 1)
        .containsEntry("student_account_id", candidate.student())
        .containsEntry("room_id", room);
    assertThat(fixtures.auditRows("ROOM_ALLOCATED", id, "SUCCESS"))
        .singleElement()
        .satisfies(audit ->
            assertThat(audit)
                .containsEntry("actor_account_id", staff)
                .containsEntry("target_type", "ROOM_ASSIGNMENT")
                .containsEntry("domain", "RESIDENCY")
                .containsEntry("actor_role", "ACCOMMODATION_STAFF"));
    assertThat(
            jdbc.queryForObject(
                "SELECT allocated_at IS NOT NULL FROM accommodation_application WHERE id = ?",
                Boolean.class,
                candidate.id()))
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void aLowerCandidateIsAllocatedOnlyWhenEveryHigherOneIsSkipped() {
    Applied qualifies = apply(studying(), 2, FEB_1, JUN_30);
    Applied notStudying = apply(studying(), 1, FEB_1, JUN_30);
    enrollment(notStudying.student(), "ON_LEAVE");
    Applied inactive = apply(studying(), 1, FEB_1, JUN_30);
    active(inactive.student(), false);
    Applied overlapping = apply(studying(), 1, FEB_1, JUN_30);
    fixtures.assignment(room(1), overlapping.student(), "ALLOCATED", FEB_1, FEB_1);
    Applied noCapacity = apply(studying(), 1, FEB_1, JUN_30.plusDays(1));
    LocalDate jul1 = JUN_30.plusDays(1);
    fixtures.assignment(room, fixtures.student(), "ALLOCATED", jul1, null);
    fixtures.assignment(room, fixtures.student(), "ALLOCATED", jul1, null);
    Applied last = apply();

    assertRefused(room, last, "CANDIDATE_OUT_OF_ORDER");

    allocate(room, qualifies);
    StaffAssignmentResult result = allocate(room, last);

    assertThat(skipsOf(result.assignment().id()))
        .extracting(
            s -> s.get("skipped_application_id"),
            s -> s.get("queue_position"),
            s -> s.get("reason_code"))
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(notStudying.id(), 1, "NOT_STUDYING"),
            org.assertj.core.groups.Tuple.tuple(inactive.id(), 2, "ACCOUNT_INACTIVE"),
            org.assertj.core.groups.Tuple.tuple(overlapping.id(), 3, "OVERLAPPING_ASSIGNMENT"),
            org.assertj.core.groups.Tuple.tuple(noCapacity.id(), 4, "NO_CAPACITY_FOR_STAY"));
    assertThat(queue.rankedCandidates(clock.instant()))
        .extracting(c -> c.applicationId())
        .containsExactly(notStudying.id(), inactive.id(), overlapping.id(), noCapacity.id());
  }

  @Test
  @Tag("AC-S2-F14-001-03")
  void aPreferenceForAnotherRoomAndAMissingGenderNeverBlock() {
    Applied candidate = apply(); // prefers "Building Z, please"
    assertThat(
            jdbc.queryForObject(
                "SELECT gender FROM student WHERE account_id = ?",
                String.class,
                candidate.student()))
        .isNull();

    assertThat(allocate(room, candidate).skips()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-001-04")
  void theCutoffIsExclusive() {
    Applied early = apply();
    Applied late = apply();
    clock.set(CLOSES.minusSeconds(1));
    allocate(room, early);

    clock.set(CLOSES);

    assertRefused(room, late, "ALLOCATION_CLOSED");
  }

  @Test
  @Tag("AC-S2-F14-001-04")
  void aLockWaitCannotCarryAnAllocationPastTheCutoff() throws Exception {
    Applied candidate = apply();
    clock.set(CLOSES.minusSeconds(1));
    Map<String, Object> before = trace(room, candidate);

    Object answer =
        whileHolding(
            () -> jdbc.queryForList("SELECT id FROM room WHERE id = ? FOR UPDATE", room),
            () -> allocate(room, candidate),
            () -> clock.set(CLOSES));

    assertThat(answer).isEqualTo("ALLOCATION_CLOSED");
    assertThat(trace(room, candidate)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F14-001-05")
  @Tag("AC-S2-F14-001-10")
  void anIneligibleOrStaleApplicationIsRefusedAndKept() {
    Applied notStudying = apply();
    enrollment(notStudying.student(), "GRADUATED");
    assertRefused(room, notStudying, "STUDENT_NOT_STUDYING");

    Applied edited = apply();
    assertRefused(
        room, new Applied(edited.id(), edited.student(), 2), "APPLICATION_REVISION_CHANGED");

    Applied inReview = apply();
    jdbc.update(
        "UPDATE accommodation_application SET status = 'UNDER_REVIEW' WHERE id = ?", inReview.id());
    assertRefused(room, inReview, "APPLICATION_NOT_APPROVED");

    allocate(room, edited);
    assertRefused(room, edited, "APPLICATION_REVISION_CHANGED");
    assertRefused(
        room, new Applied(edited.id(), edited.student(), 4), "APPLICATION_ALREADY_ALLOCATED");
  }

  @Test
  @Tag("AC-S2-F14-001-06")
  @Tag("BR-RM-05")
  @Tag("BR-RM-52")
  @Tag("BR-RM-53")
  @Tag("BR-RT-22")
  void onlyAnAvailableRoomWithAnActiveCurrentTypeIsAllocated() {
    Applied candidate = apply();
    for (String status : new String[] {"UNDER_MAINTENANCE", "INACTIVE"}) {
      jdbc.update("UPDATE room SET status = ? WHERE id = ?", status, room);
      assertRefused(room, candidate, "ROOM_NOT_ALLOCATABLE");
    }

    UUID scheduled = fixtures.housing().room(building, "3", type(2, "INACTIVE"), SINCE);
    LocalDate tomorrow = LocalDate.of(2027, 1, 11);
    fixtures.housing().association(scheduled, type(2, "ACTIVE"), tomorrow);
    assertRefused(scheduled, candidate, "ROOM_NOT_ALLOCATABLE");

    clock.set(Instant.parse("2027-01-10T17:00:00Z")); // 00:00 on 11 January
    allocate(scheduled, candidate);
  }

  @Test
  @Tag("AC-S2-F14-001-07")
  @Tag("BR-RM-01")
  @Tag("BR-RM-56")
  @Tag("BR-RT-11")
  void capacityIsCheckedInEveryIntervalOfTheStay() {
    LocalDate may1 = LocalDate.of(2027, 5, 1);
    fixtures.housing().association(room, type(1, "ACTIVE"), may1); // two beds, then one
    UUID resident = fixtures.student();
    fixtures.assignment(room, resident, "ALLOCATED", FEB_1, may1);

    assertRefused(room, apply(), "ROOM_CAPACITY_EXCEEDED");

    jdbc.update(
        "UPDATE room_assignment SET expected_end_date = ?, reserved_until = ?"
            + " WHERE student_account_id = ?",
        may1.minusDays(1),
        java.sql.Timestamp.from(Instant.parse("2027-04-30T17:00:00Z")),
        resident);
    UUID first = queue.rankedCandidates(clock.instant()).getFirst().applicationId();
    asStaff(staff, () -> allocations.allocate(room, first, 3));
    assertThat(jdbc.queryForObject("SELECT status FROM room WHERE id = ?", String.class, room))
        .isEqualTo("AVAILABLE");
  }

  @Test
  @Tag("AC-S2-F14-001-11")
  @Tag("BR-RM-01")
  @Tag("BR-RM-40")
  void aResidentCountsUntilTheirExpectedEndAlsoForTheirOwnNextStay() {
    UUID single = room(1);
    UUID resident = studying();
    fixtures.assignment(single, resident, "CHECKED_IN", LocalDate.of(2026, 9, 1), FEB_1);
    Applied tooEarly = apply(studying(), 0, FEB_1, JUN_30);
    assertRefused(single, tooEarly, "ROOM_CAPACITY_EXCEEDED");

    Applied own = apply(resident, 2, FEB_1.plusDays(1), LocalDate.of(2027, 3, 31));
    allocate(single, own);
    Applied next = apply(studying(), 1, LocalDate.of(2027, 4, 1), JUN_30);
    allocate(single, next);
  }

  @Test
  @Tag("AC-S2-F14-001-09")
  void anOverlappingAssignmentOfTheStudentRefusesAnother() {
    Applied candidate = apply();
    UUID existing =
        fixtures.assignment(room(1), candidate.student(), "ALLOCATED", JUN_30, JUN_30.plusDays(9));
    Map<String, Object> before = fixtures.assignmentRow(existing);

    assertRefused(room, candidate, "STUDENT_ASSIGNMENT_OVERLAP");

    assertThat(fixtures.assignmentRow(existing)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F14-001-12")
  void anInactiveAccountIsRefusedUntilItIsReactivated() {
    Applied candidate = apply();
    active(candidate.student(), false);
    assertRefused(room, candidate, "STUDENT_ACCOUNT_INACTIVE");

    active(candidate.student(), true);
    allocate(room, candidate);
  }

  @Test
  @Tag("AC-S2-F14-001-10")
  void anUnavailableProducerHoldsTheAllocation() {
    Applied candidate = apply();
    queue.failWith(new DataAccessResourceFailureException("no connection"));

    assertRefused(room, candidate, "ALLOCATION_HELD");
  }

  @Test
  @Tag("AC-S2-F14-001-10")
  void aFailureAfterTheClaimLeavesNothingBehind() {
    Applied candidate = apply();
    Map<String, Object> before = trace(room, candidate);
    // The last write of the transaction fails: the outcome's type is refused by the database.
    jdbc.execute(
        "ALTER TABLE assignment_outcome ADD CONSTRAINT ck_test_refuse CHECK (room_id <> '"
            + room
            + "') NOT VALID");
    try {
      assertThatThrownBy(() -> allocate(room, candidate)).isInstanceOf(RuntimeException.class);
    } finally {
      jdbc.execute("ALTER TABLE assignment_outcome DROP CONSTRAINT ck_test_refuse");
    }

    assertThat(trace(room, candidate)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F14-009-02")
  @Tag("BR-AUTH-04")
  void aRoomOutsideTheScopeAndAMissingRoomOrApplicationAreNotFoundWithoutATrace() {
    Applied candidate = apply();
    UUID elsewhere = fixtures.room();
    Map<String, Object> before = trace(elsewhere, candidate);
    long audits = count("audit_event WHERE event_type = 'ROOM_ALLOCATED'");

    for (UUID target : new UUID[] {elsewhere, UUID.randomUUID()}) {
      assertThatThrownBy(() -> allocate(target, candidate))
          .isInstanceOfSatisfying(
              DomainException.class, e -> assertThat(e.code()).isEqualTo("NOT_FOUND"));
    }
    assertThatThrownBy(() -> allocate(room, new Applied(UUID.randomUUID(), candidate.student(), 1)))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("NOT_FOUND"));

    assertThat(trace(elsewhere, candidate)).isEqualTo(before);
    assertThat(count("audit_event WHERE event_type = 'ROOM_ALLOCATED'")).isEqualTo(audits);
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
