package vn.edu.hust.dmhust.modules.student.application;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements;

/** The caller's own profile, with its status and any rejection reason; 404 until submitted. */
// TRACE: US-S1-F02-013 AC-S1-F02-013-06
@Service
public class OwnProfile {

  private final IdentityQueries identity;
  private final AccountDirectory directory;
  private final StudentStatements statements;

  public OwnProfile(
      IdentityQueries identity, AccountDirectory directory, StudentStatements statements) {
    this.identity = identity;
    this.directory = directory;
    this.statements = statements;
  }

  public ProfileView get() {
    UUID id = identity.current().orElseThrow(ProfileErrors::notSignedIn).accountId();
    return statements
        .find(id)
        .map(row -> ProfileView.of(row, directory.emailsOf(List.of(id)).get(id)))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }
}
