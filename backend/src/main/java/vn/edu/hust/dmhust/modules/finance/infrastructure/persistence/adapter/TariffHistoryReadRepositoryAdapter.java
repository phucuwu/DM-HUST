package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.TariffHistoryReadRepository;

@Repository
public class TariffHistoryReadRepositoryAdapter implements TariffHistoryReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public TariffHistoryReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-003 AC-S2-F15-003-02
  @Override
  public Optional<Page> read(UUID tariffId, int page, int size) {
    Objects.requireNonNull(tariffId);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid tariff history page");
    var p =
        new MapSqlParameterSource("id", tariffId)
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
    return jdbc.query(
        """
        WITH owner AS (SELECT id FROM finance_tariff WHERE id=:id),
        total AS (SELECT count(*) AS total FROM finance_tariff_revision WHERE tariff_id=:id)
        SELECT o.id AS owner_id,t.total,r.* FROM owner o CROSS JOIN total t
        LEFT JOIN LATERAL(SELECT id,revision,action,unit_price,effective_month,recorded_at,
          actor_id,source_correction_id,reason FROM finance_tariff_revision
          WHERE tariff_id=o.id ORDER BY revision,id LIMIT :limit OFFSET :offset) r ON TRUE
        ORDER BY r.revision,r.id
        """,
        p,
        (ResultSetExtractor<Optional<Page>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              long total = rs.getLong("total");
              var rows = new ArrayList<Revision>();
              do {
                if (rs.getObject("id") == null) continue;
                rows.add(
                    new Revision(
                        rs.getObject("id", UUID.class),
                        rs.getLong("revision"),
                        rs.getString("action"),
                        rs.getBigDecimal("unit_price"),
                        rs.getObject("effective_month", LocalDate.class),
                        rs.getTimestamp("recorded_at").toInstant(),
                        rs.getObject("actor_id", UUID.class),
                        rs.getObject("source_correction_id", UUID.class),
                        rs.getString("reason")));
              } while (rs.next());
              return Optional.of(new Page(tariffId, rows, total, page, size));
            });
  }
}
