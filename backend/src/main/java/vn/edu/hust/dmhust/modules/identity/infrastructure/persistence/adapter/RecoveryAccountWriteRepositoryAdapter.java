package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.RecoveryAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.RecoveryAccountWriteRepository;

/** JDBC adapter for the recovery flows' account writes (S2-F12 slice S5). */
// TRACE: US-S2-F12-005 AC-S2-F12-005-03 AC-S2-F12-004-02
@Repository
public class RecoveryAccountWriteRepositoryAdapter implements RecoveryAccountWriteRepository {

  private final NamedParameterJdbcOperations jdbc;

  public RecoveryAccountWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<RecoveryAccount> lockForRecovery(UUID accountId) {
    return jdbc
        .query(
            "SELECT is_active, must_change_password, login_email FROM user_account"
                + " WHERE id = :id FOR UPDATE",
            Map.of("id", accountId),
            (rs, i) ->
                new RecoveryAccount(
                    rs.getBoolean("is_active"),
                    rs.getBoolean("must_change_password"),
                    rs.getString("login_email")))
        .stream()
        .findFirst();
  }

  @Override
  public void applyPassword(
      UUID accountId, String hash, boolean mustChange, Instant now, Instant temporaryExpiresAt) {
    jdbc.update(
        "UPDATE user_account SET password_hash = :hash, must_change_password = :mustChange,"
            + " temporary_password_expires_at = :expires,"
            + " password_changed_at = :now, updated_at = :now, updated_by = :id,"
            + " version = version + 1 WHERE id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("hash", hash)
            .addValue("mustChange", mustChange)
            .addValue(
                "expires",
                temporaryExpiresAt == null ? null : temporaryExpiresAt.atOffset(ZoneOffset.UTC))
            .addValue("now", now.atOffset(ZoneOffset.UTC)));
  }
}
