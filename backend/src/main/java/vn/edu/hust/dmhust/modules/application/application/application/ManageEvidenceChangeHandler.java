package vn.edu.hust.dmhust.modules.application.application.application;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationAudit;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidenceChanged;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Sends an approval back to review when the student changes a file it may rest on, while the window
 * is open and no room is allocated (005-04; BPS section 2.3 step 5). The student row is already
 * locked, so no approval or claim runs meanwhile; a withdrawal may, so the state is read again
 * under the application lock.
 */
@Service
public class ManageEvidenceChangeHandler implements ProfileEvidenceChanged {

  private final ApplicationWriteRepository applications;
  private final AuditRecorder audit;

  public ManageEvidenceChangeHandler(ApplicationWriteRepository applications, AuditRecorder audit) {
    this.applications = applications;
    this.audit = audit;
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-04
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void changed(UUID accountId, String slot, Instant at) {
    for (UUID id : applications.approvedInOpenWindow(accountId, at)) {
      Application application = applications.findForUpdate(id).orElseThrow();
      long revision = application.revision();
      if (!application.returnToReview(slot, at)) {
        continue;
      }
      applications.save(application, accountId, true);
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("status", application.status().name());
      values.put("applicationTime", at.toString());
      values.put("revision", application.revision());
      values.put("changedSlot", slot);
      audit.record(
          ApplicationAudit.bySystem(
              "APPLICATION_RETURNED_TO_REVIEW",
              ApplicationAudit.TARGET_APPLICATION,
              id,
              Map.of("status", "APPROVED", "revision", revision),
              values,
              null));
    }
  }
}
