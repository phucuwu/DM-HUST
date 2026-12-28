package vn.edu.hust.dmhust.modules.accommodation.infrastructure.notification;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.auditscope.ReadAuditScopeHandler;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;

/**
 * Accommodation answers 2.08's scope check for audit domain {@code RESIDENCY} (S2-F17 contract
 * N-05, S2-F14 contract C-15), delegated by D to A (record 22 D-2). 2.08 calls it from its
 * audit-history review and its failure queue.
 */
@Component
public class ResidencyAuditScopeAdapter implements AccommodationAuditScope {

  private final ReadAuditScopeHandler scope;

  public ResidencyAuditScopeAdapter(ReadAuditScopeHandler scope) {
    this.scope = scope;
  }

  @Override
  public String domain() {
    return AccommodationAudit.DOMAIN;
  }

  // TRACE: US-S2-F17-008 AC-S2-F17-008-04
  // TRACE: US-S2-F14-009 AC-S2-F14-009-06 BR-AUTH-04
  @Override
  public Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds) {
    return scope.inScope(staffAccountId, auditEventIds);
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-03
  // TRACE: US-S2-F14-009 AC-S2-F14-009-06 BR-AUTH-04
  @Override
  public boolean recordInScope(UUID staffAccountId, String recordType, String recordRef) {
    return scope.recordInScope(staffAccountId, recordType, recordRef);
  }
}
