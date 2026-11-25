package vn.edu.hust.dmhust.modules.identity.application.bootstrap.command;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.audit.IdentityAuditEvents;
import vn.edu.hust.dmhust.modules.identity.application.auth.port.PasswordHashing;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRules;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.RoleWriteRepository;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * Demo staff accounts for development profiles (US-S1-F02-004; DEC BQ-10, BQ-23; research B9): one
 * Active Staff account per configured role, its password not temporary (accepted risk AR-3). An
 * existing email, in any case, is skipped untouched: no Sprint 1 path changes an existing account's
 * roles, classification or password. Incomplete or policy-breaking settings are skipped and logged
 * without values.
 */
// TRACE: US-S1-F02-004 AC-S1-F02-004-01 AC-S1-F02-004-03 BR-AUTH-51 BR-AUTH-59
@Service
public class SeedStaffAccountsHandler {

  public static final String EVENT = "ACCOUNT_SEEDED";
  private static final Logger LOG = LoggerFactory.getLogger(SeedStaffAccountsHandler.class);

  /** One account to seed; the variable prefix names it in logs. */
  public record Seed(
      String variablePrefix, RoleCode role, String email, String fullName, String password) {}

  private final AccountReadRepository readAccounts;
  private final AccountWriteRepository accounts;
  private final RoleWriteRepository roles;
  private final PasswordPolicy policy;
  private final PasswordHashing hasher;
  private final IdentityAuditEvents events;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public SeedStaffAccountsHandler(
      AccountReadRepository readAccounts,
      AccountWriteRepository accounts,
      RoleWriteRepository roles,
      PasswordPolicy policy,
      PasswordHashing hasher,
      IdentityAuditEvents events,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.readAccounts = readAccounts;
    this.accounts = accounts;
    this.roles = roles;
    this.policy = policy;
    this.hasher = hasher;
    this.events = events;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /** Seeds each configured account; returns how many were created. */
  public int seed(List<Seed> seeds) {
    int created = 0;
    for (Seed seed : seeds) {
      if (seedOne(seed)) {
        created++;
      }
    }
    return created;
  }

  // TRACE: US-S1-F02-006 AC-S1-F02-006-04
  private boolean seedOne(Seed seed) {
    String email = LoginEmail.trimmed(seed.email());
    if (email == null || email.isEmpty()) {
      return false;
    }
    String fullName = seed.fullName() == null ? null : seed.fullName().strip();
    if (!LoginEmail.isWellFormed(email)
        || fullName == null
        || fullName.isEmpty()
        || seed.password() == null
        || !policy.violations(seed.password()).isEmpty()) {
      LOG.warn(
          "Seed {} skipped: its email, full name or password is missing or invalid.",
          seed.variablePrefix());
      return false;
    }
    AccountRules.requireRolesForCreation(Classification.STAFF, List.of(seed.role()));
    if (readAccounts.findByLoginEmail(email).isPresent()) {
      LOG.info("Seed {} skipped: an account with that email exists.", seed.variablePrefix());
      return false;
    }
    String hash = hasher.hash(seed.password());
    try {
      transaction.executeWithoutResult(status -> {
        Instant now = clock.instant();
        UUID id = UUID.randomUUID();
        accounts.saveAndFlush(UserAccount.newStaff(id, email, fullName, hash, false, now, null));
        roles.saveAndFlush(AccountRole.assign(id, seed.role(), now, null));
        events.record(
            AuditEntry.withoutAccount(
                ActorType.SEED,
                EVENT,
                "USER_ACCOUNT",
                id.toString(),
                null,
                Map.of("classification", "STAFF", "roles", List.of(seed.role().name()))));
      });
      LOG.info("Seed {} created.", seed.variablePrefix());
      return true;
    } catch (DataIntegrityViolationException e) {
      LOG.info("Seed {} skipped: the email was taken meanwhile.", seed.variablePrefix());
      return false;
    }
  }
}
