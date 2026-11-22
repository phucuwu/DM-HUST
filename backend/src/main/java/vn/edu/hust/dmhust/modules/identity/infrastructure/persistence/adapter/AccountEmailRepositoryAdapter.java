package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityNotFoundException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountEmailRepository;

@Repository
public class AccountEmailRepositoryAdapter implements AccountEmailRepository {
  private static final String EMAIL_INDEX = "ux_user_account_login_email";
  private final NamedParameterJdbcTemplate jdbc;

  public AccountEmailRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public String correctEmail(UUID actor, UUID target, String trimmed, Instant now) {
    String previous =
        jdbc
            .query(
                "SELECT login_email FROM user_account WHERE id = :id FOR UPDATE",
                Map.of("id", target),
                (rs, i) -> rs.getString(1))
            .stream()
            .findFirst()
            .orElseThrow(() -> new IdentityNotFoundException());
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
              .addValue("now", java.sql.Timestamp.from(now)));
    } catch (DataIntegrityViolationException e) {
      if (violatesEmailIndex(e)) {
        throw new IdentityException(IdentityErrorCode.EMAIL_ALREADY_USED);
      }
      throw e;
    }
    return previous;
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
