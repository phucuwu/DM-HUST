package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;

@Repository
public class EvidenceReadRepositoryAdapter implements EvidenceReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public EvidenceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  @Override
  public Optional<EvidenceRow> find(UUID id) {
    return jdbc
        .query(
            "SELECT id,kind,sha256,size_bytes,media_type,actor_id,created_at,retention_held FROM finance_evidence WHERE id=:id",
            new MapSqlParameterSource("id", id),
            (r, n) ->
                new EvidenceRow(
                    r.getObject("id", UUID.class),
                    FinanceEvidence.Kind.valueOf(r.getString("kind")),
                    r.getString("sha256"),
                    r.getInt("size_bytes"),
                    r.getString("media_type"),
                    r.getObject("actor_id", UUID.class),
                    r.getTimestamp("created_at").toInstant(),
                    r.getBoolean("retention_held")))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  @Override
  public Optional<byte[]> content(UUID id) {
    return jdbc
        .query(
            "SELECT content FROM finance_evidence WHERE id=:id",
            new MapSqlParameterSource("id", id),
            (r, n) -> r.getBytes(1))
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  @Override
  public Optional<EvidenceIntegrity> findWithIntegrity(UUID id) {
    return jdbc
        .query(
            "SELECT id,kind,sha256,size_bytes,media_type,actor_id,created_at,retention_held,"
                + "content IS NOT NULL AS has_content,"
                + "octet_length(content) AS actual_size,"
                + "encode(sha256(content),'hex') AS actual_sha256 "
                + "FROM finance_evidence WHERE id=:id",
            new MapSqlParameterSource("id", id),
            (r, n) -> {
              var row =
                  new EvidenceRow(
                      r.getObject("id", UUID.class),
                      FinanceEvidence.Kind.valueOf(r.getString("kind")),
                      r.getString("sha256"),
                      r.getInt("size_bytes"),
                      r.getString("media_type"),
                      r.getObject("actor_id", UUID.class),
                      r.getTimestamp("created_at").toInstant(),
                      r.getBoolean("retention_held"));
              boolean hasContent = r.getBoolean("has_content");
              return new EvidenceIntegrity(
                  row,
                  hasContent,
                  hasContent ? r.getInt("actual_size") : 0,
                  hasContent ? r.getString("actual_sha256") : null);
            })
        .stream()
        .findFirst();
  }
}
