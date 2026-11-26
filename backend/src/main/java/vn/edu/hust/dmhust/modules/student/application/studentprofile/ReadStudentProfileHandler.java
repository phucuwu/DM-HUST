package vn.edu.hust.dmhust.modules.student.application.studentprofile;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Read-only queries on {@code StudentProfile}: own profile and the Housing Manager review queue.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-06
// TRACE: US-S1-F02-013 AC-S1-F02-013-07 AC-S1-F02-013-11
@Service
public class ReadStudentProfileHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountDirectory directory;
  private final StudentProfileReadRepository profiles;

  // TRACE: US-S1-F02-013 AC-S1-F02-013-06
  // TRACE: US-S1-F02-013 AC-S1-F02-013-07 AC-S1-F02-013-11
  public ReadStudentProfileHandler(
      IdentityQueries identity,
      Permissions permissions,
      AccountDirectory directory,
      StudentProfileReadRepository profiles) {
    this.identity = identity;
    this.permissions = permissions;
    this.directory = directory;
    this.profiles = profiles;
  }

  /** The caller's own profile, with its status and any rejection reason; 404 until submitted. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-06
  @Transactional(readOnly = true)
  public ProfileResult own() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account has a student profile");
    }
    UUID id = account.accountId();
    return profiles
        .find(id)
        .map(row -> ProfileResult.of(row, directory.emailsOf(List.of(id)).get(id)))
        .orElseThrow(DomainException::notFound);
  }

  /** The Housing Manager's review queue: PENDING profiles, oldest submission first (BQ-29b). */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-07 AC-S1-F02-013-11
  @Transactional(readOnly = true)
  public Page<ProfileResult> listPending(int page, int size) {
    identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.STUDENT_PROFILE_REVIEW);
    List<ProfileRow> rows = profiles.pending(page, size);
    Map<UUID, String> emails =
        directory.emailsOf(rows.stream().map(ProfileRow::accountId).toList());
    List<ProfileResult> views =
        rows.stream().map(row -> ProfileResult.of(row, emails.get(row.accountId()))).toList();
    return new PageImpl<>(views, PageRequest.of(page, size), profiles.countPending());
  }
}
