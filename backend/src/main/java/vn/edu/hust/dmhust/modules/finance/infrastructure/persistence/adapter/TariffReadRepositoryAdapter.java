package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.TariffReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;

@Repository
public class TariffReadRepositoryAdapter implements TariffReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public TariffReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  @Override
  public Page page(Query query) {
    Objects.requireNonNull(query);
    var p =
        new MapSqlParameterSource("assignment", query.assignmentId())
            .addValue("utility", query.utility() == null ? null : query.utility().name())
            .addValue("sort", query.sort())
            .addValue("limit", query.size())
            .addValue("offset", (long) query.page() * query.size());
    return jdbc.query(
        """
        WITH filtered AS(SELECT * FROM finance_tariff
          WHERE (CAST(:assignment AS uuid) IS NULL OR assignment_scope=:assignment)
            AND (CAST(:utility AS text) IS NULL OR utility=:utility)),
        total AS(SELECT count(*) AS total FROM filtered),
        chosen AS(SELECT * FROM filtered ORDER BY
          CASE WHEN :sort='effectiveMonth,desc' THEN effective_month END DESC,
          CASE WHEN :sort='effectiveMonth,asc' THEN effective_month END ASC,id ASC
          LIMIT :limit OFFSET :offset)
        SELECT n.total,t.id AS tariff_id,t.assignment_scope,t.utility,t.effective_month,
          t.unit_price AS retained_price,r.id AS revision_id,r.effective_month AS revision_month,
          r.unit_price,r.revision,r.action
        FROM total n LEFT JOIN chosen t ON TRUE
        LEFT JOIN finance_tariff_revision r ON (r.tariff_id,r.id)=(t.id,t.current_revision)
        ORDER BY CASE WHEN :sort='effectiveMonth,desc' THEN t.effective_month END DESC,
          CASE WHEN :sort='effectiveMonth,asc' THEN t.effective_month END ASC,t.id ASC
        """,
        p,
        (ResultSetExtractor<Page>)
            rs -> {
              if (!rs.next()) throw new IllegalStateException("Missing tariff count");
              long total = rs.getLong("total");
              var items = new ArrayList<Entry>();
              do {
                if (rs.getObject("tariff_id") == null) continue;
                if (rs.getObject("revision_id") == null)
                  throw new IllegalStateException("Missing current tariff history");
                boolean cancelled = "CANCEL_FUTURE".equals(rs.getString("action"));
                var month = rs.getObject("effective_month", LocalDate.class);
                var price = rs.getBigDecimal("retained_price");
                var childPrice = rs.getBigDecimal("unit_price");
                if (!month.equals(rs.getObject("revision_month", LocalDate.class))
                    || (cancelled
                        ? childPrice != null
                        : childPrice == null || price.compareTo(childPrice) != 0))
                  throw new IllegalStateException(
                      "Tariff projection does not match current history");
                items.add(
                    new Entry(
                        rs.getObject("tariff_id", UUID.class),
                        new UtilityTariff.Rate(
                            rs.getObject("assignment_scope", UUID.class),
                            Meter.Utility.valueOf(rs.getString("utility")),
                            month,
                            price,
                            rs.getLong("revision"),
                            cancelled)));
              } while (rs.next());
              return new Page(items, total, query.page(), query.size());
            });
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  @Override
  public Optional<UtilityTariff.Rate> find(UUID tariffId) {
    return jdbc
        .query(
            """
            SELECT t.assignment_scope,t.utility,t.effective_month,t.unit_price AS retained_price,
              r.effective_month AS revision_month,r.unit_price,r.revision,r.action
            FROM finance_tariff t JOIN finance_tariff_revision r ON (r.tariff_id,r.id)=(t.id,t.current_revision)
            WHERE t.id=:id
            """,
            new MapSqlParameterSource("id", Objects.requireNonNull(tariffId)),
            (rs, n) -> {
              boolean cancelled = "CANCEL_FUTURE".equals(rs.getString("action"));
              var month = rs.getObject("effective_month", LocalDate.class);
              var price = rs.getBigDecimal("retained_price");
              if (!month.equals(rs.getObject("revision_month", LocalDate.class))
                  || (!cancelled && price.compareTo(rs.getBigDecimal("unit_price")) != 0))
                throw new IllegalStateException("Tariff projection does not match current history");
              return new UtilityTariff.Rate(
                  rs.getObject("assignment_scope", UUID.class),
                  Meter.Utility.valueOf(rs.getString("utility")),
                  month,
                  price,
                  rs.getLong("revision"),
                  cancelled);
            })
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  @Override
  public Optional<UtilityTariff.Rate> effective(
      UUID assignment, Meter.Utility utility, YearMonth month) {
    var p =
        new MapSqlParameterSource("assignment", Objects.requireNonNull(assignment))
            .addValue("utility", utility.name())
            .addValue("month", month.atDay(1));
    return jdbc
        .query(
            """
            SELECT r.effective_month,r.unit_price,r.revision FROM finance_tariff t
            JOIN finance_tariff_revision r ON (r.tariff_id,r.id)=(t.id,t.current_revision)
            WHERE t.assignment_scope=:assignment AND t.utility=:utility
              AND r.effective_month <= :month AND r.action <> 'CANCEL_FUTURE'
            ORDER BY r.effective_month DESC LIMIT 1
            """,
            p,
            (rs, n) ->
                new UtilityTariff.Rate(
                    assignment,
                    utility,
                    rs.getObject("effective_month", LocalDate.class),
                    rs.getBigDecimal("unit_price"),
                    rs.getLong("revision"),
                    false))
        .stream()
        .findFirst();
  }
}
