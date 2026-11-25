package vn.edu.hust.dmhust.modules.student.application.correction.query;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.correction.result.CorrectionRequestResult;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;

/**
 * The two lists of correction requests (US-S1-F03-008): a student's own, newest first, which never
 * takes another student's identifier (AC-S1-F03-008-09); and the System Administrator's queue of
 * OPEN requests, oldest first (AC-S1-F03-008-05). The permission is checked before any read.
 */
// TRACE: US-S1-F03-008 AC-S1-F03-008-05 AC-S1-F03-008-09 BR-AUTH-04
@Service
public class ListCorrectionRequestsHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final CorrectionRequestReadRepository requests;

  public ListCorrectionRequestsHandler(
      IdentityQueries identity, Permissions permissions, CorrectionRequestReadRepository requests) {
    this.identity = identity;
    this.permissions = permissions;
    this.requests = requests;
  }

  // TRACE: US-S1-F03-008 AC-S1-F03-008-09 BR-AUTH-04
  @Transactional(readOnly = true)
  public Page<CorrectionRequestResult> own(int page, int size) {
    CurrentAccount account = signedIn();
    if (!account.isStudent()) {
      throw new AccessDeniedException("Only a Student account has correction requests");
    }
    return new PageImpl<>(
        requests.ofStudent(account.accountId(), page, size).stream()
            .map(CorrectionRequestResult::own)
            .toList(),
        PageRequest.of(page, size),
        requests.countOfStudent(account.accountId()));
  }

  // TRACE: US-S1-F03-008 AC-S1-F03-008-05
  @Transactional(readOnly = true)
  public Page<CorrectionRequestResult> open(int page, int size) {
    signedIn();
    permissions.require(Operation.CORRECTION_REQUEST_LIST);
    return new PageImpl<>(
        requests.open(page, size).stream().map(CorrectionRequestResult::forAdministrator).toList(),
        PageRequest.of(page, size),
        requests.countOpen());
  }

  private CurrentAccount signedIn() {
    return identity
        .current()
        .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Not signed in"));
  }
}
