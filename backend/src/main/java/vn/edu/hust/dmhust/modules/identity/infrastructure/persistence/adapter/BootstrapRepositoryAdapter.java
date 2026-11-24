package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.BootstrapRepository;

@Repository
public class BootstrapRepositoryAdapter implements BootstrapRepository {
  private final NamedParameterJdbcTemplate jdbc;

  public BootstrapRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public void complete(String key, UUID id, Instant now) {
    jdbc.update(
        "INSERT INTO system_bootstrap (bootstrap_key, account_id, completed_at)"
            + " VALUES (:key, :id, :now)",
        Map.of("key", key, "id", id, "now", java.sql.Timestamp.from(now)));
  }

  public boolean completed(String key) {
    Integer n =
        jdbc.queryForObject(
            "SELECT count(*) FROM system_bootstrap WHERE bootstrap_key = :key",
            Map.of("key", key),
            Integer.class);
    return n != null && n > 0;
  }
}
