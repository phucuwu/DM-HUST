package vn.edu.hust.dmhust.modules.identity.application.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.TemporaryPasswordGenerator;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.recovery.RecoveryPolicies;
import vn.edu.hust.dmhust.modules.identity.contract.AccountAdministration;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.EndReason;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.Purpose;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRules;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountActionLinkWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountNotFoundException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimitSubject;
import vn.edu.hust.dmhust.platform.ratelimit.RateLimiter;

/**
 * Account commands: student self-registration, own password change, administrator password reset,
 * email correction, and account deactivation/reactivation with the last-administrator guard.
 */
@Service
public class ManageAccountHandler implements AccountLifecycle, AccountAdministration {

  /** An administrator's reason: 1 to 500 characters (http-api S4), below the audit's own limit. */
  public static final int MAX_REASON = 500;

  public static final String REGISTER_EVENT = "ACCOUNT_REGISTERED";
  public static final String PASSWORD_CHANGED_EVENT = "PASSWORD_CHANGED";
  public static final String PASSWORD_CHANGED_REASON = "PASSWORD_CHANGED";
  public static final String PASSWORD_RESET_EVENT = "PASSWORD_RESET";
  public static final String PASSWORD_RESET_REASON = "PASSWORD_RESET";
  public static final String DEACTIVATE_EVENT = "ACCOUNT_DEACTIVATED";
  public static final String DEACTIVATE_REASON = "DEACTIVATED";
  public static final String EMAIL_INDEX = "ux_user_account_login_email";

  /** A temporary password stops working one hour after issuance (BR-S2-ACC-03, BR-AUTH-193). */
  public static final Duration TEMPORARY_PASSWORD_LIFETIME = Duration.ofHours(1);

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final AccountWriteRepository accounts;
  private final SessionWriteRepository sessions;
  private final PasswordPolicy policy;
  private final PasswordHashing hasher;
  private final TemporaryPasswordGenerator generator;
  private final IdentityAuditEvents audit;
  private final AuditedOperations audited;
  private final TransactionTemplate transaction;
  private final AccountReadRepository readAccounts;
  private final AccountActionLinkWriteRepository links;
  private final RateLimiter limiter;
  private final CredentialDelivery delivery;
  private final Clock clock;

  // TRACE: US-S1-F02-008 AC-S1-F02-008-01 AC-S1-F02-008-02 BR-AUTH-63 BR-AUTH-64 BR-AUTH-67
  // TRACE: US-S1-F02-012 AC-S1-F02-012-01 AC-S1-F02-012-02 AC-S1-F02-012-03
  // TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
  public ManageAccountHandler(
      IdentityQueries identity,
      Permissions permissions,
      AccountWriteRepository accounts,
      SessionWriteRepository sessions,
      PasswordPolicy policy,
      PasswordHashing hasher,
      TemporaryPasswordGenerator generator,
      IdentityAuditEvents audit,
      AuditedOperations audited,
      PlatformTransactionManager transactions,
      AccountReadRepository readAccounts,
      AccountActionLinkWriteRepository links,
      RateLimiter limiter,
      CredentialDelivery delivery,
      Clock clock) {
    this.identity = identity;
    this.permissions = permissions;
    this.accounts = accounts;
    this.sessions = sessions;
    this.policy = policy;
    this.hasher = hasher;
    this.generator = generator;
    this.audit = audit;
    this.audited = audited;
    this.transaction = new TransactionTemplate(transactions);
    this.readAccounts = readAccounts;
    this.links = links;
    this.limiter = limiter;
    this.delivery = delivery;
    this.clock = clock;
  }

  /**
   * Student self-registration (US-S1-F02-010; DEC BQ-26, BQ-35).
   *
   * @throws DomainException {@code VALIDATION_FAILED} for an invalid email or password, {@code
   *     EMAIL_ALREADY_USED} when any account already has the email
   */
  // TRACE: US-S1-F02-010 AC-S1-F02-010-01 AC-S1-F02-010-02 BR-AUTH-58 BR-AUTH-93 BR-AUTH-143
  // TRACE: US-S1-F02-010 AC-S1-F02-010-08
  public AccountRegistrationResult register(String rawEmail, String password) {
    String email = LoginEmail.trimmed(rawEmail);
    validateRegistration(email, password);

    AccountRules.requireRolesForCreation(Classification.STUDENT, List.of(RoleCode.STUDENT));
    String hash = hasher.hash(password);
    return transaction.execute(status -> {
      Instant now = clock.instant();
      UUID id = UUID.randomUUID();
      UserAccount account;
      try {
        account = accounts.register(UserAccount.newStudent(id, email, hash, now));
      } catch (DuplicateAccountEmailException e) {
        throw IdentityErrorCode.EMAIL_ALREADY_USED.toException();
      }
      accounts.saveRole(AccountRole.assign(id, RoleCode.STUDENT, now, null));

      Map<String, Object> values = new LinkedHashMap<>();
      values.put("classification", Classification.STUDENT.name());
      values.put("roles", List.of(RoleCode.STUDENT.name()));
      values.put("active", true);
      audit.record(
          AuditEntry.withoutAccount(
              ActorType.SYSTEM, REGISTER_EVENT, "USER_ACCOUNT", id.toString(), null, values));
      return new AccountRegistrationResult(id, account.loginEmail(), Classification.STUDENT);
    });
  }

  /**
   * A user changes their own password (DEC BQ-27b; research B11), revoking every other session
   * while keeping the current one active.
   */
  // TRACE: US-S1-F02-012 AC-S1-F02-012-01 AC-S1-F02-012-02 AC-S1-F02-012-03
  public void changePassword(String currentPassword, String newPassword) {
    CurrentAccount account =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    validatePasswordChange(currentPassword, newPassword);
    // Read without locking and run Argon2id outside the transaction so a row lock and pooled
    // connection are never held across password hashing (same pattern as signIn).
    String stored =
        readAccounts
            .findPasswordHashById(account.accountId())
            .orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    if (!hasher.matches(currentPassword, stored)) {
      throw incorrectCurrentPassword();
    }
    String newHash = hasher.hash(newPassword);
    transaction.executeWithoutResult(status -> {
      String lockedHash =
          accounts
              .lockPasswordHash(account.accountId())
              .orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
      if (!stored.equals(lockedHash)) {
        throw incorrectCurrentPassword();
      }
      Instant now = clock.instant();
      // An expired temporary password is refused as the current password too (P-01).
      // TRACE: US-S2-F12-001 AC-S2-F12-001-04
      if (accounts
          .temporaryPasswordExpiresAt(account.accountId())
          .filter(expiry -> !now.isBefore(expiry))
          .isPresent()) {
        throw IdentityErrorCode.validation(
            List.of(
                new ValidationError(
                    "currentPassword",
                    "EXPIRED",
                    "The temporary password has expired. Request a new one.")));
      }
      accounts.setPassword(account.accountId(), newHash, false, account.accountId(), now, null);
      // The owner chose a password: the replacement flow has ended (AC-S2-F12-004-05).
      links.endOpen(
          account.accountId(), Purpose.REPLACEMENT_CONFIRMATION, EndReason.FLOW_ENDED, now);
      int revoked =
          sessions.revokeSessionsExcept(
              account.accountId(), account.sessionId(), PASSWORD_CHANGED_REASON, now);
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("otherSessionsRevoked", revoked);
      values.put("forcedChange", false);
      audit.record(
          AuditEntry.byUser(
              account.accountId(),
              PASSWORD_CHANGED_EVENT,
              "USER_ACCOUNT",
              account.accountId().toString(),
              null,
              values));
    });
  }

  private static DomainException incorrectCurrentPassword() {
    return IdentityErrorCode.validation(
        List.of(
            new ValidationError(
                "currentPassword", "INCORRECT", "The current password is incorrect.")));
  }

  /**
   * A System Administrator resets another account's password (DEC BQ-27c), with a reason (S2-F12
   * AC-S2-F12-003-01). The temporary password expires one hour after issuance and is emailed to the
   * account's address after commit; a failed delivery leaves the reset in place (AC-S2-F12-003-02).
   *
   * @return the temporary password, to be shown once, and its expiry
   */
  // TRACE: US-S1-F02-012 AC-S1-F02-012-04 AC-S1-F02-012-05
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01 AC-S2-F12-003-02 AC-S2-F12-001-04 AC-S2-F12-012-02
  // TRACE: BR-AUTH-192 BR-AUTH-193
  public TemporaryPasswordResult resetPassword(UUID targetId, String reason) {
    permissions.require(Operation.PASSWORD_RESET);
    CurrentAccount admin =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException);
    String operatorReason = requireReason(reason);
    if (admin.accountId().equals(targetId)) {
      throw IdentityErrorCode.FORBIDDEN.toException();
    }
    String temporary = generator.generate();
    String hash = hasher.hash(temporary);
    return delivery.inTransaction(
        transaction,
        status -> {
          if (accounts.lockPasswordHash(targetId).isEmpty()) {
            throw DomainException.notFound();
          }
          Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
          Instant expiresAt = now.plus(TEMPORARY_PASSWORD_LIFETIME);
          accounts.setPassword(targetId, hash, true, admin.accountId(), now, expiresAt);
          // A new temporary password ends older confirmation links (P-03) and starts the
          // replacement
          // cooldown without consuming allowance (AC-S2-F12-004-03); the advisory lock comes last.
          links.endOpen(targetId, Purpose.REPLACEMENT_CONFIRMATION, EndReason.SUPERSEDED, now);
          limiter.recordCooldown(RecoveryPolicies.REPLACEMENT, RateLimitSubject.account(targetId));
          int revoked = sessions.revokeSessions(targetId, PASSWORD_RESET_REASON, now);
          Map<String, Object> values = new LinkedHashMap<>();
          values.put("forcedChange", true);
          values.put("sessionsRevoked", revoked);
          values.put("expiresAt", expiresAt.toString());
          audit.record(
              AuditEntry.byUser(
                      admin.accountId(),
                      PASSWORD_RESET_EVENT,
                      "USER_ACCOUNT",
                      targetId.toString(),
                      null,
                      values)
                  .withReason(operatorReason));
          String email = readAccounts.findById(targetId).map(UserAccount::loginEmail).orElseThrow();
          delivery.temporaryPassword(targetId, email, temporary, expiresAt);
          return new TemporaryPasswordResult(temporary, expiresAt);
        });
  }

  /**
   * The administrator's reason, trimmed: required and at most 500 characters (S2-F12
   * AC-S2-F12-003-01), checked before anything changes.
   */
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01
  public static String requireReason(String reason) {
    if (reason == null || reason.isBlank()) {
      throw IdentityErrorCode.validation(
          List.of(new ValidationError("reason", "REQUIRED", "Is required.")));
    }
    String trimmed = reason.strip();
    if (trimmed.length() > MAX_REASON) {
      throw IdentityErrorCode.validation(
          List.of(new ValidationError("reason", "TOO_LONG", "Is too long.")));
    }
    return trimmed;
  }

  /** Deactivation with the last-administrator guard (US-S1-F02-008; ERD1 §11; FND-31). */
  // TRACE: US-S1-F02-008 AC-S1-F02-008-01 AC-S1-F02-008-02 BR-AUTH-63 BR-AUTH-64 BR-AUTH-67
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01
  @Override
  public boolean deactivate(UUID actor, UUID target, String reason) {
    String operatorReason = requireReason(reason);
    return audited.run(
        () -> deactivateOnce(actor, target, operatorReason),
        failure ->
            failure instanceof DomainException e
                    && IdentityErrorCode.LAST_ADMINISTRATOR.name().equals(e.code())
                ? Optional.of(
                    new AuditedOperations.Rejection(
                        AuditEntry.byUser(
                            actor, DEACTIVATE_EVENT, "USER_ACCOUNT", target.toString(), null, null),
                        IdentityErrorCode.LAST_ADMINISTRATOR.name()))
                : Optional.empty());
  }

  /** Reactivation (PR-AUTH-05; BR-AUTH-36 to 40; S1-F02 T099). */
  // TRACE: US-S1-F03-004 AC-S1-F03-004-03 BR-AUTH-36 BR-AUTH-37 BR-AUTH-38 BR-AUTH-39 BR-AUTH-40
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01
  @Override
  public boolean reactivate(UUID actor, UUID target, String reason) {
    String operatorReason = requireReason(reason);
    return audited.run(
        () -> reactivateOnce(actor, target, operatorReason), failure -> Optional.empty());
  }

  /**
   * A System Administrator's correction of a sign-in email inside the caller's transaction (S1-F02
   * T099; S1-F03 AC-S1-F03-002-06, 002-07, 002-11).
   */
  // TRACE: US-S1-F03-002 AC-S1-F03-002-06 AC-S1-F03-002-07 AC-S1-F03-002-11 BR-AUTH-143 BR-AUTH-144
  // TRACE: BR-AUTH-146
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public String correctEmail(UUID actor, UUID target, String email) {
    String trimmed = LoginEmail.trimmed(email);
    if (!LoginEmail.isWellFormed(trimmed)) {
      throw IdentityErrorCode.validation(
          List.of(new ValidationError("email", "INVALID_FORMAT", "Is not a valid email.")));
    }
    try {
      return accounts.correctEmail(actor, target, trimmed, clock.instant());
    } catch (AccountNotFoundException e) {
      throw DomainException.notFound();
    } catch (DuplicateAccountEmailException e) {
      throw IdentityErrorCode.EMAIL_ALREADY_USED.toException();
    }
  }

  private boolean deactivateOnce(UUID actor, UUID target, String reason) {
    accounts.lockAdministratorRole();
    boolean active;
    try {
      active = accounts.lockActive(target);
    } catch (AccountNotFoundException e) {
      throw DomainException.notFound();
    }
    if (!active) {
      return false;
    }
    if (accounts.isAdministrator(target) && accounts.otherActiveAdministrators(target) == 0) {
      throw IdentityErrorCode.LAST_ADMINISTRATOR.toException();
    }
    Instant now = clock.instant();
    accounts.deactivate(actor, target, now);
    // Every outstanding link stops in the same transaction; reactivation never revives one.
    // TRACE: US-S2-F12-003 AC-S2-F12-003-03 BR-AUTH-26
    links.endOpen(target, null, EndReason.DEACTIVATED, now);
    int revoked = sessions.revokeSessions(target, DEACTIVATE_REASON, now);
    audit.record(
        AuditEntry.byUser(
                actor,
                DEACTIVATE_EVENT,
                "USER_ACCOUNT",
                target.toString(),
                Map.of("active", true),
                Map.of("active", false, "sessionsRevoked", revoked))
            .withReason(reason));
    return true;
  }

  private boolean reactivateOnce(UUID actor, UUID target, String reason) {
    boolean active;
    try {
      active = accounts.lockActive(target);
    } catch (AccountNotFoundException e) {
      throw DomainException.notFound();
    }
    if (active) {
      return false;
    }
    Instant now = clock.instant();
    accounts.reactivate(actor, target, now);
    audit.record(
        AuditEntry.byUser(
                actor,
                IdentityAuditEvents.ACCOUNT_REACTIVATED,
                "USER_ACCOUNT",
                target.toString(),
                Map.of("active", false),
                Map.of("active", true))
            .withReason(reason));
    return true;
  }

  private void validateRegistration(String email, String password) {
    List<ValidationError> details = new ArrayList<>();
    if (email == null || email.isEmpty()) {
      details.add(new ValidationError("email", "REQUIRED", "Is required."));
    } else if (email.length() > LoginEmail.MAX_LENGTH) {
      details.add(new ValidationError("email", "TOO_LONG", "Is too long."));
    } else if (!LoginEmail.isWellFormed(email)) {
      details.add(new ValidationError("email", "EMAIL", "Is not a valid email address."));
    }
    if (password == null || password.isEmpty()) {
      details.add(new ValidationError("password", "REQUIRED", "Is required."));
    } else {
      for (PasswordPolicy.Violation violation : policy.violations(password)) {
        details.add(
            new ValidationError("password", violation.name(), registrationMessage(violation)));
      }
    }
    if (!details.isEmpty()) {
      throw IdentityErrorCode.validation(details);
    }
  }

  private void validatePasswordChange(String currentPassword, String newPassword) {
    List<ValidationError> details = new ArrayList<>();
    if (currentPassword == null || currentPassword.isEmpty()) {
      details.add(new ValidationError("currentPassword", "REQUIRED", "Is required."));
    } else if (PasswordPolicy.length(currentPassword) > PasswordPolicy.MAX_LENGTH) {
      // No stored password is longer (contract maxLength 64): refused before Argon2id hashing.
      details.add(new ValidationError("currentPassword", "TOO_LONG", "Is too long."));
    }
    if (newPassword == null || newPassword.isEmpty()) {
      details.add(new ValidationError("newPassword", "REQUIRED", "Is required."));
    } else {
      for (PasswordPolicy.Violation violation : policy.violations(newPassword)) {
        details.add(
            new ValidationError(
                "newPassword", violation.name(), "Does not meet the password policy."));
      }
    }
    if (!details.isEmpty()) {
      throw IdentityErrorCode.validation(details);
    }
  }

  private static String registrationMessage(PasswordPolicy.Violation violation) {
    return switch (violation) {
      case TOO_SHORT -> "Must have at least " + PasswordPolicy.MIN_LENGTH + " characters.";
      case TOO_LONG -> "Must have at most " + PasswordPolicy.MAX_LENGTH + " characters.";
      case COMMON -> "Is too common.";
    };
  }
}
