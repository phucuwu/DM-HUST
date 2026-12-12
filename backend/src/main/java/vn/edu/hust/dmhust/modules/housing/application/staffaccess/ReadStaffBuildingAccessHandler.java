package vn.edu.hust.dmhust.modules.housing.application.staffaccess;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.HousingActor;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.contract.RoleHolders;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** The Accommodation Staff selector of building-access management (AC-S2-F12-008-01). */
@Service
@Transactional(readOnly = true)
public class ReadStaffBuildingAccessHandler {

  private final HousingActor actor;
  private final RoleHolders roles;
  private final StaffScopeReadRepository scopes;

  public ReadStaffBuildingAccessHandler(
      HousingActor actor, RoleHolders roles, StaffScopeReadRepository scopes) {
    this.actor = actor;
    this.roles = roles;
    this.scopes = scopes;
  }

  /**
   * The accounts holding the Accommodation Staff role, with name, email, status and assigned
   * buildings, each filterable: partial name (accents ignored) and email, any of the statuses, any
   * of the buildings. Nothing else from the administrator directory is shown.
   *
   * @throws DomainException {@code FORBIDDEN} for a caller without the Accommodation Staff role, a
   *     System Administrator included; {@code VALIDATION_FAILED} for an unknown status
   */
  // TRACE: US-S2-F12-008 AC-S2-F12-008-01
  public StaffBuildingAccessPage selector(
      String fullName,
      String email,
      List<String> statuses,
      List<UUID> buildings,
      int page,
      int size,
      boolean descending) {
    actor.require(Operation.STAFF_BUILDING_ASSIGN);
    Set<Boolean> active = new HashSet<>();
    List<ValidationError> details = new ArrayList<>();
    for (String status : statuses == null ? List.<String>of() : statuses) {
      switch (status.strip().toUpperCase(Locale.ROOT)) {
        case "ACTIVE" -> active.add(true);
        case "INACTIVE" -> active.add(false);
        default ->
            details.add(new ValidationError("status", "UNKNOWN_STATUS", "Is ACTIVE or INACTIVE."));
      }
    }
    if (!details.isEmpty()) {
      throw DomainException.validation(details);
    }
    Set<UUID> buildingFilter = new HashSet<>();
    if (buildings != null) {
      buildings.stream().filter(b -> b != null).forEach(buildingFilter::add);
    }
    Set<UUID> within = buildingFilter.isEmpty() ? null : scopes.assignedTo(buildingFilter);
    RoleHolders.Page holders =
        roles.find(
            RoleCode.ACCOMMODATION_STAFF,
            new RoleHolders.Query(fullName, email, active, within, page, size, descending));
    Map<UUID, List<AssignedBuilding>> assigned = new LinkedHashMap<>();
    List<UUID> ids = holders.items().stream().map(RoleHolders.Holder::accountId).toList();
    for (StaffAssignmentRow row : scopes.assignmentsOf(ids)) {
      assigned
          .computeIfAbsent(row.accountId(), k -> new ArrayList<>())
          .add(new AssignedBuilding(row.buildingId(), row.buildingCode()));
    }
    return new StaffBuildingAccessPage(
        holders.items().stream()
            .map(h ->
                new StaffBuildingHolder(
                    h.accountId(),
                    h.fullName(),
                    h.email(),
                    h.active(),
                    assigned.getOrDefault(h.accountId(), List.of())))
            .toList(),
        holders.total());
  }
}
