package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;
import vn.edu.hust.dmhust.modules.identity.domain.SignInAccount;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountNotFoundException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountWriteRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.jpa.AccountRoleJpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.jpa.UserAccountJpaRepository;

/**
 * Write adapter for {@code user_account} and {@code account_role}, combining JPA writes with atomic
 * conditional updates for lockout, password changes, email correction and deactivation.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-04 AC-S1-F02-011-05
@Repository
public class AccountWriteRepositoryAdapter implements AccountWriteRepository {

  private static final String EMAIL_INDEX = "ux_user_account_login_email";

  /**
   * Research B4, corrected 2026-11-21: the first failure after an expired lock starts a new count
   * and clears the expired lock; the lock is anchored at the first crossing of five.
   */
  private static final String RECORD_FAILURE =
      """
      UPDATE user_account SET
        failed_login_count = CASE WHEN locked_until IS NOT NULL AND locked_until <= :now THEN 1
                                  ELSE failed_login_count + 1 END,
        locked_until = CASE
          WHEN (CASE WHEN locked_until IS NOT NULL AND locked_until <= :now THEN 1
                     ELSE failed_login_count + 1 END) >= :max
               AND (locked_until IS NULL OR locked_until <= :now)
            THEN CAST(:now AS timestamptz) + make_interval(secs => :lockSeconds)
          WHEN locked_until IS NOT NULL AND locked_until <= :now THEN NULL
          ELSE locked_until END
      WHERE id = :id
      RETURNING failed_login_count, locked_until
      """;

  private final UserAccountJpaRepository accounts;
  private final AccountRoleJpaRepository roles;
  private final NamedParameterJdbcTemplate jdbc;

  // TRACE: US-S1-F02-011 AC-S1-F02-011-04 AC-S1-F02-011-05
  public AccountWriteRepositoryAdapter(
      UserAccountJpaRepository accounts,
      AccountRoleJpaRepository roles,
      NamedParameterJdbcTemplate jdbc) {
    this.accounts = accounts;
    this.roles = roles;
    this.jdbc = jdbc;
  }

  @Override
  public UserAccount register(UserAccount account) {
    try {
      return accounts.saveAndFlush(UserAccountEntity.fromDomain(account)).toDomain();
    } catch (DataIntegrityViolationException e) {
      for (Throwable t = e; t != null; t = t.getCause()) {
        if (t instanceof ConstraintViolationException v
            && EMAIL_INDEX.equalsIgnoreCase(v.getConstraintName())) {
          throw new DuplicateAccountEmailException(e);
        }
      }
      throw e;
    }
  }

  @Override
  public UserAccount saveAndFlush(UserAccount account) {
    return accounts.saveAndFlush(UserAccountEntity.fromDomain(account)).toDomain();
  }

  @Override
  public AccountRole saveRole(AccountRole role) {
    return roles.save(AccountRoleEntity.fromDomain(role)).toDomain();
  }

  @Override
  public AccountRole saveRoleAndFlush(AccountRole role) {
    return roles.saveAndFlush(AccountRoleEntity.fromDomain(role)).toDomain();
  }

  @Override
  public String correctEmail(UUID actor, UUID target, String trimmed, Instant now) {
    String previous =
        jdbc
            .query(
                "SELECT login_email FROM user_account WHERE id = :id FOR UPDATE",
                Map.of("id", target),
                (rs, i) -> rs.getString(1))
            .stream()
            .findFirst()
            .orElseThrow(AccountNotFoundException::new);
    if (previous.equals(trimmed)) {
      return previous;
    }
    try {
      jdbc.update(
          "UPDATE user_account SET login_email = :email, updated_at = :now, updated_by = :actor,"
              + " version = version + 1 WHERE id = :id",
          new MapSqlParameterSource()
              .addValue("id", target)
              .addValue("actor", actor)
              .addValue("email", trimmed)
              .addValue("now", Timestamp.from(now)));
    } catch (DataIntegrityViolationException e) {
      if (violatesEmailIndex(e)) {
        throw new DuplicateAccountEmailException(e);
      }
      throw e;
    }
    return previous;
  }

  @Override
  public void lockAdministratorRole() {
    jdbc.queryForList(
        "SELECT code FROM role WHERE code = 'SYSTEM_ADMINISTRATOR' FOR UPDATE",
        Map.of(),
        String.class);
  }

  @Override
  public boolean lockActive(UUID target) {
    return jdbc
        .query(
            "SELECT is_active FROM user_account WHERE id = :id FOR UPDATE",
            Map.of("id", target),
            (rs, i) -> rs.getBoolean(1))
        .stream()
        .findFirst()
        .orElseThrow(AccountNotFoundException::new);
  }

  @Override
  public boolean isAdministrator(UUID account) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role WHERE account_id = :id"
                + " AND role_code = 'SYSTEM_ADMINISTRATOR'",
            Map.of("id", account),
            Integer.class);
    return n != null && n > 0;
  }

  @Override
  public int otherActiveAdministrators(UUID target) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role r JOIN user_account a ON a.id = r.account_id"
                + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND a.is_active AND a.id <> :id",
            Map.of("id", target),
            Integer.class);
    return n == null ? 0 : n;
  }

  @Override
  public void deactivate(UUID actor, UUID target, Instant now) {
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = :now, updated_at = :now,"
            + " updated_by = :actor, version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", target)
            .addValue("actor", actor)
            .addValue("now", Timestamp.from(now)));
  }

  @Override
  public void reactivate(UUID actor, UUID target, Instant now) {
    jdbc.update(
        "UPDATE user_account SET is_active = true, deactivated_at = NULL, updated_at = :now,"
            + " updated_by = :actor, version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", target)
            .addValue("actor", actor)
            .addValue("now", Timestamp.from(now)));
  }

  // TRACE: US-S1-F02-011 AC-S1-F02-011-05
  @Override
  public LockoutPolicy.State recordFailedSignIn(UUID accountId, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("now", at(now))
            .addValue("max", LockoutPolicy.MAX_FAILURES)
            .addValue("lockSeconds", LockoutPolicy.LOCK_DURATION.toSeconds());
    return jdbc.queryForObject(
        RECORD_FAILURE,
        params,
        (rs, i) -> {
          Timestamp locked = rs.getTimestamp("locked_until");
          return new LockoutPolicy.State(
              rs.getInt("failed_login_count"), locked == null ? null : locked.toInstant());
        });
  }

  @Override
  public void recordSuccessfulSignIn(UUID accountId) {
    jdbc.update(
        "UPDATE user_account SET failed_login_count = 0, locked_until = NULL WHERE id = :id"
            + " AND (failed_login_count <> 0 OR locked_until IS NOT NULL)",
        Map.of("id", accountId));
  }

  @Override
  public Optional<SignInAccount> lockForSignIn(UUID accountId) {
    List<Object[]> rows =
        jdbc.query(
            "SELECT is_active, locked_until, password_hash, temporary_password_expires_at"
                + " FROM user_account WHERE id = :id FOR SHARE",
            Map.of("id", accountId),
            (rs, i) ->
                new Object[] {
                  rs.getBoolean("is_active"),
                  rs.getTimestamp("locked_until"),
                  rs.getString("password_hash"),
                  rs.getTimestamp("temporary_password_expires_at")
                });
    if (rows.isEmpty()) {
      return Optional.empty();
    }
    Integer roleCount =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role WHERE account_id = :id",
            Map.of("id", accountId),
            Integer.class);
    Timestamp locked = (Timestamp) rows.get(0)[1];
    Timestamp expires = (Timestamp) rows.get(0)[3];
    return Optional.of(
        new SignInAccount(
            (Boolean) rows.get(0)[0],
            locked == null ? null : locked.toInstant(),
            roleCount == null ? 0 : roleCount,
            (String) rows.get(0)[2],
            expires == null ? null : expires.toInstant()));
  }

  @Override
  public Optional<String> lockPasswordHash(UUID accountId) {
    return jdbc
        .query(
            "SELECT password_hash FROM user_account WHERE id = :id FOR UPDATE",
            Map.of("id", accountId),
            (rs, i) -> rs.getString(1))
        .stream()
        .findFirst();
  }

  @Override
  // TRACE: US-S2-F12-001 AC-S2-F12-001-04
  public void setPassword(
      UUID accountId,
      String passwordHash,
      boolean mustChange,
      UUID actor,
      Instant now,
      Instant temporaryExpiresAt) {
    jdbc.update(
        "UPDATE user_account SET password_hash = :hash, must_change_password = :mustChange,"
            + " temporary_password_expires_at = :expires,"
            + " password_changed_at = :now, updated_at = :now, updated_by = :actor,"
            + " version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("hash", passwordHash)
            .addValue("mustChange", mustChange)
            .addValue("expires", temporaryExpiresAt == null ? null : at(temporaryExpiresAt))
            .addValue("actor", actor)
            .addValue("now", at(now)));
  }

  @Override
  public Optional<Instant> temporaryPasswordExpiresAt(UUID accountId) {
    return jdbc
        .query(
            "SELECT temporary_password_expires_at FROM user_account WHERE id = :id",
            Map.of("id", accountId),
            (rs, i) -> rs.getTimestamp(1))
        .stream()
        .filter(java.util.Objects::nonNull)
        .map(Timestamp::toInstant)
        .findFirst();
  }

  private static boolean violatesEmailIndex(Throwable failure) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      if (t.getMessage() != null && t.getMessage().contains("\"" + EMAIL_INDEX + "\"")) {
        return true;
      }
    }
    return false;
  }

  private static OffsetDateTime at(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
