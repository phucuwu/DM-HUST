package vn.edu.hust.dmhust.modules.notification.infrastructure.persistence.adapter;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.PreferenceReadRepository;

/** JDBC adapter for {@link PreferenceReadRepository}. */
@Repository
public class PreferenceReadRepositoryAdapter implements PreferenceReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public PreferenceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F17-003 AC-S2-F17-003-03
  @Override
  public Optional<Boolean> emailsEnabled(UUID accountId) {
    return jdbc
        .queryForList(
            "SELECT emails_enabled FROM business_email_preference WHERE account_id = :account",
            Map.of("account", accountId),
            Boolean.class)
        .stream()
        .findFirst();
  }
}
