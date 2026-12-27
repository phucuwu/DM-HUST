package vn.edu.hust.dmhust.modules.application.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;

/** S2-F13 T100: 2.04's answer to 2.08's scope check, rule "all" (notification-producer r1 §1). */
class ApplicationAuditScopeIT extends ApplicationWebIT {

  private static final UUID STAFF = HousingPrincipals.ACCOMMODATION_STAFF.accountId();

  @Autowired private List<AccommodationAuditScope> scopes;

  private AccommodationAuditScope scope;

  @BeforeEach
  void theOneApplicationScope() {
    List<AccommodationAuditScope> own =
        scopes.stream().filter(s -> s.domain().equals("APPLICATION")).toList();
    assertThat(own).hasSize(1);
    scope = own.getFirst();
  }

  private List<UUID> entries(UUID target) {
    return jdbc.queryForList(
        "SELECT id FROM audit_event WHERE target_id = ?", UUID.class, target.toString());
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void everyApplicationEntryIsInScopeAndNoOtherId() {
    UUID intake = openIntake();
    Appealed a = appealed(intake);
    List<UUID> own = new java.util.ArrayList<>(entries(a.application()));
    own.addAll(entries(a.appeal()));
    assertThat(own).hasSizeGreaterThanOrEqualTo(3);
    UUID foreign = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO audit_event (id, occurred_at, actor_type, event_type, target_type, target_id,"
            + " outcome, domain) VALUES (?, now(), 'SYSTEM', 'ROOM_ALLOCATED', 'ROOM_ASSIGNMENT',"
            + " ?, 'SUCCESS', 'RESIDENCY')",
        foreign,
        UUID.randomUUID().toString());

    List<UUID> asked = new java.util.ArrayList<>(own);
    asked.add(foreign);
    asked.add(UUID.randomUUID());

    assertThat(scope.inScope(STAFF, asked)).containsExactlyInAnyOrderElementsOf(own);
    assertThat(scope.inScope(UUID.randomUUID(), own)).as("no building rule").hasSameSizeAs(own);
    assertThat(scope.inScope(STAFF, Set.of())).isEmpty();
  }

  @Test
  @Tag("AC-S2-F13-009-03")
  void onlyExistingRecordsOfThisProcessAreInScope() {
    UUID intake = openIntake();
    Appealed a = appealed(intake);

    assertThat(scope.recordInScope(STAFF, "APPLICATION", a.application().toString())).isTrue();
    assertThat(scope.recordInScope(STAFF, "APPEAL", a.appeal().toString())).isTrue();
    assertThat(scope.recordInScope(STAFF, "INTAKE", intake.toString())).isTrue();

    assertThat(scope.recordInScope(STAFF, "APPEAL", a.application().toString())).isFalse();
    assertThat(scope.recordInScope(STAFF, "INVOICE", a.application().toString())).isFalse();
    assertThat(scope.recordInScope(STAFF, "APPLICATION", UUID.randomUUID().toString())).isFalse();
    assertThat(scope.recordInScope(STAFF, "APPLICATION", "APP-2026-000001")).isFalse();
    assertThat(scope.recordInScope(STAFF, "APPLICATION", null)).isFalse();
  }
}
