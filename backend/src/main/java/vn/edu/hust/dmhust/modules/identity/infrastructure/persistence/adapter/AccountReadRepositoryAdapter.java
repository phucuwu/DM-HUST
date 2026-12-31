package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.sql.Array;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountContactRow;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountStatusRow;
import vn.edu.hust.dmhust.modules.identity.application.port.read.AccountSummaryRow;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.jpa.AccountRoleJpaRepository;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.jpa.UserAccountJpaRepository;

/** Read-only adapter for {@code user_account} and {@code account_role}. */
@Repository
public class AccountReadRepositoryAdapter implements AccountReadRepository {

  private static final RowMapper<AccountStatusRow> STATUS_ROW =
      (rs, i) ->
          new AccountStatusRow(
              rs.getObject("id", UUID.class),
              Classification.valueOf(rs.getString("classification")),
              rs.getBoolean("is_active"));

  private final UserAccountJpaRepository accounts;
  private final AccountRoleJpaRepository roles;
  private final NamedParameterJdbcOperations jdbc;

  public AccountReadRepositoryAdapter(
      UserAccountJpaRepository accounts,
      AccountRoleJpaRepository roles,
      NamedParameterJdbcOperations jdbc) {
    this.accounts = accounts;
    this.roles = roles;
    this.jdbc = jdbc;
  }

  @Override
  public Optional<UserAccount> findById(UUID id) {
    return accounts.findById(id).map(UserAccountEntity::toDomain);
  }

  @Override
  public Optional<AccountSummaryRow> findSummaryById(UUID id) {
    return jdbc
        .query(
            """
            SELECT a.id, a.login_email, a.classification, a.full_name, a.must_change_password,
              ARRAY(SELECT r.role_code FROM account_role r WHERE r.account_id = a.id
                    ORDER BY r.role_code) AS role_codes
            FROM user_account a
            WHERE a.id = :id
            """,
            Map.of("id", id),
            (rs, i) ->
                new AccountSummaryRow(
                    rs.getObject("id", UUID.class),
                    rs.getString("login_email"),
                    Classification.valueOf(rs.getString("classification")),
                    rs.getString("full_name"),
                    rs.getBoolean("must_change_password"),
                    readRoleCodes(rs.getArray("role_codes"))))
        .stream()
        .findFirst();
  }

  @Override
  public Optional<AccountContactRow> findContactById(UUID id) {
    return jdbc
        .query(
            "SELECT login_email, full_name FROM user_account WHERE id = :id",
            Map.of("id", id),
            (rs, i) ->
                new AccountContactRow(rs.getString("login_email"), rs.getString("full_name")))
        .stream()
        .findFirst();
  }

  @Override
  public Optional<String> findPasswordHashById(UUID id) {
    return jdbc
        .query(
            "SELECT password_hash FROM user_account WHERE id = :id",
            Map.of("id", id),
            (rs, i) -> rs.getString("password_hash"))
        .stream()
        .findFirst();
  }

  private static List<String> readRoleCodes(Array array) throws SQLException {
    if (array == null) {
      return List.of();
    }
    try {
      if (array.getArray() instanceof Object[] items) {
        List<String> codes = new ArrayList<>(items.length);
        for (Object item : items) {
          codes.add(String.valueOf(item));
        }
        return codes;
      }
      return List.of();
    } finally {
      array.free();
    }
  }

  @Override
  public Optional<UserAccount> findByLoginEmail(String email) {
    return accounts.findByLoginEmail(email).map(UserAccountEntity::toDomain);
  }

  @Override
  public List<UserAccount> findAllById(Iterable<UUID> ids) {
    return accounts.findAllById(ids).stream().map(UserAccountEntity::toDomain).toList();
  }

  @Override
  public List<AccountRole> findRolesByAccountId(UUID accountId) {
    return roles.findByAccountId(accountId).stream().map(AccountRoleEntity::toDomain).toList();
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  public Optional<AccountStatusRow> statusForShare(UUID accountId) {
    return jdbc
        .query(
            "SELECT id, classification, is_active FROM user_account WHERE id = :id FOR SHARE",
            Map.of("id", accountId),
            STATUS_ROW)
        .stream()
        .findFirst();
  }

  /**
   * PostgreSQL sorts before it applies the locking clause, so the rows are locked in {@code uuid}
   * order. Java's {@code UUID.compareTo} orders some ids differently, so the order is never built
   * in Java.
   */
  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  public List<AccountStatusRow> statusesForShare(Collection<UUID> accountIds) {
    if (accountIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT id, classification, is_active FROM user_account"
            + " WHERE id IN (:ids) ORDER BY id FOR SHARE",
        Map.of("ids", accountIds),
        STATUS_ROW);
  }
}
