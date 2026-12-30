package vn.edu.hust.dmhust.modules.application.application.auditscope;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationAudit;
import vn.edu.hust.dmhust.modules.application.application.port.read.IntakeReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;

/**
 * Which 2.04 audit entries and records an Accommodation Staff member may review: all of them,
 * whatever the building, because building scope starts at allocation (F13-BA-01;
 * contracts/notification-producer.md §1). 2.08 checks the caller's role before it asks. Plain
 * snapshot reads; no lock is taken.
 */
@Service
@Transactional(readOnly = true)
public class ReadApplicationAuditScopeHandler {

  private final AuditQuery audit;
  private final StaffApplicationReadRepository applications;
  private final IntakeReadRepository intakes;

  public ReadApplicationAuditScopeHandler(
      AuditQuery audit, StaffApplicationReadRepository applications, IntakeReadRepository intakes) {
    this.audit = audit;
    this.applications = applications;
    this.intakes = intakes;
  }

  /** The ids among {@code auditEventIds} that are {@code APPLICATION} entries. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public Set<UUID> inScope(Collection<UUID> auditEventIds) {
    return Set.copyOf(audit.targetsOf(ApplicationAudit.DOMAIN, Set.copyOf(auditEventIds)).keySet());
  }

  /** Whether the reference names an existing application, appeal or intake. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public boolean recordInScope(String recordType, String recordRef) {
    if (recordType == null || recordRef == null) {
      return false;
    }
    UUID id;
    try {
      id = UUID.fromString(recordRef);
    } catch (IllegalArgumentException malformed) {
      return false;
    }
    return switch (recordType) {
      case ApplicationAudit.TARGET_APPLICATION -> applications.application(id).isPresent();
      case ApplicationAudit.TARGET_APPEAL -> applications.appeal(id).isPresent();
      case ApplicationAudit.TARGET_INTAKE -> intakes.intake(id).isPresent();
      default -> false;
    };
  }
}
