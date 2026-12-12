package vn.edu.hust.dmhust.modules.identity.application.staff;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.account.CredentialDelivery;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.TemporaryPasswordGenerator;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.recovery.RecoveryPolicies;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleRemovalParticipant;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.StaffTarget;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.StaffAccountWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitSubject;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimiter;

/**
 * Staff accounts and their roles (S2-F12 slice S6, US-S2-F12-001 and 002), by a System
 * Administrator. A role change takes the System Administrator {@code role} row, then the account,
 * then its role rows (data-model.md section 3), so it serializes with deactivation and keeps one
 * Active System Administrator (AC-S2-F12-002-04).
 */
@Service
public class ManageStaffAccountHandler {

  public static final String STAFF_ACCOUNT_CREATED_EVENT = "STAFF_ACCOUNT_CREATED";
  public static final String ROLES_CHANGED_EVENT = "ACCOUNT_ROLES_CHANGED";
  public static final String ROLE_CHANGED_REASON = "ROLE_CHANGED";
  static final int MAX_FULL_NAME = 200;

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final StaffAccountWriteRepository staff;
  private final SessionWriteRepository sessions;
  private final PasswordHashing hasher;
  private final TemporaryPasswordGenerator generator;
  private final IdentityAuditEvents audit;
  private final AuditedOperations audited;
  private final CredentialDelivery delivery;
  private final RateLimiter limiter;
  private final List<RoleRemovalParticipant> participants;
  private final TransactionTemplate transaction;
  private final Clock clock;

  // TRACE: US-S2-F12-001 US-S2-F12-002
  public ManageStaffAccountHandler(
      IdentityQueries identity,
      Permissions permissions,
      StaffAccountWriteRepository staff,
      SessionWriteRepository sessions,
      PasswordHashing hasher,
      TemporaryPasswordGenerator generator,
      IdentityAuditEvents audit,
      AuditedOperations audited,
      CredentialDelivery delivery,
      RateLimiter limiter,
      List<RoleRemovalParticipant> participants,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.staff = staff;
    this.sessions = sessions;
    this.hasher = hasher;
    this.generator = generator;
    this.audit = audit;
    this.audited = audited;
    this.delivery = delivery;
    this.limiter = limiter;
    this.participants = List.copyOf(participants);
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * Creates an Active Staff account with exactly {@code roles} and a temporary password, returned
   * once, valid one hour and emailed after commit (AC-S2-F12-001-01 to 001-04). The initial email
   * starts the replacement cooldown (AC-S2-F12-004-03).
   *
   * @throws DomainException {@code VALIDATION_FAILED} for a missing name or email, no staff role or
   *     the Student role; {@code EMAIL_ALREADY_USED} (409) for an email any account uses, ignoring
   *     case and Inactive accounts included. Nothing is created or sent in either case.
   */
  // TRACE: US-S2-F12-001 AC-S2-F12-001-01 AC-S2-F12-001-02 AC-S2-F12-001-03 AC-S2-F12-001-04
  // TRACE: BR-AUTH-41 BR-AUTH-43 BR-AUTH-45 BR-AUTH-47 BR-AUTH-143 BR-AUTH-146 BR-AUTH-202
  // TRACE: BR-AUTH-204
  public StaffAccountResult create(String fullName, String email, List<String> roles) {
    permissions.require(Operation.STAFF_ACCOUNT_CREATE);
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    List<ValidationError> details = new ArrayList<>();
    String name = fullName == null ? "" : fullName.strip();
    if (name.isEmpty()) {
      details.add(new ValidationError("fullName", "REQUIRED", "Is required."));
    } else if (name.length() > MAX_FULL_NAME) {
      details.add(new ValidationError("fullName", "TOO_LONG", "Is too long."));
    }
    String login = email == null ? "" : LoginEmail.trimmed(email);
    if (login.isEmpty()) {
      details.add(new ValidationError("email", "REQUIRED", "Is required."));
    } else if (login.length() > LoginEmail.MAX_LENGTH || !LoginEmail.isWellFormed(login)) {
      details.add(new ValidationError("email", "EMAIL", "Is not a valid email address."));
    }
    Set<RoleCode> wanted = staffRoles(roles, details);
    if (!details.isEmpty()) {
      throw IdentityErrorCode.validation(details);
    }
    String temporary = generator.generate();
    String hash = hasher.hash(temporary);
    UUID id = UUID.randomUUID();
    return delivery.inTransaction(
        transaction,
        status -> {
          if (wanted.contains(RoleCode.SYSTEM_ADMINISTRATOR)) {
            // The role changes' lock order: the administrator guard before any row that
            // references the acting administrator, so the two never wait on each other.
            staff.lockAdministratorRole();
          }
          Instant now = now();
          Instant expiresAt = now.plus(ManageAccountHandler.TEMPORARY_PASSWORD_LIFETIME);
          try {
            staff.createStaff(id, login, name, hash, expiresAt, wanted, admin.accountId(), now);
          } catch (DuplicateAccountEmailException e) {
            throw IdentityErrorCode.EMAIL_ALREADY_USED.toException();
          }
          Map<String, Object> values = new LinkedHashMap<>();
          values.put("fullName", name);
          values.put("email", login);
          values.put("roles", sorted(wanted));
          values.put("expiresAt", expiresAt.toString());
          audit.record(
              AuditEntry.byUser(
                  admin.accountId(),
                  STAFF_ACCOUNT_CREATED_EVENT,
                  "USER_ACCOUNT",
                  id.toString(),
                  null,
                  values));
          limiter.recordCooldown(RecoveryPolicies.REPLACEMENT, RateLimitSubject.account(id));
          delivery.temporaryPassword(id, login, temporary, expiresAt);
          return new StaffAccountResult(
              id, name, login, sorted(wanted), true, true, temporary, expiresAt);
        });
  }

  /**
   * Applies an intended staff role set with a reason (AC-S2-F12-002-01 to 002-05). An actual change
   * ends every session of the account in the same transaction; an unchanged set changes nothing.
   *
   * @throws DomainException {@code VALIDATION_FAILED} for a missing reason, an invalid role set or
   *     a Student target, {@code NOT_FOUND} for an unknown account, {@code LAST_ADMINISTRATOR}
   *     (409, audited as REJECTED) when it would leave no Active System Administrator
   */
  // TRACE: US-S2-F12-002 AC-S2-F12-002-01 AC-S2-F12-002-02 AC-S2-F12-002-03 AC-S2-F12-002-04
  // TRACE: AC-S2-F12-002-05 US-S2-F12-008 AC-S2-F12-008-07 BR-AUTH-30 BR-AUTH-31 BR-AUTH-32
  // TRACE: BR-AUTH-33 BR-AUTH-35 BR-AUTH-48
  // TRACE: BR-AUTH-54 BR-AUTH-63 BR-AUTH-65 BR-AUTH-66 BR-AUTH-67
  public StaffAccountResult changeRoles(UUID target, List<String> roles, String reason) {
    permissions.require(Operation.STAFF_ROLE_CHANGE);
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    String operatorReason = ManageAccountHandler.requireReason(reason);
    List<ValidationError> details = new ArrayList<>();
    Set<RoleCode> wanted = staffRoles(roles, details);
    if (!details.isEmpty()) {
      throw IdentityErrorCode.validation(details);
    }
    return audited.run(
        () -> changeOnce(admin.accountId(), target, wanted, operatorReason),
        failure ->
            failure instanceof DomainException e
                    && IdentityErrorCode.LAST_ADMINISTRATOR.name().equals(e.code())
                ? Optional.of(
                    new AuditedOperations.Rejection(
                        AuditEntry.byUser(
                                admin.accountId(),
                                ROLES_CHANGED_EVENT,
                                "USER_ACCOUNT",
                                target.toString(),
                                null,
                                Map.of("roles", sorted(wanted)))
                            .withReason(operatorReason),
                        IdentityErrorCode.LAST_ADMINISTRATOR.name()))
                : Optional.empty());
  }

  private StaffAccountResult changeOnce(
      UUID actor, UUID target, Set<RoleCode> wanted, String reason) {
    staff.lockAdministratorRole();
    StaffTarget current = staff.lockAccount(target).orElseThrow(DomainException::notFound);
    if (current.classification() != Classification.STAFF) {
      throw IdentityErrorCode.validation(
          List.of(new ValidationError("accountId", "NOT_STAFF", "Is not a Staff account.")));
    }
    if (current.roles().equals(wanted)) {
      return new StaffAccountResult(
          target, null, null, sorted(wanted), current.active(), false, null, null);
    }
    boolean losesAdministrator =
        current.roles().contains(RoleCode.SYSTEM_ADMINISTRATOR)
            && !wanted.contains(RoleCode.SYSTEM_ADMINISTRATOR);
    if (losesAdministrator && current.active() && staff.otherActiveAdministrators(target) == 0) {
      throw IdentityErrorCode.LAST_ADMINISTRATOR.toException();
    }
    Instant now = now();
    staff.applyRoles(target, wanted, actor, now);
    // S7 (AC-S2-F12-008-07): other modules end what a removed role gave, in this transaction and
    // after the account lock, before the sessions (lock order role, user_account, then theirs).
    for (RoleCode removed : current.roles()) {
      if (!wanted.contains(removed)) {
        var role = vn.edu.hust.dmhust.modules.identity.contract.RoleCode.valueOf(removed.name());
        for (RoleRemovalParticipant participant : participants) {
          participant.roleRemoved(target, role, actor, reason, now);
        }
      }
    }
    int revoked = sessions.revokeSessions(target, ROLE_CHANGED_REASON, now);
    audit.record(
        AuditEntry.byUser(
                actor,
                ROLES_CHANGED_EVENT,
                "USER_ACCOUNT",
                target.toString(),
                Map.of("roles", sorted(current.roles())),
                Map.of("roles", sorted(wanted), "sessionsRevoked", revoked))
            .withReason(reason));
    return new StaffAccountResult(
        target, null, null, sorted(wanted), current.active(), true, null, null);
  }

  /** One or more distinct staff roles; never the Student role (AC-S2-F12-001-02, 002-03). */
  private static Set<RoleCode> staffRoles(List<String> roles, List<ValidationError> details) {
    Set<RoleCode> wanted = EnumSet.noneOf(RoleCode.class);
    if (roles == null || roles.isEmpty()) {
      details.add(new ValidationError("roles", "REQUIRED", "At least one staff role is required."));
      return wanted;
    }
    for (String code : roles) {
      RoleCode role;
      try {
        role = RoleCode.valueOf(code == null ? "" : code.strip());
      } catch (IllegalArgumentException e) {
        details.add(new ValidationError("roles", "UNKNOWN_ROLE", "Contains an unknown role."));
        continue;
      }
      if (role.classification() != Classification.STAFF) {
        details.add(new ValidationError("roles", "STUDENT_ROLE", "Must not contain Student."));
      } else if (!wanted.add(role)) {
        details.add(new ValidationError("roles", "DUPLICATE_ROLE", "Contains a role twice."));
      }
    }
    return wanted;
  }

  private static List<String> sorted(Set<RoleCode> roles) {
    return roles.stream().map(Enum::name).sorted().toList();
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
