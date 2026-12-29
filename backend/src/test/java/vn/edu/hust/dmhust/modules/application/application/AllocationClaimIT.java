package vn.edu.hust.dmhust.modules.application.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.ManageRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageAssignmentCancellationHandler;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim.ClaimedApplication;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.application.support.Claims;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * S2-F13 T087: B's rows of the allocation-queue contract r2 §7. The claim runs in a transaction of
 * the test, as in 2.05's; {@link #aCancelledAllocationDoesNotReturnToTheQueue} runs the real 2.05
 * allocation and cancellation.
 */
class AllocationClaimIT extends ApplicationWebIT {

  @Autowired private AllocationClaim claims;
  @Autowired private AllocationQueue queue;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private ManageRoomAssignmentHandler allocations;
  @Autowired private ManageAssignmentCancellationHandler cancellations;

  private record Queued(UUID id, UUID intake, Student student) {}

  /** An approved application (revision 2) of a ranked intake. */
  private Queued queued() {
    Queued q = approved(eligibleStudent(), openIntake());
    closeWindow(q.intake(), NOW.minusSeconds(8 * 86_400), NOW.minusSeconds(86_400));
    return q;
  }

  private Queued approved(Student student, UUID intake) {
    Response s = submitted(student, intake);
    assertThat(approve(s.id(), 1, 0, 1).status()).isEqualTo(200);
    return new Queued(s.id(), intake, student);
  }

  private ClaimedApplication claim(UUID id, long revision) {
    return Claims.asStaff(
        () -> new TransactionTemplate(transactions).execute(tx -> claims.claim(id, revision)));
  }

  private Map<String, Object> row(UUID id) {
    return jdbc.queryForMap("SELECT * FROM accommodation_application WHERE id = ?", id);
  }

  private long claimedAudits(UUID id) {
    return count(
        "SELECT count(*) FROM audit_event WHERE event_type = 'APPLICATION_CLAIMED'"
            + " AND target_id = ?",
        id.toString());
  }

  private boolean inQueue(UUID id) {
    return queue.rankedCandidates(NOW).stream().anyMatch(c -> c.applicationId().equals(id));
  }

  private void refused(UUID id, long revision, String code) {
    Map<String, Object> before = row(id);
    long audits = claimedAudits(id);

    assertThatThrownBy(() -> claim(id, revision))
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.code()).isEqualTo(code));

    assertThat(row(id)).isEqualTo(before);
    assertThat(claimedAudits(id)).isEqualTo(audits);
  }

  @Test
  @Tag("AC-S2-F13-007-01")
  @Tag("AC-S2-F13-004-03")
  @Tag("AC-S2-F13-004-05")
  void aClaimAllocatesTheApplicationAndLocksItAgainstTheStudent() {
    Student student = eligibleStudent();
    Queued q = approved(student, openIntake());

    ClaimedApplication claimed = claim(q.id(), 2);

    assertThat(claimed)
        .isEqualTo(
            new ClaimedApplication(q.id(), 3, student.id(), q.intake(), STAY_START, STAY_END, NOW));
    Map<String, Object> row = row(q.id());
    assertThat(row.get("allocated_at")).isEqualTo(Timestamp.from(NOW));
    assertThat(row.get("status")).isEqualTo("APPROVED");
    assertThat(row.get("revision")).isEqualTo(3L);

    Response edited = edit(student, q.id(), editJson(3, STAY_START, STAY_END));
    assertThat(edited.status()).isEqualTo(409);
    assertThat(edited.errorCode()).isEqualTo("APPLICATION_ALLOCATED");
    Response withdrawn = withdraw(student, q.id(), 3, null);
    assertThat(withdrawn.status()).isEqualTo(409);
    assertThat(withdrawn.errorCode()).isEqualTo("APPLICATION_ALLOCATED");
    assertThat(row(q.id())).isEqualTo(row);
  }

  @Test
  @Tag("AC-S2-F13-007-01")
  void aClaimWritesOneAuditRowWithTheStaffMemberAsActor() {
    Queued q = queued();

    claim(q.id(), 2);

    Map<String, Object> audit =
        jdbc.queryForMap(
            "SELECT actor_account_id, target_type, domain, actor_role FROM audit_event"
                + " WHERE event_type = 'APPLICATION_CLAIMED' AND target_id = ?",
            q.id().toString());
    assertThat(audit.get("actor_account_id"))
        .isEqualTo(HousingPrincipals.ACCOMMODATION_STAFF.accountId());
    assertThat(audit.get("target_type")).isEqualTo("APPLICATION");
    assertThat(audit.get("domain")).isEqualTo("APPLICATION");
    assertThat(audit.get("actor_role")).isEqualTo("ACCOMMODATION_STAFF");
  }

  @Test
  @Tag("AC-S2-F13-007-01")
  void aClaimWithoutATransactionFailsAndChangesNothing() {
    Queued q = queued();
    Map<String, Object> before = row(q.id());

    assertThatThrownBy(() -> Claims.asStaff(() -> claims.claim(q.id(), 2)))
        .isInstanceOf(IllegalStateException.class);

    assertThat(row(q.id())).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F13-007-02")
  void aStaleOrUnapprovedApplicationIsRefused() {
    Queued q = queued();
    refused(q.id(), 1, "APPLICATION_REVISION_CHANGED");

    Response pending = submitted(eligibleStudent(), openIntake());
    refused(pending.id(), 1, "APPLICATION_NOT_APPROVED");

    claim(q.id(), 2);
    refused(q.id(), 3, "APPLICATION_ALREADY_ALLOCATED");

    assertThatThrownBy(() -> claim(UUID.randomUUID(), 1))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("APPLICATION_NOT_FOUND"));
  }

  @Test
  @Tag("AC-S2-F13-007-02")
  @Tag("AC-S2-F13-006-06")
  void theClosingInstantItselfIsTooLate() {
    Queued q = queued();
    closesAt(q.intake(), NOW);
    refused(q.id(), 2, "ALLOCATION_CLOSED");
    assertThat(inQueue(q.id())).isFalse();

    closesAt(q.intake(), NOW.plusSeconds(1));
    assertThat(inQueue(q.id())).isTrue();
    assertThat(claim(q.id(), 2).revision()).isEqualTo(3);
  }

  private void closesAt(UUID intake, Instant at) {
    jdbc.update(
        "UPDATE intake SET allocation_closes_at = ? WHERE id = ?", Timestamp.from(at), intake);
  }

  @Test
  @Tag("AC-S2-F13-007-02")
  void anInactiveOrNonStudyingStudentIsRefusedAndKeepsTheApproval() {
    Queued onLeave = queued();
    setEnrollment(onLeave.student().id(), "ON_LEAVE");
    refused(onLeave.id(), 2, "STUDENT_NOT_STUDYING");
    assertThat(status(onLeave.id())).isEqualTo("APPROVED");

    Queued inactive = queued();
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = ? WHERE id = ?",
        Timestamp.from(NOW),
        inactive.student().id());
    refused(inactive.id(), 2, "ACCOUNT_INACTIVE");
    assertThat(status(inactive.id())).isEqualTo("APPROVED");
  }

  @Test
  @Tag("AC-S2-F13-007-04")
  void aRollbackOfTheCallerLeavesNoTraceOfTheClaim() {
    Queued q = queued();
    Map<String, Object> before = row(q.id());
    int position = position(q.id());

    rolledBackClaim(q.id());

    assertThat(row(q.id())).isEqualTo(before);
    assertThat(claimedAudits(q.id())).isZero();
    assertThat(position(q.id())).isEqualTo(position);
    assertThat(claim(q.id(), 2).revision()).isEqualTo(3);

    Queued open = approved(eligibleStudent(), openIntake());
    rolledBackClaim(open.id());
    assertThat(edit(open.student(), open.id(), editJson(2, STAY_START, STAY_END)).status())
        .isEqualTo(200);
  }

  private void rolledBackClaim(UUID id) {
    assertThatThrownBy(() ->
            Claims.asStaff(() ->
                new TransactionTemplate(transactions)
                    .execute(tx -> {
                      claims.claim(id, 2);
                      throw new IllegalStateException("no bed left");
                    })))
        .hasMessage("no bed left");
  }

  private int position(UUID id) {
    return queue.rankedCandidates(NOW).stream()
        .filter(c -> c.applicationId().equals(id))
        .findFirst()
        .orElseThrow()
        .position();
  }

  @Test
  @Tag("AC-S2-F13-006-07")
  @Tag("AC-S2-F13-007-01")
  void aCancelledAllocationDoesNotReturnToTheQueue() {
    Queued q = queued();
    // First in the shared queue, whatever other tests left in it.
    jdbc.update(
        "UPDATE accommodation_application SET application_time = ? WHERE id = ?",
        Timestamp.from(NOW.minusSeconds(400L * 86_400)),
        q.id());
    LocalDate since = LocalDate.of(2026, 1, 1);
    UUID building = fixtures.building(5);
    UUID room = fixtures.room(building, "3", fixtures.roomType(2, since), since);
    UUID staff = HousingPrincipals.ACCOMMODATION_STAFF.accountId();
    jdbc.update("INSERT INTO staff_scope (account_id) VALUES (?) ON CONFLICT DO NOTHING", staff);
    jdbc.update(
        "INSERT INTO staff_building_assignment (id, account_id, building_id, assigned_at,"
            + " assigned_by) VALUES (?, ?, ?, now(), ?)",
        UUID.randomUUID(),
        staff,
        building,
        staff);

    UUID assignment = Claims.asStaff(() -> allocations.allocate(room, q.id(), 2)).assignment().id();
    Map<String, Object> allocated = row(q.id());
    assertThat(allocated.get("allocated_at")).isEqualTo(Timestamp.from(NOW));
    assertThat(inQueue(q.id())).isFalse();

    Claims.asStaff(() -> cancellations.cancel(assignment, "Sinh viên không đến", null));

    assertThat(scalar("SELECT status FROM room_assignment WHERE id = ?", assignment))
        .isEqualTo("CANCELLED");
    assertThat(inQueue(q.id())).isFalse();
    assertThat(row(q.id())).isEqualTo(allocated);
    assertThat(reviews(q.id())).isEqualTo(1);
  }
}
