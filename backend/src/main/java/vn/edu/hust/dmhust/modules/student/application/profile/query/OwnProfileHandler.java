package vn.edu.hust.dmhust.modules.student.application.profile.query;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.application.profile.result.ProfileResult;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** The caller's own profile, with its status and any rejection reason; 404 until submitted. */
// TRACE: US-S1-F02-013 AC-S1-F02-013-06
@Service
public class OwnProfileHandler {

  private final IdentityQueries identity;
  private final AccountDirectory directory;
  private final StudentProfileReadRepository statements;

  public OwnProfileHandler(
      IdentityQueries identity,
      AccountDirectory directory,
      StudentProfileReadRepository statements) {
    this.identity = identity;
    this.directory = directory;
    this.statements = statements;
  }

  public ProfileResult get() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account has a student profile");
    }
    UUID id = account.accountId();
    return statements
        .find(id)
        .map(row -> ProfileResult.of(row, directory.emailsOf(List.of(id)).get(id)))
        .orElseThrow(DomainException::notFound);
  }
}
