package vn.edu.hust.dmhust.modules.application.infrastructure.notification;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.application.application.ApplicationAudit;
import vn.edu.hust.dmhust.modules.application.application.auditscope.ReadApplicationAuditScopeHandler;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;

/** 2.04 answers 2.08's scope check for audit domain {@code APPLICATION} (S2-F17 contract N-05). */
@Component("applicationAuditScopeAdapter")
public class ApplicationAuditScopeAdapter implements AccommodationAuditScope {

  private final ReadApplicationAuditScopeHandler scope;

  public ApplicationAuditScopeAdapter(ReadApplicationAuditScopeHandler scope) {
    this.scope = scope;
  }

  @Override
  public String domain() {
    return ApplicationAudit.DOMAIN;
  }

  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  @Override
  public Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds) {
    return scope.inScope(auditEventIds);
  }

  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  @Override
  public boolean recordInScope(UUID staffAccountId, String recordType, String recordRef) {
    return scope.recordInScope(recordType, recordRef);
  }
}
