package vn.edu.hust.dmhust.modules.student.application.correctionrequest;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.error.CorrectionErrors;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestRow;
import vn.edu.hust.dmhust.modules.student.application.student.ManageStudentHandler;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestRules;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.domain.LockedCorrectionRequest;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.CorrectionRequestWriteRepository;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * Commands on {@code CorrectionRequest}: student submission of an OPEN request and System
 * Administrator approval or rejection (US-S1-F03-008; DEC §4.11 P-1).
 */
// TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-02 AC-S1-F03-008-03 AC-S1-F03-008-04
// BR-AUTH-160
// TRACE: US-S1-F03-008 AC-S1-F03-008-06 AC-S1-F03-008-07 AC-S1-F03-008-08 AC-S1-F03-008-10
// BR-AUTH-143 BR-AUTH-146
@Service
public class ManageCorrectionRequestHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountDirectory accounts;
  private final StudentProfileWriteRepository students;
  private final CorrectionRequestWriteRepository requests;
  private final CorrectionRequestReadRepository readRequests;
  private final ManageStudentHandler manageStudent;
  private final ProfileAudit audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageCorrectionRequestHandler(
      IdentityQueries identity,
      Permissions permissions,
      AccountDirectory accounts,
      StudentProfileWriteRepository students,
      CorrectionRequestWriteRepository requests,
      CorrectionRequestReadRepository readRequests,
      ManageStudentHandler manageStudent,
      ProfileAudit audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.accounts = accounts;
    this.students = students;
    this.requests = requests;
    this.readRequests = readRequests;
    this.manageStudent = manageStudent;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  // TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-02 AC-S1-F03-008-03 AC-S1-F03-008-04
  // TRACE: BR-AUTH-160
  public CorrectionRequestResult submit(Map<String, ?> changes, String reason) {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account requests corrections");
    }
    CorrectionRequestRules.Checked checked = CorrectionRequestRules.check(changes, reason);
    if (!checked.valid()) {
      throw DomainException.validation(
          checked.violations().stream()
              .map(v -> new ValidationError(v.field(), v.code(), v.message()))
              .toList());
    }
    UUID own = account.accountId();
    UUID id = UUID.randomUUID();
    transaction.executeWithoutResult(status -> store(own, id, checked));
    return CorrectionRequestResult.own(readRequests.find(id).orElseThrow());
  }

  // TRACE: US-S1-F03-008 AC-S1-F03-008-06 AC-S1-F03-008-07 AC-S1-F03-008-10 BR-AUTH-143 BR-AUTH-146
  public CorrectionRequestResult approve(UUID requestId) {
    UUID admin = administrator();
    CorrectionRequestRow seen = readRequests.find(requestId).orElseThrow(DomainException::notFound);
    if (!seen.status().mayBecome(CorrectionRequestStatus.APPROVED)) {
      throw CorrectionErrors.stateConflict();
    }
    transaction.executeWithoutResult(status -> {
      manageStudent.apply(admin, seen.accountId(), seen.changes(), null, requestId);
      LockedCorrectionRequest locked = lockOpen(requestId);
      if (!locked.changes().equals(seen.changes())) {
        throw CorrectionErrors.stateConflict(); // never happens: requests are immutable
      }
      requests.decide(requestId, CorrectionRequestStatus.APPROVED, admin, null, clock.instant());
      audit.correctionRequestDecided(admin, seen.accountId(), requestId, null);
    });
    return CorrectionRequestResult.forAdministrator(readRequests.find(requestId).orElseThrow());
  }

  // TRACE: US-S1-F03-008 AC-S1-F03-008-08 AC-S1-F03-008-10
  public CorrectionRequestResult reject(UUID requestId, String reason) {
    UUID admin = administrator();
    String trimmed = reason == null ? null : reason.strip();
    if (trimmed == null || trimmed.isEmpty()) {
      throw invalid("REQUIRED", "A rejection needs a reason.");
    }
    if (trimmed.codePointCount(0, trimmed.length()) > CorrectionRequestRules.REASON_MAX) {
      throw invalid("TOO_LONG", "Must have at most 500 characters.");
    }
    transaction.executeWithoutResult(status -> {
      LockedCorrectionRequest locked = lockOpen(requestId);
      requests.decide(requestId, CorrectionRequestStatus.REJECTED, admin, trimmed, clock.instant());
      audit.correctionRequestDecided(admin, locked.accountId(), requestId, trimmed);
    });
    return CorrectionRequestResult.forAdministrator(readRequests.find(requestId).orElseThrow());
  }

  private void store(UUID own, UUID id, CorrectionRequestRules.Checked checked) {
    ProfileRow profile =
        students
            .lockShared(own)
            .filter(p -> p.status() == ProfileStatus.APPROVED)
            .orElseThrow(CorrectionErrors::profileNotApproved);
    Instant now = clock.instant();
    requests.insertOpen(id, own, checked.changes(), checked.reason(), now);
    Map<String, Object> current = new LinkedHashMap<>();
    current.put("fullName", profile.fields().fullName());
    current.put("email", accounts.emailsOf(List.of(own)).get(own));
    current.put("faculty", profile.fields().faculty());
    current.put("academicProgram", profile.fields().academicProgram());
    current.put("enrollmentStatus", profile.fields().enrollmentStatus());
    current.put("gender", profile.fields().gender());
    audit.correctionRequested(
        own, id, current, new LinkedHashMap<>(checked.changes()), checked.reason());
  }

  private UUID administrator() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.CORRECTION_REQUEST_DECIDE);
    return account.accountId();
  }

  private LockedCorrectionRequest lockOpen(UUID requestId) {
    LockedCorrectionRequest locked =
        requests.lock(requestId).orElseThrow(DomainException::notFound);
    if (!locked.status().mayBecome(CorrectionRequestStatus.APPROVED)) {
      throw CorrectionErrors.stateConflict();
    }
    return locked;
  }

  private static DomainException invalid(String code, String message) {
    return DomainException.validation(List.of(new ValidationError("reason", code, message)));
  }
}
