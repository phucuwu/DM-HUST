package vn.edu.hust.dmhust.modules.identity.application;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.hust.dmhust.modules.identity.api.AccountAdministration;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityException;
import vn.edu.hust.dmhust.platform.web.ApiError;

/**
 * A System Administrator's correction of a sign-in email (S1-F02 T099; S1-F03 AC-S1-F03-002-06,
 * 002-07, 002-11). It runs in the caller's transaction, which also holds the rest of the
 * correction, so a later failure there rolls the email back too. The unique index on {@code
 * lower(login_email)} decides between two concurrent corrections to the same email: the second
 * statement waits for the first transaction and then fails, which becomes {@code
 * EMAIL_ALREADY_USED}. Password and sessions are not touched (approved D-1c).
 */
// TRACE: US-S1-F03-002 AC-S1-F03-002-06 AC-S1-F03-002-07 AC-S1-F03-002-11 BR-AUTH-143 BR-AUTH-144
// TRACE: BR-AUTH-146
@Service
public class AccountEmailCorrection implements AccountAdministration {

  static final String EMAIL_INDEX = "ux_user_account_login_email";

  private final NamedParameterJdbcTemplate jdbc;
  private final Clock clock;

  public AccountEmailCorrection(NamedParameterJdbcTemplate jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  // TRACE: US-S1-F03-002 AC-S1-F03-002-06 AC-S1-F03-002-07 AC-S1-F03-002-11 BR-AUTH-143 BR-AUTH-144
  // TRACE: BR-AUTH-146
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public String correctEmail(UUID actor, UUID target, String email) {
    String trimmed = LoginEmail.trimmed(email);
    if (!LoginEmail.isWellFormed(trimmed)) {
      throw IdentityException.validation(
          List.of(new ApiError.FieldError("email", "INVALID_FORMAT", "Is not a valid email.")));
    }
    String previous =
        jdbc
            .query(
                "SELECT login_email FROM user_account WHERE id = :id FOR UPDATE",
                Map.of("id", target),
                (rs, i) -> rs.getString(1))
            .stream()
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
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
              .addValue("now", java.sql.Timestamp.from(clock.instant())));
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
