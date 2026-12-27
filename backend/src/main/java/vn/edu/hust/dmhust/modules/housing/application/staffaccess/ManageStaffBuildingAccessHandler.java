package vn.edu.hust.dmhust.modules.housing.application.staffaccess;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeReadRepository;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.repository.write.StaffScopeWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.contract.RoleHolders;
import vn.edu.hust.dmhust.modules.identity.contract.RoleRemovalParticipant;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Accommodation Staff building assignments (S2-F12 slice S7, US-S2-F12-008). A change locks the
 * target's {@code user_account} row (share), then its {@code staff_scope} row (update), then its
 * assignment rows (data-model.md section 3), so changes to one target serialize and no role removal
 * overtakes them (AC-S2-F12-008-06, 008-07).
 */
@Service
public class ManageStaffBuildingAccessHandler implements RoleRemovalParticipant {

  /** The change's reason: 1 to 500 characters (http-api S7), below the audit's own limit. */
  private static final int MAX_REASON = 500;

  public static final String CHANGED_EVENT = "STAFF_BUILDINGS_CHANGED";
  public static final String ENDED_EVENT = "STAFF_BUILDINGS_ENDED";
  static final String TARGET = "STAFF_BUILDING_ACCESS";

  private final HousingActor actor;
  private final AccountStatusQuery accounts;
  private final RoleHolders roles;
  private final StaffScopeWriteRepository scopes;
  private final StaffScopeReadRepository reads;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S2-F12-008
  public ManageStaffBuildingAccessHandler(
      HousingActor actor,
      AccountStatusQuery accounts,
      RoleHolders roles,
      StaffScopeWriteRepository scopes,
      StaffScopeReadRepository reads,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.actor = actor;
    this.accounts = accounts;
    this.roles = roles;
    this.scopes = scopes;
    this.reads = reads;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * Adds and removes buildings of another Accommodation Staff member, with a reason
   * (AC-S2-F12-008-02). The buildings may lie outside the actor's own scope (008-05). The target's
   * roles and sessions are untouched; its scope revision advances, so its next request sees the
   * change (008-04). Adding an assigned building or removing an unassigned one changes nothing.
   *
   * @throws DomainException {@code SELF_ASSIGNMENT} (403) for the actor's own assignments; {@code
   *     VALIDATION_FAILED} for a missing reason, no building, a building in both lists or one that
   *     does not exist; {@code NOT_FOUND} for an unknown account; {@code NOT_ACCOMMODATION_STAFF}
   *     (409) for a target without the role (008-03). Nothing changes in any of these cases.
   */
  // TRACE: US-S2-F12-008 AC-S2-F12-008-02 AC-S2-F12-008-03 AC-S2-F12-008-04 AC-S2-F12-008-05
  // TRACE: AC-S2-F12-008-06
  public StaffBuildingAccessResult change(
      UUID target, List<UUID> add, List<UUID> remove, String reason) {
    UUID by = actor.require(Operation.STAFF_BUILDING_ASSIGN);
    if (by.equals(target)) {
      throw DomainException.forbidden(
          "SELF_ASSIGNMENT",
          "Your own building assignments are changed by another Accommodation Staff member.");
    }
    List<ValidationError> details = new ArrayList<>();
    String why = reason(reason, details);
    Set<UUID> adding = distinct(add, "add", details);
    Set<UUID> removing = distinct(remove, "remove", details);
    if (adding.isEmpty() && removing.isEmpty() && details.isEmpty()) {
      details.add(new ValidationError("add", "REQUIRED", "Name a building to add or remove."));
    }
    if (adding.stream().anyMatch(removing::contains)) {
      details.add(new ValidationError("remove", "CONFLICTING", "Also appears in add."));
    }
    if (!details.isEmpty()) {
      throw DomainException.validation(details);
    }
    return transaction.execute(status -> {
      requireBuildings(adding, false, "add");
      requireBuildings(removing, true, "remove");
      if (accounts.lockForShare(target).isEmpty()) {
        throw DomainException.notFound();
      }
      if (!roles.holds(target, RoleCode.ACCOMMODATION_STAFF)) {
        throw HousingError.NOT_ACCOMMODATION_STAFF.exception();
      }
      long revision = scopes.lockScope(target);
      Set<UUID> previous = scopes.openBuildings(target);
      Set<UUID> toAdd = new LinkedHashSet<>(adding);
      toAdd.removeAll(previous);
      Set<UUID> toEnd = new LinkedHashSet<>(removing);
      toEnd.retainAll(previous);
      if (toAdd.isEmpty() && toEnd.isEmpty()) {
        return result(target, revision, false);
      }
      Instant now = now();
      scopes.end(target, toEnd, by, now, StaffScopeWriteRepository.REMOVED);
      scopes.assign(target, toAdd, by, now);
      long next = scopes.advance(target);
      Set<UUID> after = new LinkedHashSet<>(previous);
      after.removeAll(toEnd);
      after.addAll(toAdd);
      audit.record(
          AuditEntry.byUser(
                  by,
                  CHANGED_EVENT,
                  TARGET,
                  target.toString(),
                  values(previous, revision),
                  values(after, next))
              .withReason(why));
      return result(target, next, true);
    });
  }

  /**
   * Ends every assignment of an account that lost the Accommodation Staff role, in the role
   * change's transaction (AC-S2-F12-008-07; [DEC12] BA-1, option A). The rows stay as history; a
   * role granted again starts with no building.
   */
  // TRACE: US-S2-F12-008 AC-S2-F12-008-07
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void roleRemoved(UUID accountId, RoleCode role, UUID actorId, String reason, Instant at) {
    if (role != RoleCode.ACCOMMODATION_STAFF) {
      return;
    }
    long revision = scopes.lockScope(accountId);
    Set<UUID> previous = scopes.openBuildings(accountId);
    if (previous.isEmpty()) {
      return;
    }
    scopes.endAll(accountId, actorId, at, StaffScopeWriteRepository.ROLE_REMOVED);
    long next = scopes.advance(accountId);
    audit.record(
        AuditEntry.byUser(
                actorId,
                ENDED_EVENT,
                TARGET,
                accountId.toString(),
                values(previous, revision),
                values(Set.of(), next))
            .withReason(reason));
  }

  private void requireBuildings(Set<UUID> ids, boolean includeDeleted, String field) {
    if (!ids.isEmpty() && !scopes.existingBuildings(ids, includeDeleted).containsAll(ids)) {
      throw HousingError.REFERENCE_NOT_FOUND.exception(
          field, "Refers to a building that does not exist.");
    }
  }

  private StaffBuildingAccessResult result(UUID target, long revision, boolean changed) {
    List<AssignedBuilding> buildings =
        reads.assignmentsOf(List.of(target)).stream()
            .map(row -> new AssignedBuilding(row.buildingId(), row.buildingCode()))
            .toList();
    return new StaffBuildingAccessResult(target, buildings, revision, changed);
  }

  private static String reason(String reason, List<ValidationError> details) {
    if (reason == null || reason.isBlank()) {
      details.add(new ValidationError("reason", "REQUIRED", "Is required."));
      return null;
    }
    String trimmed = reason.strip();
    if (trimmed.length() > MAX_REASON) {
      details.add(new ValidationError("reason", "TOO_LONG", "Is too long."));
    }
    return trimmed;
  }

  private static Set<UUID> distinct(
      Collection<UUID> ids, String field, List<ValidationError> details) {
    Set<UUID> distinct = new LinkedHashSet<>();
    for (UUID id : ids == null ? List.<UUID>of() : ids) {
      if (id == null) {
        details.add(new ValidationError(field, "INVALID", "Contains an empty building id."));
      } else {
        distinct.add(id);
      }
    }
    return distinct;
  }

  private static Map<String, Object> values(Set<UUID> buildings, long revision) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("buildings", buildings.stream().map(UUID::toString).sorted().toList());
    values.put("revision", revision);
    return values;
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
