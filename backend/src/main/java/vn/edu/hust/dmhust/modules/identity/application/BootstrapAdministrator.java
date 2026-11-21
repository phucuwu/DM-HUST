package vn.edu.hust.dmhust.modules.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRules;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.AccountRoleRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.UserAccountRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;

/**
 * The initial System Administrator (US-S1-F02-001; DEC BQ-33; research B8; ERD1 §11), created once
 * from the start-up variables and from nowhere else:
 *
 * <ul>
 *   <li>without {@code DMS_BOOTSTRAP_ADMIN_EMAIL} nothing happens: no default account exists;
 *   <li>a missing full name or a missing or policy-breaking password creates nothing; the reason is
 *       logged, never the value;
 *   <li>otherwise one transaction inserts the Staff account with must-change, its
 *       SYSTEM_ADMINISTRATOR role, the {@code INITIAL_ADMIN} marker and the SUCCESS audit row;
 *   <li>if bootstrap is already complete, or the email is taken (by any account, in any case), or a
 *       concurrent bootstrap wins the marker, that transaction rolls back and a {@code
 *       BOOTSTRAP_REJECTED} row is written in a new one (FND-39).
 * </ul>
 */
// TRACE: US-S1-F02-001 AC-S1-F02-001-01 AC-S1-F02-001-02 AC-S1-F02-001-03
// TRACE: US-S1-F02-001 BR-AUTH-83 BR-AUTH-85 BR-AUTH-86
@Service
public class BootstrapAdministrator {

  static final String KEY = "INITIAL_ADMIN";
  private static final Logger LOG = LoggerFactory.getLogger(BootstrapAdministrator.class);

  /** The start-up variables; any may be null. */
  public record Settings(String email, String password, String fullName) {}

  /** What a run did. */
  public enum Outcome {
    NOT_CONFIGURED,
    INVALID_SETTINGS,
    COMPLETED,
    REJECTED
  }

  /** A declared rejection: rolled back, then audited as REJECTED. */
  static final class Rejected extends RuntimeException {
    Rejected(String reason) {
      super(reason);
    }
  }

  private final UserAccountRepository accounts;
  private final AccountRoleRepository roles;
  private final NamedParameterJdbcTemplate jdbc;
  private final PasswordPolicy policy;
  private final PasswordHasher hasher;
  private final IdentityAuditEvents audit;
  private final AuditedOperations audited;
  private final Clock clock;

  public BootstrapAdministrator(
      UserAccountRepository accounts,
      AccountRoleRepository roles,
      NamedParameterJdbcTemplate jdbc,
      PasswordPolicy policy,
      PasswordHasher hasher,
      IdentityAuditEvents audit,
      AuditedOperations audited,
      Clock clock) {
    this.accounts = accounts;
    this.roles = roles;
    this.jdbc = jdbc;
    this.policy = policy;
    this.hasher = hasher;
    this.audit = audit;
    this.audited = audited;
    this.clock = clock;
  }

  // TRACE: US-S1-F02-001 AC-S1-F02-001-07
  public Outcome run(Settings settings) {
    String email = LoginEmail.trimmed(settings.email());
    if (email == null || email.isEmpty()) {
      return Outcome.NOT_CONFIGURED;
    }
    String fullName = settings.fullName() == null ? null : settings.fullName().strip();
    if (!LoginEmail.isWellFormed(email)) {
      LOG.warn("Bootstrap skipped: DMS_BOOTSTRAP_ADMIN_EMAIL is not a valid email address.");
      return Outcome.INVALID_SETTINGS;
    }
    if (fullName == null || fullName.isEmpty() || fullName.length() > 200) {
      LOG.warn("Bootstrap skipped: DMS_BOOTSTRAP_ADMIN_FULL_NAME is missing or longer than 200.");
      return Outcome.INVALID_SETTINGS;
    }
    String password = settings.password();
    if (password == null || password.isEmpty()) {
      LOG.warn("Bootstrap skipped: DMS_BOOTSTRAP_ADMIN_PASSWORD is missing.");
      return Outcome.INVALID_SETTINGS;
    }
    if (!policy.violations(password).isEmpty()) {
      LOG.warn(
          "Bootstrap skipped: DMS_BOOTSTRAP_ADMIN_PASSWORD breaks the password policy ({}).",
          policy.violations(password));
      return Outcome.INVALID_SETTINGS;
    }
    String hash = hasher.hash(password);
    try {
      audited.run(() -> create(email, fullName, hash), BootstrapAdministrator::rejection);
      LOG.info("Bootstrap completed: the initial System Administrator was created.");
      return Outcome.COMPLETED;
    } catch (Rejected | DataIntegrityViolationException e) {
      LOG.warn("Bootstrap rejected: {}", reasonOf(e));
      return Outcome.REJECTED;
    }
  }

  // TRACE: US-S1-F02-001 AC-S1-F02-001-06
  // TRACE: US-S1-F02-006 AC-S1-F02-006-04
  private UUID create(String email, String fullName, String hash) {
    if (completed()) {
      throw new Rejected("bootstrap is already complete");
    }
    if (accounts.findByLoginEmail(email).isPresent()) {
      throw new Rejected("the email is already used by an account");
    }
    AccountRules.requireRolesForCreation(
        Classification.STAFF, List.of(RoleCode.SYSTEM_ADMINISTRATOR));
    Instant now = clock.instant();
    UUID id = UUID.randomUUID();
    accounts.saveAndFlush(UserAccountEntity.newStaff(id, email, fullName, hash, true, now, null));
    roles.saveAndFlush(new AccountRoleEntity(id, RoleCode.SYSTEM_ADMINISTRATOR, now, null));
    jdbc.update(
        "INSERT INTO system_bootstrap (bootstrap_key, account_id, completed_at)"
            + " VALUES (:key, :id, :now)",
        Map.of("key", KEY, "id", id, "now", java.sql.Timestamp.from(now)));
    audit.record(
        AuditEntry.withoutAccount(
            ActorType.BOOTSTRAP,
            "BOOTSTRAP_COMPLETED",
            "SYSTEM_BOOTSTRAP",
            KEY,
            null,
            Map.of("accountId", id.toString(), "role", RoleCode.SYSTEM_ADMINISTRATOR.name())));
    return id;
  }

  private boolean completed() {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM system_bootstrap WHERE bootstrap_key = :key",
            Map.of("key", KEY),
            Integer.class);
    return n != null && n > 0;
  }

  private static Optional<AuditedOperations.Rejection> rejection(RuntimeException failure) {
    if (failure instanceof Rejected || failure instanceof DataIntegrityViolationException) {
      return Optional.of(
          new AuditedOperations.Rejection(
              AuditEntry.withoutAccount(
                  ActorType.BOOTSTRAP, "BOOTSTRAP_REJECTED", "SYSTEM_BOOTSTRAP", KEY, null, null),
              reasonOf(failure)));
    }
    return Optional.empty();
  }

  /** A reason without values: the email, the name and the password never appear. */
  private static String reasonOf(RuntimeException failure) {
    return failure instanceof Rejected
        ? failure.getMessage()
        : "a concurrent bootstrap or account creation won (unique key)";
  }
}
