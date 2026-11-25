package vn.edu.hust.dmhust.modules.student.application.correction.command;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.correction.result.CorrectionRequestResult;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestRules;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.CorrectionRequestWriteRepository;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * An approved student asks for a correction (US-S1-F03-008; DEC Ã‚Â§4.11 P-1). The request is
 * checked first, so nothing is stored when it is invalid (AC-S1-F03-008-02). The profile is read
 * under a share lock and must be APPROVED; before approval the student edits the profile directly
 * (AC-S1-F03-008-04). The partial unique index admits one OPEN request per student, so of two
 * parallel submissions exactly one is stored (AC-S1-F03-008-03). The profile itself is unchanged.
 */
// TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-02 AC-S1-F03-008-03 AC-S1-F03-008-04
// TRACE: BR-AUTH-160
@Service
public class SubmitCorrectionRequestHandler {

  private final IdentityQueries identity;
  private final AccountDirectory accounts;
  private final StudentProfileWriteRepository students;
  private final CorrectionRequestWriteRepository requests;
  private final CorrectionRequestReadRepository readRequests;
  private final ProfileAudit audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public SubmitCorrectionRequestHandler(
      IdentityQueries identity,
      AccountDirectory accounts,
      StudentProfileWriteRepository students,
      CorrectionRequestWriteRepository requests,
      CorrectionRequestReadRepository readRequests,
      ProfileAudit audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.accounts = accounts;
    this.students = students;
    this.requests = requests;
    this.readRequests = readRequests;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  // TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-02 AC-S1-F03-008-03 AC-S1-F03-008-04
  // TRACE: BR-AUTH-160
  public CorrectionRequestResult submit(Map<String, ?> changes, String reason) {
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Not signed in"));
    if (!account.isStudent()) {
      throw new AccessDeniedException("Only a Student account requests corrections");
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
    try {
      transaction.executeWithoutResult(status -> store(own, id, checked));
    } catch (DataIntegrityViolationException e) {
      if (CorrectionErrors.violates(e, CorrectionRequestWriteRepository.OPEN_INDEX)) {
        throw CorrectionErrors.alreadyOpen();
      }
      throw e;
    }
    return CorrectionRequestResult.own(readRequests.find(id).orElseThrow());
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

  /** The 403 and 409 answers of correction requests (contracts/student-api.yaml). */
  public static final class CorrectionErrors {
    private CorrectionErrors() {}

    public static DomainException profileNotApproved() {
      return DomainException.forbidden(
          "PROFILE_NOT_APPROVED", "The student profile is not approved yet.");
    }

    public static DomainException alreadyOpen() {
      return DomainException.conflict(
          "CORRECTION_REQUEST_ALREADY_OPEN", "A correction request is already open.");
    }

    public static DomainException stateConflict() {
      return DomainException.conflict(
          "CORRECTION_REQUEST_STATE_CONFLICT", "The correction request was already decided.");
    }

    public static boolean violates(Throwable failure, String constraint) {
      for (Throwable t = failure; t != null; t = t.getCause()) {
        if (t.getMessage() != null && t.getMessage().contains("\"" + constraint + "\"")) {
          return true;
        }
      }
      return false;
    }
  }
}
