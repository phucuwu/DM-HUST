package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.StaffTarget;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateAccountEmailException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.StaffAccountWriteRepository;

/** JDBC adapter for staff account creation and role changes (S2-F12 slice S6). */
// TRACE: US-S2-F12-001 AC-S2-F12-001-01 US-S2-F12-002 AC-S2-F12-002-01 AC-S2-F12-002-04
@Repository
public class StaffAccountWriteRepositoryAdapter implements StaffAccountWriteRepository {

  private static final String EMAIL_INDEX = "ux_user_account_login_email";

  private final NamedParameterJdbcOperations jdbc;

  public StaffAccountWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void lockAdministratorRole() {
    jdbc.queryForList(
        "SELECT code FROM role WHERE code = 'SYSTEM_ADMINISTRATOR' FOR UPDATE",
        Map.of(),
        String.class);
  }

  @Override
  public Optional<StaffTarget> lockAccount(UUID accountId) {
    List<Object[]> rows =
        jdbc.query(
            "SELECT classification, is_active FROM user_account WHERE id = :id FOR UPDATE",
            Map.of("id", accountId),
            (rs, i) -> new Object[] {rs.getString("classification"), rs.getBoolean("is_active")});
    if (rows.isEmpty()) {
      return Optional.empty();
    }
    Set<RoleCode> roles = EnumSet.noneOf(RoleCode.class);
    for (String code :
        jdbc.queryForList(
            "SELECT role_code FROM account_role WHERE account_id = :id",
            Map.of("id", accountId),
            String.class)) {
      roles.add(RoleCode.valueOf(code));
    }
    return Optional.of(
        new StaffTarget(
            Classification.valueOf((String) rows.get(0)[0]), (Boolean) rows.get(0)[1], roles));
  }

  @Override
  public int otherActiveAdministrators(UUID accountId) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role r JOIN user_account a ON a.id = r.account_id"
                + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND a.is_active AND a.id <> :id",
            Map.of("id", accountId),
            Integer.class);
    return n == null ? 0 : n;
  }

  @Override
  public void createStaff(
      UUID accountId,
      String email,
      String fullName,
      String passwordHash,
      Instant temporaryExpiresAt,
      Set<RoleCode> roles,
      UUID actor,
      Instant now) {
    try {
      jdbc.update(
          "INSERT INTO user_account (id, login_email, classification, full_name, password_hash,"
              + " must_change_password, temporary_password_expires_at, password_changed_at,"
              + " created_at, created_by, updated_at, updated_by, version)"
              + " VALUES (:id, :email, 'STAFF', :fullName, :hash, true, :expires, :now,"
              + " :now, :actor, :now, :actor, 0)",
          new MapSqlParameterSource()
              .addValue("id", accountId)
              .addValue("email", email)
              .addValue("fullName", fullName)
              .addValue("hash", passwordHash)
              .addValue("expires", temporaryExpiresAt.atOffset(ZoneOffset.UTC))
              .addValue("actor", actor)
              .addValue("now", now.atOffset(ZoneOffset.UTC)));
    } catch (DataIntegrityViolationException e) {
      if (violatesEmailIndex(e)) {
        throw new DuplicateAccountEmailException(e);
      }
      throw e;
    }
    applyRoles(accountId, roles, actor, now);
  }

  @Override
  public void applyRoles(UUID accountId, Set<RoleCode> roles, UUID actor, Instant now) {
    List<String> codes = roles.stream().map(Enum::name).toList();
    jdbc.update(
        "DELETE FROM account_role WHERE account_id = :id AND role_code NOT IN (:codes)",
        new MapSqlParameterSource().addValue("id", accountId).addValue("codes", codes));
    for (String code : codes) {
      jdbc.update(
          "INSERT INTO account_role (account_id, role_code, classification, assigned_at,"
              + " assigned_by) VALUES (:id, :code, 'STAFF', :now, :actor)"
              + " ON CONFLICT DO NOTHING",
          new MapSqlParameterSource()
              .addValue("id", accountId)
              .addValue("code", code)
              .addValue("now", now.atOffset(ZoneOffset.UTC))
              .addValue("actor", actor));
    }
  }

  private static boolean violatesEmailIndex(Throwable failure) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      if (t.getMessage() != null && t.getMessage().contains("\"" + EMAIL_INDEX + "\"")) {
        return true;
      }
    }
    return false;
  }
}
