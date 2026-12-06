package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.GoogleLinkReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.GoogleLinkRow;

/** JDBC adapter for the account's Google link status (S2-F12 slice S10). */
// TRACE: US-S2-F12-006 AC-S2-F12-006-01
@Repository
public class GoogleLinkReadRepositoryAdapter implements GoogleLinkReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public GoogleLinkReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<GoogleLinkRow> linkOf(UUID accountId) {
    return jdbc
        .query(
            "SELECT linked_at FROM google_identity WHERE account_id = :id",
            new MapSqlParameterSource("id", accountId),
            (rs, i) -> new GoogleLinkRow(rs.getTimestamp("linked_at").toInstant()))
        .stream()
        .findFirst();
  }
}
