package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.sql.Array;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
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
                    rs.getString("classification"),
                    rs.getBoolean("must_change_password"),
                    readRoleCodes(rs.getArray("role_codes"))))
        .stream()
        .findFirst();
  }

  private static Set<String> readRoleCodes(Array array) throws SQLException {
    if (array == null) {
      return Set.of();
    }
    try {
      if (array.getArray() instanceof Object[] items) {
        Set<String> codes = new LinkedHashSet<>(items.length);
        for (Object item : items) {
          codes.add(String.valueOf(item));
        }
        return codes;
      }
      return Set.of();
    } finally {
      array.free();
    }
  }

  static OffsetDateTime atUtc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
