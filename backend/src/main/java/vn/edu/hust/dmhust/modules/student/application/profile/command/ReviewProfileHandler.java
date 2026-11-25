package vn.edu.hust.dmhust.modules.student.application.profile.command;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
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
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.application.profile.result.ProfileResult;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * A Housing Manager approves or rejects a PENDING profile (DEC BQ-29b, BQ-29d; research B10). Only
 * the HOUSING_MANAGER role may; a System Administrator does not inherit it. The profile is locked
 * {@code FOR UPDATE}; it must be PENDING ({@code PROFILE_STATE_CONFLICT}) at the version the
 * reviewer saw ({@code PROFILE_VERSION_CONFLICT}). A rejection needs a reason.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
@Service
public class ReviewProfileHandler {

  static final int REASON_MAX = 500;

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountDirectory directory;
  private final StudentProfileWriteRepository statements;
  private final StudentProfileReadRepository readProfiles;
  private final ProfileAudit audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
  public ReviewProfileHandler(
      IdentityQueries identity,
      Permissions permissions,
      AccountDirectory directory,
      StudentProfileWriteRepository statements,
      StudentProfileReadRepository readProfiles,
      ProfileAudit audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.directory = directory;
    this.statements = statements;
    this.readProfiles = readProfiles;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /** {@code reason} must be absent: an approval has none. */
  public ProfileResult approve(UUID accountId, Long version, String reason) {
    CurrentAccount reviewer = reviewer();
    if (reason != null) {
      throw ProfileErrors.invalid("reason", "NOT_ALLOWED", "Cannot be set.");
    }
    long expected = requireVersion(version);
    return decide(reviewer, accountId, expected, ProfileStatus.APPROVED, null);
  }

  public ProfileResult reject(UUID accountId, Long version, String reason) {
    CurrentAccount reviewer = reviewer();
    long expected = requireVersion(version);
    String trimmed = reason == null ? null : reason.strip();
    if (trimmed == null || trimmed.isEmpty()) {
      throw ProfileErrors.invalid("reason", "REQUIRED", "A rejection needs a reason.");
    }
    if (trimmed.codePointCount(0, trimmed.length()) > REASON_MAX) {
      throw ProfileErrors.invalid(
          "reason", "TOO_LONG", "Must have at most " + REASON_MAX + " characters.");
    }
    return decide(reviewer, accountId, expected, ProfileStatus.REJECTED, trimmed);
  }

  /** The caller, who must hold the Housing Manager role. */
  public CurrentAccount reviewer() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.STUDENT_PROFILE_REVIEW);
    return account;
  }

  private ProfileResult decide(
      CurrentAccount reviewer,
      UUID accountId,
      long expected,
      ProfileStatus decision,
      String reason) {
    ProfileRow row =
        transaction.execute(status -> {
          ProfileRow current = statements.lock(accountId).orElseThrow(DomainException::notFound);
          if (current.status() != ProfileStatus.PENDING) {
            throw ProfileErrors.stateConflict();
          }
          if (current.version() != expected) {
            throw ProfileErrors.versionConflict();
          }
          Instant now = clock.instant();
          statements.review(accountId, decision, reviewer.accountId(), reason, now);
          audit.reviewed(reviewer.accountId(), accountId, decision, reason);
          return readProfiles.find(accountId).orElseThrow();
        });
    return ProfileResult.of(row, directory.emailsOf(List.of(accountId)).get(accountId));
  }

  private static long requireVersion(Long version) {
    if (version == null) {
      throw ProfileErrors.invalid("version", "REQUIRED", "Is required.");
    }
    return version;
  }
}
