package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;

@Repository
public class AdjustmentReadRepositoryAdapter implements AdjustmentReadRepository {
  private final NamedParameterJdbcOperations jdbc;
  private static final String FACTS =
      """
      SELECT a.*,COALESCE((i.id IS NOT NULL AND m.id IS NOT NULL AND i.original_total>0
        AND m.billing_month=a.service_period AND c.id IS NOT NULL AND e.id IS NOT NULL
        AND e.kind='CORRECTION' AND e.created_at<=c.recorded_at AND c.recorded_at<=a.posted_at
        AND l.id IS NOT NULL AND l.invoice_id=a.invoice_id AND l.signed_amount=a.amount
        AND l.actor_id=a.actor AND l.posted_at=a.posted_at AND l.ledger_revision=a.ledger_revision
        AND EXISTS(SELECT 1 FROM finance_ledger_event original WHERE original.kind='ORIGINAL'
          AND original.invoice_id=i.id AND original.source_id=i.id AND original.signed_amount=i.original_total
          AND original.ledger_revision=i.issued_ledger_revision AND original.posted_at>=i.issued_at
          AND original.posted_at<=a.posted_at)),false) AS consistent
      FROM finance_adjustment a LEFT JOIN finance_invoice i ON i.id=a.invoice_id
      LEFT JOIN finance_month_result m ON m.id=i.month_result_id
      LEFT JOIN finance_source_correction c ON c.id=a.source_correction_identity
      LEFT JOIN finance_evidence e ON e.id=c.evidence_reference
      LEFT JOIN finance_ledger_event l ON l.kind='ADJUSTMENT' AND l.source_id=a.id
      """;

  public AdjustmentReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02
  @Override
  public Optional<ChargeAdjustment> find(UUID id) {
    return one("a.id=:id", new MapSqlParameterSource("id", Objects.requireNonNull(id)));
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02
  @Override
  public Optional<ChargeAdjustment> origin(UUID invoice, UUID correction) {
    return one(
        "a.invoice_id=:invoice AND a.source_correction_identity=:correction",
        new MapSqlParameterSource("invoice", Objects.requireNonNull(invoice))
            .addValue("correction", Objects.requireNonNull(correction)));
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02
  @Override
  public Optional<Page> history(UUID invoice, int page, int size) {
    Objects.requireNonNull(invoice);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid adjustment history page");
    var p =
        new MapSqlParameterSource("invoice", invoice)
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
    String sql =
        "WITH facts AS ("
            + FACTS
            + " WHERE a.invoice_id=:invoice),"
            + """
            owner AS (SELECT id FROM finance_invoice WHERE id=:invoice),
            health AS (SELECT count(*) AS total,COALESCE(bool_and(consistent),true) AS healthy FROM facts)
            SELECT o.id AS owner_id,h.total,h.healthy,f.* FROM owner o CROSS JOIN health h
            LEFT JOIN LATERAL(SELECT * FROM facts ORDER BY ledger_revision,id LIMIT :limit OFFSET :offset) f ON TRUE
            ORDER BY f.ledger_revision,f.id
            """;
    return jdbc.query(
        sql,
        p,
        (ResultSetExtractor<Optional<Page>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              if (!rs.getBoolean("healthy"))
                throw new IllegalStateException("Inconsistent adjustment history publication");
              long total = rs.getLong("total");
              var rows = new ArrayList<ChargeAdjustment>();
              do {
                if (rs.getObject("id") != null) rows.add(value(rs));
              } while (rs.next());
              return Optional.of(new Page(invoice, rows, total, page, size));
            });
  }

  private Optional<ChargeAdjustment> one(String condition, MapSqlParameterSource parameters) {
    return jdbc.query(
        FACTS + " WHERE " + condition,
        parameters,
        (ResultSetExtractor<Optional<ChargeAdjustment>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              return Optional.of(value(rs));
            });
  }

  private ChargeAdjustment value(ResultSet rs) throws SQLException {
    if (!rs.getBoolean("consistent"))
      throw new IllegalStateException("Inconsistent adjustment publication or source");
    return new ChargeAdjustment(
        rs.getObject("id", UUID.class),
        rs.getObject("invoice_id", UUID.class),
        rs.getBigDecimal("amount").toBigIntegerExact(),
        rs.getString("reason"),
        rs.getObject("actor", UUID.class),
        rs.getTimestamp("posted_at").toInstant(),
        rs.getObject("service_period", LocalDate.class),
        rs.getObject("source_correction_identity", UUID.class),
        rs.getLong("ledger_revision"));
  }
}
