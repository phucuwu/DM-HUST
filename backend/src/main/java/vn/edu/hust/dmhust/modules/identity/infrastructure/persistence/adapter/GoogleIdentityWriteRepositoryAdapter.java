package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.domain.GoogleIssuer;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.DuplicateGoogleIdentityException;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.GoogleIdentityWriteRepository;

/** JDBC adapter for Google identity links and authorization requests (S2-F12 slice S10). */
// TRACE: US-S2-F12-006 AC-S2-F12-006-01 AC-S2-F12-006-02 AC-S2-F12-006-04
@Repository
public class GoogleIdentityWriteRepositoryAdapter implements GoogleIdentityWriteRepository {

  private final NamedParameterJdbcOperations jdbc;

  public GoogleIdentityWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void issueRequest(
      UUID id,
      String stateDigest,
      String bindingDigest,
      String nonce,
      String purpose,
      UUID accountId,
      Instant at,
      Instant expiresAt) {
    jdbc.update(
        "INSERT INTO oauth_authorization_request (id, state_digest, binding_digest, nonce,"
            + " purpose, account_id, issued_at, expires_at) VALUES (:id, :state, :binding, :nonce,"
            + " :purpose, :account, :at, :expires)",
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("state", stateDigest)
            .addValue("binding", bindingDigest)
            .addValue("nonce", nonce)
            .addValue("purpose", purpose)
            .addValue("account", accountId)
            .addValue("at", Timestamp.from(at))
            .addValue("expires", Timestamp.from(expiresAt)));
  }

  @Override
  public Optional<AuthorizationRequest> consume(String stateDigest, Instant now) {
    return jdbc
        .query(
            "UPDATE oauth_authorization_request SET consumed_at = :now"
                + " WHERE state_digest = :state AND consumed_at IS NULL AND expires_at > :now"
                + " RETURNING binding_digest, nonce, purpose, account_id",
            new MapSqlParameterSource()
                .addValue("state", stateDigest)
                .addValue("now", Timestamp.from(now)),
            (rs, i) ->
                new AuthorizationRequest(
                    rs.getString("binding_digest"),
                    rs.getString("nonce"),
                    rs.getString("purpose"),
                    rs.getObject("account_id", UUID.class)))
        .stream()
        .findFirst();
  }

  @Override
  public boolean lockAccount(UUID accountId) {
    return !jdbc.queryForList(
            "SELECT id FROM user_account WHERE id = :id FOR UPDATE",
            new MapSqlParameterSource("id", accountId),
            UUID.class)
        .isEmpty();
  }

  @Override
  public boolean hasLink(UUID accountId) {
    Boolean linked =
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM google_identity WHERE account_id = :id)",
            new MapSqlParameterSource("id", accountId),
            Boolean.class);
    return Boolean.TRUE.equals(linked);
  }

  @Override
  public Optional<UUID> accountOf(String issuer, String subject) {
    return jdbc
        .queryForList(
            "SELECT account_id FROM google_identity"
                + " WHERE issuer IN (:issuers) AND subject = :subject",
            new MapSqlParameterSource()
                // A link stored under either Google spelling is the same identity.
                .addValue("issuers", spellingsOf(issuer))
                .addValue("subject", subject),
            UUID.class)
        .stream()
        .findFirst();
  }

  @Override
  public void link(UUID accountId, String issuer, String subject, Instant at) {
    try {
      jdbc.update(
          "INSERT INTO google_identity (account_id, issuer, subject, linked_at)"
              + " VALUES (:account, :issuer, :subject, :at)",
          new MapSqlParameterSource()
              .addValue("account", accountId)
              .addValue("issuer", issuer)
              .addValue("subject", subject)
              .addValue("at", Timestamp.from(at)));
    } catch (DuplicateKeyException e) {
      throw new DuplicateGoogleIdentityException(e);
    }
  }

  private static Set<String> spellingsOf(String issuer) {
    return GoogleIssuer.SPELLINGS.contains(issuer) ? GoogleIssuer.SPELLINGS : Set.of(issuer);
  }
}
