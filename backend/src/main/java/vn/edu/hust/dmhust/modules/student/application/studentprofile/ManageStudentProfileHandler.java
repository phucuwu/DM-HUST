package vn.edu.hust.dmhust.modules.student.application.studentprofile;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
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
import vn.edu.hust.dmhust.modules.student.domain.AccentFolding;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileAlreadyExistsException;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditQuery.AuditView;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Commands on {@code StudentProfile}: student submission/phone updates, Housing Manager review
 * decisions, and opening own change history (which records {@code history_last_viewed_at}).
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-08 BR-AUTH-142 BR-AUTH-158
// TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
// TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-02 AC-S1-F03-009-03 AC-S1-F03-009-04
// AC-S1-F03-009-05 BR-AUTH-04
// TRACE: US-S1-F03-010 AC-S1-F03-010-02
@Service
public class ManageStudentProfileHandler {

  static final int REASON_MAX = 500;

  static final Set<String> HISTORY_EVENTS =
      Set.of(
          ProfileAudit.SUBMITTED,
          ProfileAudit.APPROVED,
          ProfileAudit.REJECTED,
          ProfileAudit.CORRECTED,
          ProfileAudit.PHONE_UPDATED,
          ProfileAudit.CORRECTION_REQUESTED,
          ProfileAudit.CORRECTION_REQUEST_APPROVED,
          ProfileAudit.CORRECTION_REQUEST_REJECTED);

  private static final Set<String> NOT_FIELDS =
      Set.of(
          ProfileAudit.ACTOR_ROLE,
          "reason",
          "rejectionReason",
          "decisionReason",
          "requestId",
          "status");

  private static final Set<String> ROLES =
      Set.of("STUDENT", "HOUSING_MANAGER", "ACCOMMODATION_STAFF", "SYSTEM_ADMINISTRATOR");

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountDirectory directory;
  private final StudentProfileWriteRepository profiles;
  private final StudentProfileReadRepository readProfiles;
  private final ProfileAudit audit;
  private final AuditQuery auditQuery;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-08 BR-AUTH-142 BR-AUTH-158
  // TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
  public ManageStudentProfileHandler(
      IdentityQueries identity,
      Permissions permissions,
      AccountDirectory directory,
      StudentProfileWriteRepository profiles,
      StudentProfileReadRepository readProfiles,
      ProfileAudit audit,
      AuditQuery auditQuery,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.directory = directory;
    this.profiles = profiles;
    this.readProfiles = readProfiles;
    this.audit = audit;
    this.auditQuery = auditQuery;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  // TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-08 BR-AUTH-142 BR-AUTH-158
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
      } catch (ProfileAlreadyExistsException e) {
        if (attempt == 0) {
          continue; // a parallel first submission created the row: edit it instead
        }
        throw e;
      }
    }
  }

  /** {@code reason} must be absent: an approval has none. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-07 AC-S1-F02-013-09
  public ProfileResult approve(UUID accountId, Long version, String reason) {
    CurrentAccount reviewer = reviewer();
    if (reason != null) {
      throw ProfileErrors.invalid("reason", "NOT_ALLOWED", "Cannot be set.");
    }
    long expected = requireVersion(version);
    return decide(reviewer, accountId, expected, ProfileStatus.APPROVED, null);
  }

  // TRACE: US-S1-F02-013 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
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

  /** Reads own profile change history and records the view timestamp to clear change notices. */
  // TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-02 AC-S1-F03-009-03 AC-S1-F03-009-04
  // TRACE: US-S1-F03-009 AC-S1-F03-009-05 BR-AUTH-04
  // TRACE: US-S1-F03-010 AC-S1-F03-010-02
  public Page<HistoryEntryResult> readOwnHistory(int page, int size) {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account has a profile history");
    }
    UUID own = account.accountId();
    return transaction.execute(status -> {
      Page<AuditView> rows =
          auditQuery.forTarget(ProfileAudit.TARGET, own.toString(), HISTORY_EVENTS, page, size);
      profiles.markHistoryViewed(own, clock.instant());
      return rows.map(ManageStudentProfileHandler::entry);
    });
  }

  private ProfileRow submitOnce(UUID id, ProfileInput input) {
    Instant now = clock.instant();
    Optional<ProfileRow> current = profiles.lock(id);
    if (current.isEmpty()) {
      profiles.insertPending(id, input, AccentFolding.fold(input.fullName()), now);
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
        profiles.updatePhone(id, input.phone(), now);
        audit.phoneUpdated(id, phone, input.phone());
      }
    } else {
      profiles.resubmit(id, input, AccentFolding.fold(input.fullName()), now);
      audit.submitted(id, current.get().fields(), current.get().status(), input);
    }
    return readProfiles.find(id).orElseThrow();
  }

  private CurrentAccount reviewer() {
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
          ProfileRow current = profiles.lock(accountId).orElseThrow(DomainException::notFound);
          if (current.status() != ProfileStatus.PENDING) {
            throw ProfileErrors.stateConflict();
          }
          if (current.version() != expected) {
            throw ProfileErrors.versionConflict();
          }
          Instant now = clock.instant();
          profiles.review(
              accountId, decision, reviewer.accountId(), ProfileAudit.REVIEWER.name(), reason, now);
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

  static HistoryEntryResult entry(AuditView row) {
    Map<String, Object> now = row.newValues() == null ? Map.of() : row.newValues();
    Map<String, Object> old = row.oldValues() == null ? Map.of() : row.oldValues();
    Set<String> fields = new LinkedHashSet<>(now.keySet());
    fields.addAll(old.keySet());
    fields.removeAll(NOT_FIELDS);
    List<HistoryChangeResult> changes = new ArrayList<>();
    for (String field : fields) {
      changes.add(new HistoryChangeResult(field, text(old.get(field)), text(now.get(field))));
    }
    Object status = now.get("status");
    if (status != null && row.eventType().startsWith("CORRECTION_REQUEST_")) {
      changes.add(new HistoryChangeResult("requestStatus", text(old.get("status")), text(status)));
    }
    Object role = now.get(ProfileAudit.ACTOR_ROLE);
    String actorRole =
        role != null && ROLES.contains(role.toString()) ? role.toString() : "UNKNOWN";
    String reason = text(firstOf(now, "rejectionReason", "decisionReason", "reason"));
    return new HistoryEntryResult(row.occurredAt(), row.eventType(), actorRole, changes, reason);
  }

  private static Object firstOf(Map<String, Object> values, String... keys) {
    for (String key : keys) {
      if (values.get(key) != null) {
        return values.get(key);
      }
    }
    return null;
  }

  private static String text(Object value) {
    return value == null ? null : value.toString();
  }
}
