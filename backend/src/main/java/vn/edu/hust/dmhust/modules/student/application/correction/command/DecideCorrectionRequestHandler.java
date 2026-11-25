package vn.edu.hust.dmhust.modules.student.application.correction.command;

import java.time.Clock;
import java.util.UUID;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.correction.command.SubmitCorrectionRequestHandler.CorrectionErrors;
import vn.edu.hust.dmhust.modules.student.application.correction.result.CorrectionRequestResult;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;
import vn.edu.hust.dmhust.modules.student.application.port.read.RequestRow;
import vn.edu.hust.dmhust.modules.student.application.profile.command.CorrectProfileHandler;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestRules;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.domain.LockedCorrectionRequest;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.CorrectionRequestWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * A System Administrator approves or rejects an OPEN correction request (US-S1-F03-008; DEC Â§4.11
 * P-1 steps 3 to 5), all or nothing, in one transaction. The request is read first to learn its
 * fields; then the locks follow the ERD order: the account (only when the email changes, through
 * {@code correctEmail}), the profile, then the request {@code FOR UPDATE}, which must still be
 * OPEN. An approval applies the values through {@link CorrectProfileHandler} in the same
 * transaction, so any failure, such as an email another account now uses, applies nothing and
 * leaves the request OPEN (AC-S1-F03-008-07). Of two parallel decisions exactly one takes effect
 * (AC-S1-F03-008-10).
 */
// TRACE: US-S1-F03-008 AC-S1-F03-008-05 AC-S1-F03-008-06 AC-S1-F03-008-07 AC-S1-F03-008-08
// TRACE: AC-S1-F03-008-10 BR-AUTH-143 BR-AUTH-146
@Service
public class DecideCorrectionRequestHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final CorrectionRequestWriteRepository requests;
  private final CorrectionRequestReadRepository readRequests;
  private final CorrectProfileHandler correct;
  private final ProfileAudit audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public DecideCorrectionRequestHandler(
      IdentityQueries identity,
      Permissions permissions,
      CorrectionRequestWriteRepository requests,
      CorrectionRequestReadRepository readRequests,
      CorrectProfileHandler correct,
      ProfileAudit audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.requests = requests;
    this.readRequests = readRequests;
    this.correct = correct;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  // TRACE: US-S1-F03-008 AC-S1-F03-008-06 AC-S1-F03-008-07 AC-S1-F03-008-10 BR-AUTH-143 BR-AUTH-146
  public CorrectionRequestResult approve(UUID requestId) {
    UUID admin = administrator();
    RequestRow seen = readRequests.find(requestId).orElseThrow(DomainException::notFound);
    if (!seen.status().mayBecome(CorrectionRequestStatus.APPROVED)) {
      throw CorrectionErrors.stateConflict();
    }
    transaction.executeWithoutResult(status -> {
      correct.apply(admin, seen.accountId(), seen.changes(), null, requestId);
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

  private UUID administrator() {
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Not signed in"));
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
    return DomainException.validation(
        java.util.List.of(new ValidationError("reason", code, message)));
  }
}
