package vn.edu.hust.dmhust.modules.student.application;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.api.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.api.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.api.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.domain.FullNameSearch;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements.ProfileRow;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * A student submits, edits or resubmits their own profile (US-S1-F02-013; DEC BQ-29e, BQ-29f):
 *
 * <ul>
 *   <li>the first submission inserts a PENDING row; editing a PENDING or REJECTED profile replaces
 *       its fields and makes it PENDING again, with no limit on attempts;
 *   <li>once APPROVED, only the phone may change, and the Student ID never does;
 *   <li>a Student ID held by another PENDING or APPROVED profile is refused by the partial unique
 *       index, so two parallel submissions cannot both reserve it;
 *   <li>two parallel first submissions by one student: the second insert hits the primary key and
 *       is retried once as an edit of the row the first created.
 * </ul>
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-08 BR-AUTH-142 BR-AUTH-158
@Service
public class SubmitProfile {

  static final String EVENT = "PROFILE_SUBMITTED";

  private final IdentityQueries identity;
  private final AccountDirectory directory;
  private final StudentStatements statements;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-08 BR-AUTH-142 BR-AUTH-158
  public SubmitProfile(
      IdentityQueries identity,
      AccountDirectory directory,
      StudentStatements statements,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.directory = directory;
    this.statements = statements;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  public ProfileView submit(ProfileInput raw) {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account has a student profile");
    }
    ProfileInput input = raw.normalised();
    List<ProfileFieldRules.Violation> violations = ProfileFieldRules.violations(input);
    if (!violations.isEmpty()) {
      throw ProfileErrors.invalid(violations);
    }
    UUID id = account.accountId();
    for (int attempt = 0; ; attempt++) {
      try {
        ProfileRow row = transaction.execute(status -> submitOnce(id, input));
        return ProfileView.of(row, directory.emailsOf(List.of(id)).get(id));
      } catch (DataIntegrityViolationException e) {
        if (ProfileErrors.violates(e, StudentStatements.STUDENT_ID_INDEX)) {
          throw ProfileErrors.studentIdTaken();
        }
        if (attempt == 0 && ProfileErrors.violates(e, StudentStatements.PRIMARY_KEY)) {
          continue; // a parallel first submission created the row: edit it instead
        }
        throw e;
      }
    }
  }

  private ProfileRow submitOnce(UUID id, ProfileInput input) {
    Instant now = clock.instant();
    Optional<ProfileRow> current = statements.lock(id);
    if (current.isEmpty()) {
      statements.insertPending(id, input, FullNameSearch.of(input.fullName()), now);
      audited(id, input);
    } else if (current.get().status() == ProfileStatus.APPROVED) {
      List<String> forbidden =
          ProfileFieldRules.forbiddenChangesAfterApproval(
              current.get().fields().normalised(), input);
      if (!forbidden.isEmpty()) {
        throw ProfileErrors.forbidden("After approval only the phone may change: " + forbidden);
      }
      if (!java.util.Objects.equals(current.get().fields().phone(), input.phone())) {
        statements.updatePhone(id, input.phone(), now);
      }
    } else {
      statements.resubmit(id, input, FullNameSearch.of(input.fullName()), now);
      audited(id, input);
    }
    return statements.find(id).orElseThrow();
  }

  private void audited(UUID id, ProfileInput input) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("status", ProfileStatus.PENDING.name());
    values.put("studentId", input.studentId());
    audit.record(AuditEntry.byUser(id, EVENT, "STUDENT_PROFILE", id.toString(), null, values));
  }
}
