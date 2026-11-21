package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.LockoutPolicy;

/**
 * The conditional single-statement updates of identity (ERD v1 §11; research B4, B11, SD-03,
 * SD-04). Each method is one SQL statement, so a concurrent request can never interleave between a
 * check and a write, and none of them can undo a revocation: they never clear {@code revoked_at}.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-04 AC-S1-F02-011-05
@Repository
public class IdentityStatements {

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

  private static final String REVOKE_SESSIONS =
      """
      WITH revoked AS (
        UPDATE dms_session SET revoked_at = :now, revocation_reason = :reason
        WHERE account_id = :account AND revoked_at IS NULL AND id <> :keep
        RETURNING id
      ), tokens AS (
        UPDATE refresh_token SET revoked_at = :now
        WHERE session_id IN (SELECT id FROM revoked) AND rotated_at IS NULL AND revoked_at IS NULL
      )
      SELECT count(*) FROM revoked
      """;

  private static final String ROTATE_REFRESH =
      """
      WITH old AS (
        UPDATE refresh_token t SET rotated_at = :now
        FROM dms_session s
        WHERE t.token_hash = :oldHash AND t.rotated_at IS NULL AND t.revoked_at IS NULL
          AND s.id = t.session_id AND s.revoked_at IS NULL
        RETURNING t.session_id
      )
      INSERT INTO refresh_token (id, session_id, token_hash, issued_at)
      SELECT :newId, session_id, :newHash, :now FROM old
      RETURNING session_id
      """;

  /** Never a real session id: lets {@link #revokeSessions} share the "except" statement. */
  private static final UUID NO_SESSION = new UUID(0, 0);

  private final NamedParameterJdbcTemplate jdbc;

  public IdentityStatements(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Records a wrong password for an account that was not locked; returns the new state. */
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

  /** A correct password: the count and any lock are cleared. */
  public void recordSuccessfulSignIn(UUID accountId) {
    jdbc.update(
        "UPDATE user_account SET failed_login_count = 0, locked_until = NULL WHERE id = :id",
        Map.of("id", accountId));
  }

  /** Revokes every live session of the account and their unrotated refresh tokens. */
  public int revokeSessions(UUID accountId, String reason, Instant now) {
    return revokeSessionsExcept(accountId, NO_SESSION, reason, now);
  }

  /** As {@link #revokeSessions}, keeping {@code keepSessionId} (the caller's own session). */
  public int revokeSessionsExcept(UUID accountId, UUID keepSessionId, String reason, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("account", accountId)
            .addValue("keep", keepSessionId)
            .addValue("reason", reason)
            .addValue("now", at(now));
    Integer count = jdbc.queryForObject(REVOKE_SESSIONS, params, Integer.class);
    return count == null ? 0 : count;
  }

  /**
   * Rotates a refresh token: marks the old one rotated and inserts the new one, only if the old one
   * is unrotated, unrevoked and its session is live.
   *
   * @return the session of the rotated token, or empty when the rotation was refused
   */
  public Optional<UUID> rotateRefreshToken(String oldHash, String newHash, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("oldHash", oldHash)
            .addValue("newHash", newHash)
            .addValue("newId", UUID.randomUUID())
            .addValue("now", at(now));
    List<UUID> sessions =
        jdbc.query(ROTATE_REFRESH, params, (rs, i) -> rs.getObject("session_id", UUID.class));
    return sessions.stream().findFirst();
  }

  /** The session a refresh token was ever issued for; used to detect the reuse of an old token. */
  public Optional<UUID> wasIssued(String tokenHash) {
    List<UUID> sessions =
        jdbc.query(
            "SELECT session_id FROM refresh_token WHERE token_hash = :hash",
            Map.of("hash", tokenHash),
            (rs, i) -> rs.getObject("session_id", UUID.class));
    return sessions.stream().findFirst();
  }

  private static OffsetDateTime at(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
