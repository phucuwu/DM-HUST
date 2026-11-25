package vn.edu.hust.dmhust.modules.student.application.profile.command;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.application.profile.result.ProfileResult;
import vn.edu.hust.dmhust.modules.student.domain.AccentFolding;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;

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
public class SubmitProfileHandler {

  private final IdentityQueries identity;
  private final AccountDirectory directory;
  private final StudentProfileWriteRepository statements;
  private final StudentProfileReadRepository readProfiles;
  private final ProfileAudit audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-08 BR-AUTH-142 BR-AUTH-158
  public SubmitProfileHandler(
      IdentityQueries identity,
      AccountDirectory directory,
      StudentProfileWriteRepository statements,
      StudentProfileReadRepository readProfiles,
      ProfileAudit audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.directory = directory;
    this.statements = statements;
    this.readProfiles = readProfiles;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  public ProfileResult submit(ProfileInput raw) {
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
        return ProfileResult.of(row, directory.emailsOf(List.of(id)).get(id));
      } catch (DataIntegrityViolationException e) {
        if (ProfileErrors.violates(e, StudentProfileWriteRepository.STUDENT_ID_INDEX)) {
          throw ProfileErrors.studentIdTaken();
        }
        if (attempt == 0 && ProfileErrors.violates(e, StudentProfileWriteRepository.PRIMARY_KEY)) {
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
      statements.insertPending(id, input, AccentFolding.fold(input.fullName()), now);
      audit.submitted(id, null, null, input);
    } else if (current.get().status() == ProfileStatus.APPROVED) {
      List<String> forbidden =
          ProfileFieldRules.forbiddenChangesAfterApproval(
              current.get().fields().normalised(), input);
      if (!forbidden.isEmpty()) {
        throw ProfileErrors.forbidden("After approval only the phone may change: " + forbidden);
      }
      String phone = current.get().fields().phone();
      if (!java.util.Objects.equals(phone, input.phone())) {
        statements.updatePhone(id, input.phone(), now);
        audit.phoneUpdated(id, phone, input.phone());
      }
    } else {
      statements.resubmit(id, input, AccentFolding.fold(input.fullName()), now);
      audit.submitted(id, current.get().fields(), current.get().status(), input);
    }
    return readProfiles.find(id).orElseThrow();
  }
}
