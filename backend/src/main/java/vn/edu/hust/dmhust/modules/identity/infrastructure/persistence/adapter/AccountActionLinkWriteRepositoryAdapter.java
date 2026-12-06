package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.EndReason;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.Purpose;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountActionLinkWriteRepository;

/** JDBC adapter for {@code account_action_link} (S2-F12 slice S5). */
// TRACE: US-S2-F12-005 AC-S2-F12-005-01 AC-S2-F12-005-03 AC-S2-F12-003-03
@Repository
public class AccountActionLinkWriteRepositoryAdapter implements AccountActionLinkWriteRepository {

  private static final String COLUMNS =
      "id, account_id, purpose, issued_at, expires_at, consumed_at, invalidated_at";

  private final NamedParameterJdbcOperations jdbc;

  public AccountActionLinkWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void issue(AccountActionLink link, String secretDigest) {
    jdbc.update(
        "INSERT INTO account_action_link (id, account_id, purpose, secret_digest, issued_at,"
            + " expires_at) VALUES (:id, :account, :purpose, :digest, :issued, :expires)",
        new MapSqlParameterSource()
            .addValue("id", link.id())
            .addValue("account", link.accountId())
            .addValue("purpose", link.purpose().name())
            .addValue("digest", secretDigest)
            .addValue("issued", utc(link.issuedAt()))
            .addValue("expires", utc(link.expiresAt())));
  }

  @Override
  public int endOpen(UUID accountId, Purpose purpose, EndReason reason, Instant now) {
    return jdbc.update(
        "UPDATE account_action_link SET invalidated_at = :now, invalidation_reason = :reason"
            + " WHERE account_id = :account AND consumed_at IS NULL AND invalidated_at IS NULL"
            + (purpose == null ? "" : " AND purpose = :purpose"),
        new MapSqlParameterSource()
            .addValue("account", accountId)
            .addValue("purpose", purpose == null ? null : purpose.name())
            .addValue("reason", reason.name())
            .addValue("now", utc(now)));
  }

  @Override
  public Optional<AccountActionLink> findByDigest(String secretDigest) {
    return jdbc
        .query(
            "SELECT " + COLUMNS + " FROM account_action_link WHERE secret_digest = :digest",
            Map.of("digest", secretDigest),
            (rs, i) -> row(rs))
        .stream()
        .findFirst();
  }

  @Override
  public Optional<AccountActionLink> lock(UUID linkId) {
    return jdbc
        .query(
            "SELECT " + COLUMNS + " FROM account_action_link WHERE id = :id FOR UPDATE",
            Map.of("id", linkId),
            (rs, i) -> row(rs))
        .stream()
        .findFirst();
  }

  @Override
  public void consume(UUID linkId, Instant now) {
    jdbc.update(
        "UPDATE account_action_link SET consumed_at = :now WHERE id = :id",
        new MapSqlParameterSource().addValue("id", linkId).addValue("now", utc(now)));
  }

  private static AccountActionLink row(ResultSet rs) throws SQLException {
    return new AccountActionLink(
        rs.getObject("id", UUID.class),
        rs.getObject("account_id", UUID.class),
        Purpose.valueOf(rs.getString("purpose")),
        instant(rs.getTimestamp("issued_at")),
        instant(rs.getTimestamp("expires_at")),
        instant(rs.getTimestamp("consumed_at")),
        instant(rs.getTimestamp("invalidated_at")));
  }

  private static Instant instant(Timestamp timestamp) {
    return timestamp == null ? null : timestamp.toInstant();
  }

  private static OffsetDateTime utc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
