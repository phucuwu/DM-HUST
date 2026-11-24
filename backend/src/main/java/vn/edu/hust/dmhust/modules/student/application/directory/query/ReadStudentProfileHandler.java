package vn.edu.hust.dmhust.modules.student.application.directory.query;

import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.StaffAccess;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.error.StudentNotFoundException;
import vn.edu.hust.dmhust.modules.student.application.profile.result.StudentProfileResult;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Visibility;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.DirectoryRow;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.StudentDirectoryReadRepository;

/**
 * A staff member reads one student (US-S1-F03-005). The role is checked before any lookup, so a
 * Student or a role without the permission gets 403 for every id (AC-S1-F03-005-04). After that, an
 * unknown id, a Staff account and a profile outside the caller's visible states all give the same
 * 404 (Constitution VI existence hiding; AC-S1-F03-005-05, 005-06).
 */
// TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03 AC-S1-F03-005-05
// TRACE: AC-S1-F03-005-06 BR-AUTH-71
@Service
public class ReadStudentProfileHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final StudentDirectoryReadRepository directory;

  public ReadStudentProfileHandler(
      IdentityQueries identity, Permissions permissions, StudentDirectoryReadRepository directory) {
    this.identity = identity;
    this.permissions = permissions;
    this.directory = directory;
  }

  // TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03 AC-S1-F03-005-05
  // TRACE: AC-S1-F03-005-06 BR-AUTH-71
  public StudentProfileResult read(UUID accountId) {
    CurrentAccount caller = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.STUDENT_PROFILE_READ);
    Visibility visibility = StaffAccess.visibilityOf(caller);
    DirectoryRow row = directory.find(accountId).filter(r -> visible(r, visibility)).orElse(null);
    if (row == null) {
      throw new StudentNotFoundException();
    }
    return StudentProfileResult.of(row, visibility);
  }

  static boolean visible(DirectoryRow row, Visibility visibility) {
    return row.profile() == null
        ? ProfileVisibility.seesUnsubmitted(visibility)
        : visibility.seesState(row.profile().status());
  }
}
