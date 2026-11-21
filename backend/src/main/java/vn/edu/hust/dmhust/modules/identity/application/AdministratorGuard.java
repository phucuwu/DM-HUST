package vn.edu.hust.dmhust.modules.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.hust.dmhust.modules.identity.api.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.IdentityStatements;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityException;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;

/**
 * Deactivation with the last-administrator guard (US-S1-F02-008; ERD1 §11; FND-31). At READ
 * COMMITTED, the transaction locks the SYSTEM_ADMINISTRATOR {@code role} row {@code FOR UPDATE}, so
 * every deactivation that could remove an administrator runs one at a time; it then locks the
 * target and, when the target is an Active administrator, counts the other Active ones afresh. Two
 * administrators deactivating each other at once therefore cannot both succeed. The account and its
 * sessions change in the same transaction; a rejection is audited after the rollback.
 *
 * <p>{@code [ENG]} Both outcomes are audited as {@code ACCOUNT_DEACTIVATED} (SUCCESS or REJECTED
 * with the reason {@code LAST_ADMINISTRATOR}); data-model.md names no event for deactivation, which
 * S1-F03 owns.
 */
// TRACE: US-S1-F02-008 AC-S1-F02-008-01 AC-S1-F02-008-02 BR-AUTH-63 BR-AUTH-64 BR-AUTH-67
@Service
public class AdministratorGuard implements AccountLifecycle {

  static final String EVENT = "ACCOUNT_DEACTIVATED";
  static final String REASON = "DEACTIVATED";

  private final NamedParameterJdbcTemplate jdbc;
  private final IdentityStatements statements;
  private final IdentityAuditEvents audit;
  private final AuditedOperations audited;
  private final Clock clock;

  // TRACE: US-S1-F02-008 AC-S1-F02-008-01 AC-S1-F02-008-02 BR-AUTH-63 BR-AUTH-64 BR-AUTH-67
  public AdministratorGuard(
      NamedParameterJdbcTemplate jdbc,
      IdentityStatements statements,
      IdentityAuditEvents audit,
      AuditedOperations audited,
      Clock clock) {
    this.jdbc = jdbc;
    this.statements = statements;
    this.audit = audit;
    this.audited = audited;
    this.clock = clock;
  }

  @Override
  // TRACE: US-S1-F02-010 AC-S1-F02-010-07
  public boolean deactivate(UUID actor, UUID target, String reason) {
    if (reason == null || reason.isBlank()) {
      throw new IllegalArgumentException("A deactivation needs a reason");
    }
    String why = reason.strip();
    return audited.run(
        () -> deactivateOnce(actor, target, why),
        failure ->
            failure instanceof IdentityException e
                    && e.code() == IdentityErrorCode.LAST_ADMINISTRATOR
                ? Optional.of(
                    new AuditedOperations.Rejection(
                        AuditEntry.byUser(
                            actor,
                            EVENT,
                            "USER_ACCOUNT",
                            target.toString(),
                            null,
                            Map.of("reason", why)),
                        IdentityErrorCode.LAST_ADMINISTRATOR.name()))
                : Optional.empty());
  }

  private boolean deactivateOnce(UUID actor, UUID target, String reason) {
    jdbc.queryForList(
        "SELECT code FROM role WHERE code = 'SYSTEM_ADMINISTRATOR' FOR UPDATE",
        Map.of(),
        String.class);
    if (!lockActive(target)) {
      return false; // already Inactive: nothing to do
    }
    if (isAdministrator(target) && otherActiveAdministrators(target) == 0) {
      throw new IdentityException(IdentityErrorCode.LAST_ADMINISTRATOR);
    }
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = :now, updated_at = :now,"
            + " updated_by = :actor, version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", target)
            .addValue("actor", actor)
            .addValue("now", java.sql.Timestamp.from(now)));
    int revoked = statements.revokeSessions(target, REASON, now);
    audit.record(
        AuditEntry.byUser(
            actor,
            EVENT,
            "USER_ACCOUNT",
            target.toString(),
            Map.of("active", true),
            Map.of("active", false, "sessionsRevoked", revoked, "reason", reason)));
    return true;
  }

  /**
   * Reactivation (PR-AUTH-05; BR-AUTH-36 to 40; S1-F02 T099). Locks the account {@code FOR UPDATE};
   * an Active account is left alone. No session is created and roles are untouched, so the account
   * signs in again with its own credentials.
   */
  // TRACE: US-S1-F03-004 AC-S1-F03-004-03 BR-AUTH-36 BR-AUTH-37 BR-AUTH-38 BR-AUTH-39 BR-AUTH-40
  @Override
  public boolean reactivate(UUID actor, UUID target) {
    return audited.run(() -> reactivateOnce(actor, target), failure -> Optional.empty());
  }

  private boolean reactivateOnce(UUID actor, UUID target) {
    if (lockActive(target)) {
      return false; // already Active: nothing to do
    }
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE user_account SET is_active = true, deactivated_at = NULL, updated_at = :now,"
            + " updated_by = :actor, version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", target)
            .addValue("actor", actor)
            .addValue("now", java.sql.Timestamp.from(now)));
    audit.record(
        AuditEntry.byUser(
            actor,
            IdentityAuditEvents.ACCOUNT_REACTIVATED,
            "USER_ACCOUNT",
            target.toString(),
            Map.of("active", false),
            Map.of("active", true)));
    return true;
  }

  /** Locks the account row and returns whether it is Active; 404 when there is none. */
  private boolean lockActive(UUID target) {
    return jdbc
        .query(
            "SELECT is_active FROM user_account WHERE id = :id FOR UPDATE",
            Map.of("id", target),
            (rs, i) -> rs.getBoolean(1))
        .stream()
        .findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  private boolean isAdministrator(UUID account) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role WHERE account_id = :id"
                + " AND role_code = 'SYSTEM_ADMINISTRATOR'",
            Map.of("id", account),
            Integer.class);
    return n != null && n > 0;
  }

  private int otherActiveAdministrators(UUID target) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role r JOIN user_account a ON a.id = r.account_id"
                + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND a.is_active AND a.id <> :id",
            Map.of("id", target),
            Integer.class);
    return n == null ? 0 : n;
  }
}
