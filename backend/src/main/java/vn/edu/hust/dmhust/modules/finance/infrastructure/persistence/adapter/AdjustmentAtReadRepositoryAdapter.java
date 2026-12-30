package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;

@Repository
public class AdjustmentAtReadRepositoryAdapter implements AdjustmentAtReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public AdjustmentAtReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  // TRACE: US-S2-F15-007 AC-S2-F15-007-01
  // TRACE: US-S2-F15-008 AC-S2-F15-008-03
  public Optional<Page> history(
      UUID invoiceId, BalanceReference ref, int page, int size, Sort sort) {
    Objects.requireNonNull(invoiceId);
    Objects.requireNonNull(ref);
    Objects.requireNonNull(sort);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid adjustment history page");
    String order =
        switch (sort) {
          case POSTED_ASC -> "a.posted_at ASC,a.id ASC";
          case POSTED_DESC -> "a.posted_at DESC,a.id ASC";
          case ID_ASC -> "a.id ASC";
        };
    var params =
        new MapSqlParameterSource("invoice", invoiceId)
            .addValue("revision", ref.ledgerRevision())
            .addValue("asOf", Timestamp.from(ref.asOf()))
            .addValue("status", "ALL")
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
    String sql =
        PostedBalanceSql.basis().replace("/*SCOPE*/", "i.id=:invoice")
            + """
            , adjustment_total AS (
              SELECT COUNT(*) AS total FROM finance_adjustment a JOIN filtered f ON f.id=a.invoice_id
              WHERE a.ledger_revision<=:revision AND a.posted_at<=:asOf
            )
            SELECT h.committed_revision,basis_total.producer_complete,f.id AS owner_id,f.row_complete,t.total,a.*
            FROM head h CROSS JOIN totals basis_total LEFT JOIN filtered f ON TRUE CROSS JOIN adjustment_total t
            LEFT JOIN LATERAL (
              SELECT a.* FROM finance_adjustment a WHERE a.invoice_id=f.id
                AND a.ledger_revision<=:revision AND a.posted_at<=:asOf ORDER BY
            """
            + order
            + " LIMIT :limit OFFSET :offset) a ON TRUE ORDER BY "
            + order;
    return JitOffRead.query(
        jdbc,
        sql,
        params,
        (ResultSetExtractor<Optional<Page>>)
            rs -> {
              if (!rs.next())
                throw new IllegalStateException("Missing Finance publication producer");
              if (ref.ledgerRevision() > rs.getLong("committed_revision"))
                throw new IllegalStateException("Invalid retained financial cut");
              if (!rs.getBoolean("producer_complete"))
                throw new IllegalStateException(
                    "Adjustment history has incomplete financial producer");
              if (rs.getObject("owner_id") == null) return Optional.empty();
              if (!rs.getBoolean("row_complete"))
                throw new IllegalStateException(
                    "Adjustment history has incomplete financial basis");
              var rows = new ArrayList<ChargeAdjustment>();
              long total = rs.getLong("total");
              do {
                if (rs.getObject("id") != null)
                  rows.add(
                      new ChargeAdjustment(
                          rs.getObject("id", UUID.class),
                          rs.getObject("invoice_id", UUID.class),
                          rs.getBigDecimal("amount").toBigIntegerExact(),
                          rs.getString("reason"),
                          rs.getObject("actor", UUID.class),
                          rs.getTimestamp("posted_at").toInstant(),
                          rs.getDate("service_period").toLocalDate(),
                          rs.getObject("source_correction_identity", UUID.class),
                          rs.getLong("ledger_revision")));
              } while (rs.next());
              return Optional.of(new Page(invoiceId, rows, total, page, size));
            });
  }
}
