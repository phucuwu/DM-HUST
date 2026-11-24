package vn.edu.hust.dmhust.modules.student.application.profile.command;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.AccountAdministration;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.StaffAccess;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.error.StudentNotFoundException;
import vn.edu.hust.dmhust.modules.student.application.profile.result.StudentProfileResult;
import vn.edu.hust.dmhust.modules.student.domain.ProfileChanges;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.StudentDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;

/**
 * A System Administrator corrects an APPROVED profile (US-S1-F03-002; research R4), in one
 * transaction and in the ERD lock order: the account row first, through identity's {@code
 * correctEmail}, when the email is part of the correction; then the profile {@code FOR UPDATE}. The
 * profile must be APPROVED ({@code PROFILE_STATE_CONFLICT}) at the version the administrator saw
 * ({@code PROFILE_VERSION_CONFLICT}). The Student ID and the phone are never correctable: naming
 * either refuses the whole request before anything is read. Every change is audited once as {@code
 * PROFILE_CORRECTED} with field-level old and new values; a correction that changes nothing writes
 * no row.
 */
// TRACE: US-S1-F03-002 AC-S1-F03-002-03 AC-S1-F03-002-04 AC-S1-F03-002-05 AC-S1-F03-002-06
// TRACE: AC-S1-F03-002-08 AC-S1-F03-002-09 AC-S1-F03-002-10 BR-AUTH-143 BR-AUTH-146 BR-AUTH-158
// TRACE: BR-AUTH-159
@Service
public class CorrectProfileHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountAdministration accounts;
  private final StudentProfileWriteRepository statements;
  private final StudentDirectoryReadRepository directory;
  private final ProfileAudit audit;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public CorrectProfileHandler(
      IdentityQueries identity,
      Permissions permissions,
      AccountAdministration accounts,
      StudentProfileWriteRepository statements,
      StudentDirectoryReadRepository directory,
      ProfileAudit audit,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.accounts = accounts;
    this.statements = statements;
    this.directory = directory;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * {@code raw} holds the fields of the request body other than {@code version}, keyed by API name,
   * exactly as sent: a key present with a null value clears an optional field.
   */
  // TRACE: US-S1-F03-002 AC-S1-F03-002-03 AC-S1-F03-002-04 AC-S1-F03-002-05 AC-S1-F03-002-06
  // TRACE: AC-S1-F03-002-08 AC-S1-F03-002-09 AC-S1-F03-002-10 BR-AUTH-143 BR-AUTH-146 BR-AUTH-158
  // TRACE: BR-AUTH-159
  public StudentProfileResult correct(UUID accountId, Long version, Map<String, ?> raw) {
    CurrentAccount admin = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.STUDENT_PROFILE_CORRECT);
    ProfileChanges.Result changes = ProfileChanges.check(raw, true);
    if (!changes.valid()) {
      throw ProfileErrors.invalid(changes.violations());
    }
    if (version == null) {
      throw ProfileErrors.invalid("version", "REQUIRED", "Is required.");
    }
    transaction.executeWithoutResult(
        status -> apply(admin.accountId(), accountId, changes.values(), version, null));
    return directory
        .find(accountId)
        .map(row -> StudentProfileResult.of(row, StaffAccess.visibilityOf(admin)))
        .orElseThrow(() -> new StudentNotFoundException());
  }

  /**
   * Applies checked {@code values} in the caller's transaction; used directly and by an approved
   * correction request (AC-S1-F03-008-06). {@code expectedVersion} null skips the version check (a
   * request is decided on the current profile). Any failure must roll the caller back.
   *
   * @return whether anything changed
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean apply(
      UUID admin, UUID accountId, Map<String, String> values, Long expectedVersion, UUID request) {
    if (directory.find(accountId).isEmpty()) {
      throw new StudentNotFoundException(); // unknown, or not a Student
    }
    Map<String, Object> before = new LinkedHashMap<>();
    Map<String, Object> after = new LinkedHashMap<>();
    if (values.containsKey(ProfileChanges.EMAIL)) {
      String email = values.get(ProfileChanges.EMAIL);
      before.put(ProfileChanges.EMAIL, accounts.correctEmail(admin, accountId, email));
      after.put(ProfileChanges.EMAIL, email);
    }
    ProfileRow current = statements.lock(accountId).orElseThrow(ProfileErrors::stateConflict);
    if (current.status() != ProfileStatus.APPROVED) {
      throw ProfileErrors.stateConflict();
    }
    if (expectedVersion != null && current.version() != expectedVersion) {
      throw ProfileErrors.versionConflict();
    }
    Map<String, Object> stored = ProfileAudit.fields(current.fields());
    Map<String, String> profileChanges = new LinkedHashMap<>();
    values.forEach((field, value) -> {
      if (!field.equals(ProfileChanges.EMAIL)) {
        before.put(field, stored.get(field));
        after.put(field, value);
        if (!java.util.Objects.equals(stored.get(field), value)) {
          profileChanges.put(field, value);
        }
      }
    });
    boolean emailChanged =
        after.containsKey(ProfileChanges.EMAIL)
            && !after.get(ProfileChanges.EMAIL).equals(before.get(ProfileChanges.EMAIL));
    if (profileChanges.isEmpty() && !emailChanged) {
      return false;
    }
    statements.correct(accountId, profileChanges, admin, clock.instant());
    return audit.corrected(admin, accountId, before, after, request);
  }
}
