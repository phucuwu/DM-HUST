package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.RefreshOwnerRow;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;

/** Read-only adapter for {@code dms_session} and {@code refresh_token}. */
// TRACE: US-S1-F02-003 AC-S1-F02-003-02
@Repository
public class SessionReadRepositoryAdapter implements SessionReadRepository {

  private static final String PEEK_SESSION =
      """
      SELECT a.classification, a.must_change_password,
        ARRAY(SELECT r.role_code FROM account_role r WHERE r.account_id = a.id) AS role_codes
      FROM dms_session s JOIN user_account a ON a.id = s.account_id
      WHERE s.id = :sid AND s.account_id = :account AND s.revoked_at IS NULL
        AND s.last_activity_at > CAST(:now AS timestamptz) - make_interval(secs => :idleSeconds)
        AND a.is_active
      """;

  private final NamedParameterJdbcTemplate jdbc;

  // TRACE: US-S1-F02-003 AC-S1-F02-003-02
  public SessionReadRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** A background request check without extending the session. */
  @Override
  public Optional<SessionAccount> peekSession(UUID sessionId, UUID accountId, Instant now) {
    return SessionQuerySupport.querySession(jdbc, PEEK_SESSION, sessionId, accountId, now);
  }

  /** The session and account a refresh token was issued for. */
  @Override
  public Optional<RefreshOwnerRow> refreshOwner(String tokenHash) {
    return jdbc
        .query(
            "SELECT t.session_id, s.account_id FROM refresh_token t"
                + " JOIN dms_session s ON s.id = t.session_id WHERE t.token_hash = :hash",
            Map.of("hash", tokenHash),
            (rs, i) ->
                new RefreshOwnerRow(
                    rs.getObject("session_id", UUID.class), rs.getObject("account_id", UUID.class)))
        .stream()
        .findFirst();
  }
}
