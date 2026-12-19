package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

@Repository
public class MeterReadRepositoryAdapter implements MeterReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public MeterReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  @Override
  public Page list(int page, int size) {
    return list(page, size, Optional.empty(), false);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  @Override
  public Page list(int page, int size, Optional<Meter.Utility> utility, boolean descending) {
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid meter page");
    var selectedUtility = java.util.Objects.requireNonNull(utility).map(Enum::name).orElse(null);
    var direction = descending ? "DESC" : "ASC";
    return jdbc.query(
        """
        SELECT t.total,m.* FROM (SELECT count(*) AS total FROM finance_meter
          WHERE (:utility IS NULL OR utility=:utility)) t
        LEFT JOIN LATERAL (
          SELECT * FROM finance_meter WHERE (:utility IS NULL OR utility=:utility)
          ORDER BY id %s LIMIT :limit OFFSET :offset
        ) m ON TRUE ORDER BY m.id %s
        """
            .replace("%s", direction),
        new MapSqlParameterSource("limit", size)
            .addValue("offset", (long) page * size)
            .addValue("utility", selectedUtility, java.sql.Types.VARCHAR),
        (ResultSetExtractor<Page>)
            rs -> {
              var meters = new ArrayList<Meter>();
              var revisions = new HashMap<UUID, Long>();
              if (!rs.next()) throw new IllegalStateException("Missing meter count");
              long total = rs.getLong("total");
              do {
                if (rs.getObject("id") != null) {
                  revisions.put(rs.getObject("id", UUID.class), rs.getLong("revision"));
                  meters.add(
                      new Meter(
                          rs.getObject("id", UUID.class),
                              Meter.Utility.valueOf(rs.getString("utility")),
                          rs.getString("unit"), rs.getString("register_identity"),
                          rs.getString("normalized_identity"), rs.getBigDecimal("register_limit")));
                }
              } while (rs.next());
              return new Page(meters, total, page, size, revisions);
            });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  @Override
  public Optional<Meter> find(UUID id) {
    return findSnapshot(id).map(Snapshot::meter);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01
  @Override
  public Optional<Snapshot> findSnapshot(UUID id) {
    return jdbc
        .query(
            "SELECT id,utility,unit,register_identity,normalized_identity,register_limit,revision FROM finance_meter WHERE id=:id",
            new MapSqlParameterSource("id", id),
            (r, n) ->
                new Snapshot(
                    new Meter(
                        r.getObject("id", UUID.class),
                        Meter.Utility.valueOf(r.getString("utility")),
                        r.getString("unit"),
                        r.getString("register_identity"),
                        r.getString("normalized_identity"),
                        r.getBigDecimal("register_limit")),
                    r.getLong("revision")))
        .stream()
        .findFirst();
  }
}
