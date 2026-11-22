package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityNotFoundException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountLifecycleRepository;

@Repository
public class AccountLifecycleRepositoryAdapter implements AccountLifecycleRepository {
  private final NamedParameterJdbcTemplate jdbc;

  public AccountLifecycleRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public void lockAdministratorRole() {
    jdbc.queryForList(
        "SELECT code FROM role WHERE code = 'SYSTEM_ADMINISTRATOR' FOR UPDATE",
        Map.of(),
        String.class);
  }

  public void deactivate(UUID actor, UUID target, Instant now) {
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = :now, updated_at = :now,"
            + " updated_by = :actor, version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", target)
            .addValue("actor", actor)
            .addValue("now", java.sql.Timestamp.from(now)));
  }

  public void reactivate(UUID actor, UUID target, Instant now) {
    jdbc.update(
        "UPDATE user_account SET is_active = true, deactivated_at = NULL, updated_at = :now,"
            + " updated_by = :actor, version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", target)
            .addValue("actor", actor)
            .addValue("now", java.sql.Timestamp.from(now)));
  }

  /** Locks the account row and returns whether it is Active; 404 when there is none. */
  public boolean lockActive(UUID target) {
    return jdbc
        .query(
            "SELECT is_active FROM user_account WHERE id = :id FOR UPDATE",
            Map.of("id", target),
            (rs, i) -> rs.getBoolean(1))
        .stream()
        .findFirst()
        .orElseThrow(() -> new IdentityNotFoundException());
  }

  public boolean isAdministrator(UUID account) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role WHERE account_id = :id"
                + " AND role_code = 'SYSTEM_ADMINISTRATOR'",
            Map.of("id", account),
            Integer.class);
    return n != null && n > 0;
  }

  public int otherActiveAdministrators(UUID target) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role r JOIN user_account a ON a.id = r.account_id"
                + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND a.is_active AND a.id <> :id",
            Map.of("id", target),
            Integer.class);
    return n == null ? 0 : n;
  }
}
