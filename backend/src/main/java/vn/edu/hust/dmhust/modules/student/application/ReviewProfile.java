package vn.edu.hust.dmhust.modules.student.application;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.hust.dmhust.modules.identity.api.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.api.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.api.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.api.Operation;
import vn.edu.hust.dmhust.modules.identity.api.Permissions;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements.ProfileRow;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * A Housing Manager approves or rejects a PENDING profile (DEC BQ-29b, BQ-29d; research B10). Only
 * the HOUSING_MANAGER role may; a System Administrator does not inherit it. The profile is locked
 * {@code FOR UPDATE}; it must be PENDING ({@code PROFILE_STATE_CONFLICT}) at the version the
 * reviewer saw ({@code PROFILE_VERSION_CONFLICT}). A rejection needs a reason.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
@Service
public class ReviewProfile {

  static final int REASON_MAX = 500;

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountDirectory directory;
  private final StudentStatements statements;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
  public ReviewProfile(
      IdentityQueries identity,
      Permissions permissions,
      AccountDirectory directory,
      StudentStatements statements,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.directory = directory;
    this.statements = statements;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /** {@code reason} must be absent: an approval has none. */
  public ProfileView approve(UUID accountId, Long version, String reason) {
    CurrentAccount reviewer = reviewer();
    if (reason != null) {
      throw ProfileErrors.invalid("reason", "NOT_ALLOWED", "Cannot be set.");
    }
    long expected = requireVersion(version);
    return decide(reviewer, accountId, expected, ProfileStatus.APPROVED, null);
  }

  public ProfileView reject(UUID accountId, Long version, String reason) {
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
  CurrentAccount reviewer() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.STUDENT_PROFILE_REVIEW);
    return account;
  }

  private ProfileView decide(
      CurrentAccount reviewer,
      UUID accountId,
      long expected,
      ProfileStatus decision,
      String reason) {
    ProfileRow row =
        transaction.execute(status -> {
          ProfileRow current =
              statements
                  .lock(accountId)
                  .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
          if (current.status() != ProfileStatus.PENDING) {
            throw ProfileErrors.stateConflict();
          }
          if (current.version() != expected) {
            throw ProfileErrors.versionConflict();
          }
          Instant now = clock.instant();
          statements.review(accountId, decision, reviewer.accountId(), reason, now);
          Map<String, Object> values = new LinkedHashMap<>();
          values.put("status", decision.name());
          if (reason != null) {
            values.put("reason", reason);
          }
          audit.record(
              AuditEntry.byUser(
                  reviewer.accountId(),
                  decision == ProfileStatus.APPROVED ? "PROFILE_APPROVED" : "PROFILE_REJECTED",
                  "STUDENT_PROFILE",
                  accountId.toString(),
                  Map.of("status", ProfileStatus.PENDING.name()),
                  values));
          return statements.find(accountId).orElseThrow();
        });
    return ProfileView.of(row, directory.emailsOf(List.of(accountId)).get(accountId));
  }

  private static long requireVersion(Long version) {
    if (version == null) {
      throw ProfileErrors.invalid("version", "REQUIRED", "Is required.");
    }
    return version;
  }
}
