package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.PreferenceWriteRepository;

/** JDBC adapter for {@link PreferenceWriteRepository}. */
@Repository
public class PreferenceWriteRepositoryAdapter implements PreferenceWriteRepository {

  private final NamedParameterJdbcOperations jdbc;

  public PreferenceWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-02 AC-S2-F17-003-03
  @Override
  public void upsert(UUID accountId, boolean emailsEnabled, Instant now) {
    jdbc.update(
        "INSERT INTO business_email_preference (account_id, emails_enabled, updated_at, version)"
            + " VALUES (:account, :enabled, :now, 0)"
            + " ON CONFLICT (account_id) DO UPDATE SET emails_enabled = EXCLUDED.emails_enabled,"
            + " updated_at = EXCLUDED.updated_at,"
            + " version = business_email_preference.version + 1",
        new MapSqlParameterSource()
            .addValue("account", accountId)
            .addValue("enabled", emailsEnabled)
            .addValue("now", now.atOffset(ZoneOffset.UTC)));
  }
}
