package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.FinancialReferenceReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;

@Repository
public class FinancialReferenceReadRepositoryAdapter implements FinancialReferenceReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public FinancialReferenceReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public Optional<FinancialReadReference> find(UUID id, String scope) {
    var found =
        jdbc.query(
            "SELECT id,as_of,ledger_revision,authorized_context_hash,created_at,retained_by_source FROM finance_financial_reference WHERE id=:id AND authorized_context_hash=:scope",
            new MapSqlParameterSource("id", Objects.requireNonNull(id))
                .addValue("scope", Objects.requireNonNull(scope)),
            (rs, n) ->
                new FinancialReadReference(
                    rs.getObject("id", UUID.class),
                    rs.getTimestamp("as_of").toInstant(),
                    rs.getLong("ledger_revision"),
                    rs.getString("authorized_context_hash"),
                    rs.getTimestamp("created_at").toInstant(),
                    rs.getObject("retained_by_source", UUID.class)));
    return found.stream().findFirst();
  }
}
