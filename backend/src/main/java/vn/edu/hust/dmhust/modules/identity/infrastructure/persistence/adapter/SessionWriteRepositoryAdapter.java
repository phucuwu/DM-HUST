package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;
import vn.edu.hust.dmhust.modules.identity.domain.SessionRules;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;

/**
 * Atomic single-statement write adapter for {@code dms_session} and {@code refresh_token} (ERD v1
 * §11; research SD-03, SD-04, B11).
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-09
@Repository
public class SessionWriteRepositoryAdapter implements SessionWriteRepository {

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
      RETURNING a.classification, a.must_change_password,
        ARRAY(SELECT r.role_code FROM account_role r WHERE r.account_id = a.id) AS role_codes
      """;

  /** Never a real session id: lets {@link #revokeSessions} share the "except" statement. */
  private static final UUID NO_SESSION = new UUID(0, 0);

  private final NamedParameterJdbcTemplate jdbc;

  // TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-09
  public SessionWriteRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** An ordinary request: checks the session and records the activity, in one statement. */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-03 AC-S1-F02-003-06 AC-S1-F02-003-12
  @Override
  public Optional<SessionAccount> touchSession(UUID sessionId, UUID accountId, Instant now) {
    return SessionQuerySupport.querySession(jdbc, TOUCH_SESSION, sessionId, accountId, now);
  }

  /** Revokes every live session of the account and their unrotated refresh tokens. */
  @Override
  public int revokeSessions(UUID accountId, String reason, Instant now) {
    return revokeSessionsExcept(accountId, NO_SESSION, reason, now);
  }

  /** As {@link #revokeSessions}, keeping {@code keepSessionId} (the caller's own session). */
  @Override
  public int revokeSessionsExcept(UUID accountId, UUID keepSessionId, String reason, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("account", accountId)
            .addValue("keep", keepSessionId)
            .addValue("reason", reason)
            .addValue("now", SessionQuerySupport.atUtc(now));
    Integer count = jdbc.queryForObject(REVOKE_SESSIONS, params, Integer.class);
    return count == null ? 0 : count;
  }

  /**
   * Revokes one session, if it is not revoked yet, with its unrotated refresh tokens.
   *
   * @return 1 when this call revoked it, 0 when it was already revoked or does not exist
   */
  @Override
  public int revokeSession(UUID sessionId, String reason, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("sid", sessionId)
            .addValue("reason", reason)
            .addValue("now", SessionQuerySupport.atUtc(now));
    Integer count = jdbc.queryForObject(REVOKE_SESSION, params, Integer.class);
    return count == null ? 0 : count;
  }

  /**
   * Rotates a refresh token: marks the old one rotated and inserts the new one, only if the old one
   * is unrotated, unrevoked and its session is live.
   */
  @Override
  public Optional<UUID> rotateRefreshToken(String oldHash, String newHash, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("oldHash", oldHash)
            .addValue("newHash", newHash)
            .addValue("newId", UUID.randomUUID())
            .addValue("now", SessionQuerySupport.atUtc(now))
            .addValue("idleSeconds", SessionRules.IDLE_TIMEOUT.toSeconds());
    List<UUID> sessions =
        jdbc.query(ROTATE_REFRESH, params, (rs, i) -> rs.getObject("session_id", UUID.class));
    return sessions.stream().findFirst();
  }

  /** Inserts a new session and its first refresh token, in one statement. */
  @Override
  public void openSession(UUID sessionId, UUID accountId, String refreshHash, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("sid", sessionId)
            .addValue("account", accountId)
            .addValue("rid", UUID.randomUUID())
            .addValue("hash", refreshHash)
            .addValue("now", SessionQuerySupport.atUtc(now));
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
}
