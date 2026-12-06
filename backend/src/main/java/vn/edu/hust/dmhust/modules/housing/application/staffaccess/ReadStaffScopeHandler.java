package vn.edu.hust.dmhust.modules.housing.application.staffaccess;

import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeRow;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;

/** Accommodation Staff building scope for other modules (S2-F12 contract C-03). */
@Service
public class ReadStaffScopeHandler implements AccommodationScope {

  private final StaffScopeReadRepository scopes;

  public ReadStaffScopeHandler(StaffScopeReadRepository scopes) {
    this.scopes = scopes;
  }

  // TRACE: US-S2-F12-008 AC-S2-F12-008-04 AC-S2-F12-008-05
  @Override
  @Transactional(readOnly = true)
  public Scope of(UUID accountId) {
    Objects.requireNonNull(accountId, "accountId");
    return scope(scopes.scopeOf(accountId));
  }

  // TRACE: US-S2-F12-008 AC-S2-F12-008-04
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Scope lockedOf(UUID accountId) {
    Objects.requireNonNull(accountId, "accountId");
    return scope(scopes.lockedScopeOf(accountId));
  }

  private static Scope scope(StaffScopeRow row) {
    return new Scope(row.buildings(), row.revision());
  }
}
