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
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;
import vn.edu.hust.dmhust.modules.identity.domain.SessionRules;
import vn.edu.hust.dmhust.modules.identity.domain.repository.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountSecurityRepository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;

/**
 * The conditional single-statement updates of identity (ERD v1 §11; research B4, B11, SD-03,
 * SD-04). Each method is one SQL statement, so a concurrent request can never interleave between a
 * check and a write, and none of them can undo a revocation: they never clear {@code revoked_at}.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-04 AC-S1-F02-011-05
// TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-02 AC-S1-F02-003-09
@Repository
public class IdentityStatements
    implements AccountSecurityRepository, SessionReadRepository, SessionWriteRepository {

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

  /**
   * SD-03: rotates only an unrotated, unrevoked token whose session is live, not idle and of an
   * Active account, all in one statement.
   */
  private static final String ROTATE_REFRESH =
      """
      WITH old AS (
        UPDATE refresh_token t SET rotated_at = :now
        FROM dms_session s JOIN user_account a ON a.id = s.account_id
        WHERE t.token_hash = :oldHash AND t.rotated_at IS NULL AND t.revoked_at IS NULL
          AND s.id = t.session_id AND s.revoked_at IS NULL
          AND s.last_activity_at > CAST(:now AS timestamptz) - make_interval(secs => :idleSeconds)
          AND a.is_active
        RETURNING t.session_id
      )
      INSERT INTO refresh_token (id, session_id, token_hash, issued_at)
      SELECT :newId, session_id, :newHash, :now FROM old
      RETURNING session_id
      """;

  /**
   * Research SD-04: one statement checks and touches at once, so an expired or revoked session can
   * never be revived by a request that read it just before; it never writes {@code revoked_at}.
   */
  private static final String TOUCH_SESSION =
      """
      UPDATE dms_session s SET last_activity_at = :now
      FROM user_account a
      WHERE s.id = :sid AND s.account_id = :account AND s.revoked_at IS NULL
        AND s.last_activity_at > CAST(:now AS timestamptz) - make_interval(secs => :idleSeconds)
        AND a.id = s.account_id AND a.is_active
      RETURNING a.classification, a.must_change_password
      """;

  /** The same predicate as {@link #TOUCH_SESSION}, without the update (background requests). */
  private static final String PEEK_SESSION =
      """
      SELECT a.classification, a.must_change_password
      FROM dms_session s JOIN user_account a ON a.id = s.account_id
      WHERE s.id = :sid AND s.account_id = :account AND s.revoked_at IS NULL
        AND s.last_activity_at > CAST(:now AS timestamptz) - make_interval(secs => :idleSeconds)
        AND a.is_active
      """;

  /** What the per-request check learns about the session's account. */

  /** Never a real session id: lets {@link #revokeSessions} share the "except" statement. */
  private static final UUID NO_SESSION = new UUID(0, 0);

  private final NamedParameterJdbcTemplate jdbc;

  // TRACE: US-S1-F02-011 AC-S1-F02-011-04 AC-S1-F02-011-05
  // TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-02 AC-S1-F02-003-09
  public IdentityStatements(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** An ordinary request: checks the session and records the activity, in one statement. */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-03 AC-S1-F02-003-06 AC-S1-F02-003-12
  public Optional<SessionAccount> touchSession(UUID sessionId, UUID accountId, Instant now) {
    return session(TOUCH_SESSION, sessionId, accountId, now);
  }

  /** A background request: the same check, without extending the session. */
  public Optional<SessionAccount> peekSession(UUID sessionId, UUID accountId, Instant now) {
    return session(PEEK_SESSION, sessionId, accountId, now);
  }

  private Optional<SessionAccount> session(
      String sql, UUID sessionId, UUID accountId, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("sid", sessionId)
            .addValue("account", accountId)
            .addValue("now", at(now))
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

  /** Records a wrong password for an account that was not locked; returns the new state. */
  // TRACE: US-S1-F02-011 AC-S1-F02-011-05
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
            .addValue("now", at(now))
            .addValue("idleSeconds", SessionRules.IDLE_TIMEOUT.toSeconds());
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

  /** One session and its unrotated refresh tokens (logout, refresh reuse). */
  private static final String REVOKE_SESSION =
      """
      WITH revoked AS (
        UPDATE dms_session SET revoked_at = :now, revocation_reason = :reason
        WHERE id = :sid AND revoked_at IS NULL
        RETURNING id
      ), tokens AS (
        UPDATE refresh_token SET revoked_at = :now
        WHERE session_id IN (SELECT id FROM revoked) AND rotated_at IS NULL AND revoked_at IS NULL
      )
      SELECT count(*) FROM revoked
      """;

  /**
   * Revokes one session, if it is not revoked yet, with its unrotated refresh tokens.
   *
   * @return 1 when this call revoked it, 0 when it was already revoked or does not exist
   */
  public int revokeSession(UUID sessionId, String reason, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("sid", sessionId)
            .addValue("reason", reason)
            .addValue("now", at(now));
    Integer count = jdbc.queryForObject(REVOKE_SESSION, params, Integer.class);
    return count == null ? 0 : count;
  }

  /** The session and account a refresh token was issued for. */
  public Optional<RefreshOwner> refreshOwner(String tokenHash) {
    return jdbc
        .query(
            "SELECT t.session_id, s.account_id FROM refresh_token t"
                + " JOIN dms_session s ON s.id = t.session_id WHERE t.token_hash = :hash",
            Map.of("hash", tokenHash),
            (rs, i) ->
                new RefreshOwner(
                    rs.getObject("session_id", UUID.class), rs.getObject("account_id", UUID.class)))
        .stream()
        .findFirst();
  }

  /** What a sign-in re-reads under a share lock before it opens a session. */

  /**
   * Re-reads the account {@code FOR SHARE} inside the sign-in transaction (FND-37): a concurrent
   * deactivation either committed first, and is seen here, or waits for this transaction and then
   * revokes the session it opened.
   */
  public Optional<SignInAccount> lockForSignIn(UUID accountId) {
    List<Object[]> rows =
        jdbc.query(
            "SELECT is_active, locked_until, password_hash FROM user_account"
                + " WHERE id = :id FOR SHARE",
            Map.of("id", accountId),
            (rs, i) ->
                new Object[] {
                  rs.getBoolean("is_active"),
                  rs.getTimestamp("locked_until"),
                  rs.getString("password_hash")
                });
    if (rows.isEmpty()) {
      return Optional.empty();
    }
    Integer roles =
        jdbc.queryForObject(
            "SELECT count(*) FROM account_role WHERE account_id = :id",
            Map.of("id", accountId),
            Integer.class);
    Timestamp locked = (Timestamp) rows.get(0)[1];
    return Optional.of(
        new SignInAccount(
            (Boolean) rows.get(0)[0],
            locked == null ? null : locked.toInstant(),
            roles == null ? 0 : roles,
            (String) rows.get(0)[2]));
  }

  /** The stored password hash, locked {@code FOR UPDATE} until the end of the transaction. */
  public Optional<String> lockPasswordHash(UUID accountId) {
    return jdbc
        .query(
            "SELECT password_hash FROM user_account WHERE id = :id FOR UPDATE",
            Map.of("id", accountId),
            (rs, i) -> rs.getString(1))
        .stream()
        .findFirst();
  }

  /**
   * Replaces the password (B11, BQ-27c): new hash, {@code password_changed_at}, the forced-change
   * flag, and a new {@code version} for optimistic readers.
   */
  public void setPassword(
      UUID accountId, String passwordHash, boolean mustChange, UUID actor, Instant now) {
    jdbc.update(
        "UPDATE user_account SET password_hash = :hash, must_change_password = :mustChange,"
            + " password_changed_at = :now, updated_at = :now, updated_by = :actor,"
            + " version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("hash", passwordHash)
            .addValue("mustChange", mustChange)
            .addValue("actor", actor)
            .addValue("now", at(now)));
  }

  /** Inserts a new session and its first refresh token, in one statement. */
  public void openSession(UUID sessionId, UUID accountId, String refreshHash, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("sid", sessionId)
            .addValue("account", accountId)
            .addValue("rid", UUID.randomUUID())
            .addValue("hash", refreshHash)
            .addValue("now", at(now));
    jdbc.update(
        """
        WITH s AS (
          INSERT INTO dms_session (id, account_id, created_at, last_activity_at)
          VALUES (:sid, :account, :now, :now)
          RETURNING id
        )
        INSERT INTO refresh_token (id, session_id, token_hash, issued_at)
        SELECT :rid, id, :hash, :now FROM s
        """,
        params);
  }

  private static OffsetDateTime at(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
