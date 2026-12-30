package vn.edu.hust.dmhust.modules.accommodation.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.ManageCancellationRequestHandler;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;
import vn.edu.hust.dmhust.modules.identity.contract.RoleRemovalParticipant;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * D's 2.05 scope check for 2.08 (S2-F17 contract N-05, S2-F14 contract C-15), delegated to A by
 * record 22 D-2: an entry or record is in a staff member's scope when the room it affects is in a
 * building among the member's current buildings (S2-F14 proposal P-11). The cancellation-request
 * entries are written by the real 2.05 handler; the assignment entry stands for the S3 staff
 * commands, which do not exist yet, so it is written straight to the audit trail.
 */
class ResidencyAuditScopeIT extends AccommodationIT {

  @Autowired private List<AccommodationAuditScope> scopes;
  @Autowired private ManageCancellationRequestHandler requests;
  @Autowired private AuditRecorder recorder;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private List<RoleRemovalParticipant> roleRemovals;

  private AccommodationAuditScope scope;
  private IdentityFixtures identity;

  private UUID building;
  private UUID assignment;
  private UUID request;
  private UUID inBuilding;
  private UUID elsewhere;
  private List<UUID> entries;

  @BeforeEach
  void residency() {
    scope =
        scopes.stream()
            .filter(s -> s.domain().equals("RESIDENCY"))
            .reduce((a, b) -> {
              throw new AssertionError("two RESIDENCY scope checks");
            })
            .orElseThrow();
    identity = new IdentityFixtures(jdbc);

    building = fixtures.housing().building(10);
    UUID otherBuilding = fixtures.housing().building(10);
    LocalDate since = LocalDate.of(2026, 1, 1);
    UUID room =
        fixtures.housing().room(building, "3", fixtures.housing().roomType(4, since), since);
    UUID student = fixtures.student();
    assignment =
        fixtures.assignment(
            room, student, "ALLOCATED", LocalDate.of(2027, 1, 10), LocalDate.of(2027, 6, 30));

    inBuilding = staff("scope-in");
    assign(inBuilding, otherBuilding);
    assign(inBuilding, building);
    elsewhere = staff("scope-out");
    assign(elsewhere, otherBuilding);

    // Real 2.05 entries: a submitted request (target CANCELLATION_REQUEST), a refused second
    // submit (target ROOM_ASSIGNMENT) and a withdrawal (target CANCELLATION_REQUEST).
    request = asStudent(student, () -> requests.submit(assignment, "family moved")).id();
    assertThatThrownBy(() -> asStudent(student, () -> requests.submit(assignment, "again")))
        .isInstanceOf(DomainException.class);
    asStudent(student, () -> requests.withdraw(request));
    entries = new ArrayList<>();
    entries.addAll(auditIds(AccommodationAudit.TARGET_REQUEST, request));
    entries.addAll(auditIds(AccommodationAudit.TARGET_ASSIGNMENT, assignment));
    // An S3 staff command's success row on the assignment.
    entries.add(
        write("RESIDENCY", "ROOM_ALLOCATED", AccommodationAudit.TARGET_ASSIGNMENT, assignment));
    assertThat(entries).hasSize(4);
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  @Tag("AC-S2-F17-008-04")
  void staffOfTheAssignmentsBuildingSeeEveryEntryOfTheAssignmentAndItsRequest() {
    assertThat(scope.inScope(inBuilding, entries)).containsExactlyInAnyOrderElementsOf(entries);
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  @Tag("AC-S2-F17-008-04")
  void staffWithoutThatBuildingSeeNone() {
    assertThat(scope.inScope(elsewhere, entries)).isEmpty();
    assertThat(scope.inScope(staff("scope-none"), entries)).as("no building at all").isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  void anAccountWithoutTheAccommodationStaffRoleSeesNone() {
    UUID finance =
        identity.staff(
            IdentityFixtures.email("scope-finance"),
            TestSessions.PASSWORD,
            false,
            RoleCode.FINANCE_STAFF);
    assertThat(scope.inScope(finance, entries)).isEmpty();
    assertThat(scope.recordInScope(finance, "ASSIGNMENT", assignment.toString())).isFalse();
    assertThat(scope.inScope(inBuilding, entries)).as("before the role goes").isNotEmpty();

    // Housing's real reaction to the removal of the role, as identity calls it.
    new TransactionTemplate(transactions)
        .executeWithoutResult(s ->
            roleRemovals.forEach(p ->
                p.roleRemoved(
                    inBuilding,
                    vn.edu.hust.dmhust.modules.identity.contract.RoleCode.ACCOMMODATION_STAFF,
                    elsewhere,
                    "Changed department",
                    Instant.now().plusSeconds(60))));

    assertThat(scope.inScope(inBuilding, entries)).isEmpty();
    assertThat(scope.recordInScope(inBuilding, "ASSIGNMENT", assignment.toString())).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  @Tag("AC-S2-F17-005-03")
  void aRecordIsInScopeOnlyForStaffOfItsBuilding() {
    for (String[] record :
        new String[][] {
          {"ASSIGNMENT", assignment.toString()},
          {AccommodationAudit.TARGET_ASSIGNMENT, assignment.toString()},
          {AccommodationAudit.TARGET_REQUEST, request.toString()}
        }) {
      assertThat(scope.recordInScope(inBuilding, record[0], record[1]))
          .as("in scope: %s %s", record[0], record[1])
          .isTrue();
      assertThat(scope.recordInScope(elsewhere, record[0], record[1]))
          .as("out of scope: %s %s", record[0], record[1])
          .isFalse();
    }
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  @Tag("AC-S2-F17-008-04")
  void anUnknownEntryIsAnsweredLikeAnOutOfScopeOne() {
    UUID unknown = UUID.randomUUID();

    assertThat(scope.inScope(inBuilding, List.of(unknown))).isEmpty();
    assertThat(scope.inScope(inBuilding, List.of(entries.getFirst(), unknown)))
        .containsExactly(entries.getFirst());
    assertThat(scope.inScope(inBuilding, List.of())).isEmpty();
    // An entry naming a record that does not exist, and one whose target is not a 2.05 record.
    UUID dangling =
        write("RESIDENCY", "ROOM_ALLOCATED", AccommodationAudit.TARGET_ASSIGNMENT, unknown);
    UUID foreign = write("RESIDENCY", "ROOM_ALLOCATED", "ASSIGNMENT", "ASG-1");
    assertThat(scope.inScope(inBuilding, List.of(dangling, foreign))).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  @Tag("AC-S2-F17-005-03")
  void anUnknownRecordIsAnsweredLikeAnOutOfScopeOne() {
    String unknown = UUID.randomUUID().toString();

    assertThat(scope.recordInScope(inBuilding, "ASSIGNMENT", unknown)).isFalse();
    assertThat(scope.recordInScope(inBuilding, AccommodationAudit.TARGET_REQUEST, unknown))
        .isFalse();
    assertThat(scope.recordInScope(inBuilding, "ASSIGNMENT", "ASG-1")).as("not a UUID").isFalse();
    assertThat(scope.recordInScope(inBuilding, "APPLICATION", assignment.toString()))
        .as("not a 2.05 record type")
        .isFalse();
    assertThat(scope.recordInScope(inBuilding, null, assignment.toString())).isFalse();
    assertThat(scope.recordInScope(inBuilding, "ASSIGNMENT", null)).isFalse();
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  @Tag("AC-S2-F17-008-04")
  void entriesOfAnotherDomainAreNeverReturned() {
    List<UUID> foreign = new ArrayList<>();
    for (String domain : new String[] {"APPLICATION", "FINANCE", null}) {
      foreign.add(
          write(domain, "ROOM_ALLOCATED", AccommodationAudit.TARGET_ASSIGNMENT, assignment));
      foreign.add(write(domain, "CANCELLATION_REQUEST_SUBMITTED", "CANCELLATION_REQUEST", request));
    }

    List<UUID> asked = new ArrayList<>(foreign);
    asked.addAll(entries);
    assertThat(scope.inScope(inBuilding, asked)).containsExactlyInAnyOrderElementsOf(entries);
  }

  @Test
  @Tag("AC-S2-F14-009-06")
  @Tag("BR-AUTH-04")
  @Tag("AC-S2-F17-008-04")
  @Tag("AC-S2-F17-005-03")
  void aBuildingChangeAppliesOnTheNextCall() {
    jdbc.update(
        "UPDATE staff_building_assignment SET ended_at = now(), ended_by = account_id,"
            + " end_reason = 'REMOVED' WHERE account_id = ? AND building_id = ?",
        inBuilding,
        building);

    assertThat(scope.inScope(inBuilding, entries)).isEmpty();
    assertThat(scope.recordInScope(inBuilding, "ASSIGNMENT", assignment.toString())).isFalse();
  }

  private UUID staff(String prefix) {
    return identity.staff(
        IdentityFixtures.email(prefix), TestSessions.PASSWORD, false, RoleCode.ACCOMMODATION_STAFF);
  }

  private void assign(UUID account, UUID buildingId) {
    jdbc.update("INSERT INTO staff_scope (account_id) VALUES (?) ON CONFLICT DO NOTHING", account);
    jdbc.update(
        "INSERT INTO staff_building_assignment (id, account_id, building_id, assigned_at,"
            + " assigned_by) VALUES (?, ?, ?, now(), ?)",
        UUID.randomUUID(),
        account,
        buildingId,
        account);
  }

  private List<UUID> auditIds(String targetType, UUID targetId) {
    return jdbc.queryForList(
        "SELECT id FROM audit_event WHERE domain = 'RESIDENCY' AND target_type = ?"
            + " AND target_id = ?",
        UUID.class,
        targetType,
        targetId.toString());
  }

  /** One audit row by a fresh actor, in its own transaction; {@code domain} may be null. */
  private UUID write(String domain, String event, String targetType, Object targetId) {
    UUID actor = UUID.randomUUID();
    AuditEntry entry =
        AuditEntry.byUser(actor, event, targetType, targetId.toString(), null, Map.of("n", 1));
    AuditEntry withDomain =
        domain == null
            ? entry
            : entry.withContext(
                new AuditContext(
                    domain, "SYNTHETIC_ROLE", Instant.parse("2027-01-10T05:00:00Z"), null));
    new TransactionTemplate(transactions).executeWithoutResult(s -> recorder.record(withDomain));
    return jdbc.queryForObject(
        "SELECT id FROM audit_event WHERE actor_account_id = ?", UUID.class, actor);
  }
}
