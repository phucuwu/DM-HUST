package vn.edu.hust.dmhust.modules.identity.application.auth.command;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.application.error.ValidationError;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRules;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.domain.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.RoleWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * Student self-registration (US-S1-F02-010; DEC BQ-26, BQ-35). The account is always an Active
 * Student holding only the Student role, with a non-temporary password stored as an Argon2id hash.
 * No session is opened. A duplicate email, in any case and with any surrounding spaces, is refused
 * by the unique index, so two concurrent registrations cannot both succeed.
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-01 AC-S1-F02-010-02 BR-AUTH-58 BR-AUTH-93 BR-AUTH-143
@Service
public class RegisterStudentHandler {

  public static final String EVENT = "ACCOUNT_REGISTERED";

  /** The created account. */
  public record Registered(UUID accountId, String email, Classification classification) {}

  private final AccountWriteRepository accounts;
  private final RoleWriteRepository roles;
  private final PasswordPolicy policy;
  private final PasswordHashing hasher;
  private final IdentityAuditEvents audit;
  private final Clock clock;

  public RegisterStudentHandler(
      AccountWriteRepository accounts,
      RoleWriteRepository roles,
      PasswordPolicy policy,
      PasswordHashing hasher,
      IdentityAuditEvents audit,
      Clock clock) {
    this.accounts = accounts;
    this.roles = roles;
    this.policy = policy;
    this.hasher = hasher;
    this.audit = audit;
    this.clock = clock;
  }

  /**
   * @throws IdentityException {@code VALIDATION_FAILED} for an invalid email or password, {@code
   *     EMAIL_ALREADY_USED} when any account already has the email
   */
  @Transactional
  // TRACE: US-S1-F02-010 AC-S1-F02-010-08
  public Registered register(String rawEmail, String password) {
    String email = LoginEmail.trimmed(rawEmail);
    validate(email, password);

    AccountRules.requireRolesForCreation(Classification.STUDENT, List.of(RoleCode.STUDENT));
    Instant now = clock.instant();
    UUID id = UUID.randomUUID();
    UserAccountEntity account;
    try {
      account =
          accounts.register(UserAccountEntity.newStudent(id, email, hasher.hash(password), now));
    } catch (DuplicateAccountEmailException e) {
      throw new IdentityException(IdentityErrorCode.EMAIL_ALREADY_USED);
    }
    roles.save(new AccountRoleEntity(id, RoleCode.STUDENT, now, null));

    Map<String, Object> values = new LinkedHashMap<>();
    values.put("classification", Classification.STUDENT.name());
    values.put("roles", List.of(RoleCode.STUDENT.name()));
    values.put("active", true);
    audit.record(
        AuditEntry.withoutAccount(
            ActorType.SYSTEM, EVENT, "USER_ACCOUNT", id.toString(), null, values));
    return new Registered(id, account.getLoginEmail(), Classification.STUDENT);
  }

  private void validate(String email, String password) {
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
        details.add(new ValidationError("password", violation.name(), message(violation)));
      }
    }
    if (!details.isEmpty()) {
      throw IdentityException.validation(details);
    }
  }

  private static String message(PasswordPolicy.Violation violation) {
    return switch (violation) {
      case TOO_SHORT -> "Must have at least " + PasswordPolicy.MIN_LENGTH + " characters.";
      case TOO_LONG -> "Must have at most " + PasswordPolicy.MAX_LENGTH + " characters.";
      case COMMON -> "Is too common.";
    };
  }
}
