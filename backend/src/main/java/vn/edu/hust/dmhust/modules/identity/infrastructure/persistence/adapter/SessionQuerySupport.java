package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;
import vn.edu.hust.dmhust.modules.identity.domain.SessionRules;

/** Shared SQL helpers for session read and write repository adapters. */
final class SessionQuerySupport {

  private SessionQuerySupport() {}

  static Optional<SessionAccount> querySession(
      NamedParameterJdbcTemplate jdbc, String sql, UUID sessionId, UUID accountId, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("sid", sessionId)
            .addValue("account", accountId)
            .addValue("now", atUtc(now))
            .addValue("idleSeconds", SessionRules.IDLE_TIMEOUT.toSeconds());
    return jdbc
        .query(
            sql,
            params,
            (rs, i) ->
                new SessionAccount(
                    rs.getString("classification"), rs.getBoolean("must_change_password")))
        .stream()
        .findFirst();
  }

  static OffsetDateTime atUtc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
