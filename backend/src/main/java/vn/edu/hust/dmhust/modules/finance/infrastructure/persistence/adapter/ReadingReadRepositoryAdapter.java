package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingReadRepository;

@Repository
public class ReadingReadRepositoryAdapter implements ReadingReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReadingReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public Optional<Current> find(UUID id) {
    return jdbc.query(
        """
        SELECT t.id AS reading_id,t.meter_id,t.unit,t.accepted_at,t.import_id,
          t.observed_at AS current_observed,t.register_value AS current_value,t.source_revision,
          r.id,r.revision,r.register_value,r.observed_at,r.evidence_reference,r.recorded_at,r.actor_id,r.source_correction_id
        FROM finance_reading t LEFT JOIN finance_reading_revision r ON r.id=t.current_revision AND r.reading_id=t.id
        WHERE t.id=:id
        """,
        new MapSqlParameterSource("id", Objects.requireNonNull(id)),
        (ResultSetExtractor<Optional<Current>>)
            r -> {
              if (!r.next()) return Optional.empty();
              if (r.getObject("id") == null
                  || r.getLong("revision") != r.getLong("source_revision")
                  || r.getBigDecimal("register_value").compareTo(r.getBigDecimal("current_value"))
                      != 0
                  || !r.getTimestamp("observed_at").equals(r.getTimestamp("current_observed")))
                throw new IllegalStateException(
                    "Canonical reading projection does not match immutable revision");
              return Optional.of(
                  new Current(
                      r.getObject("reading_id", UUID.class),
                      r.getObject("meter_id", UUID.class),
                      r.getString("unit"),
                      r.getTimestamp("accepted_at").toInstant(),
                      r.getObject("import_id", UUID.class),
                      revision(r)));
            });
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public Optional<Page> history(UUID id, int page, int size) {
    Objects.requireNonNull(id);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid reading history page");
    return jdbc.query(
        """
        WITH owner AS(SELECT id FROM finance_reading WHERE id=:id),
        total AS(SELECT count(*) AS total FROM finance_reading_revision WHERE reading_id=:id)
        SELECT o.id AS owner_id,t.total,r.* FROM owner o CROSS JOIN total t
        LEFT JOIN LATERAL(SELECT id,revision,register_value,observed_at,evidence_reference,
          recorded_at,actor_id,source_correction_id FROM finance_reading_revision
          WHERE reading_id=o.id ORDER BY revision,id LIMIT :limit OFFSET :offset) r ON TRUE
        ORDER BY r.revision,r.id
        """,
        new MapSqlParameterSource("id", id)
            .addValue("limit", size)
            .addValue("offset", (long) page * size),
        (ResultSetExtractor<Optional<Page>>)
            r -> {
              if (!r.next()) return Optional.empty();
              long total = r.getLong("total");
              var rows = new ArrayList<Revision>();
              do {
                if (r.getObject("id") != null) rows.add(revision(r));
              } while (r.next());
              return Optional.of(new Page(id, rows, total, page, size));
            });
  }

  private static Revision revision(ResultSet r) throws SQLException {
    return new Revision(
        r.getObject("id", UUID.class),
        r.getLong("revision"),
        r.getBigDecimal("register_value"),
        r.getTimestamp("observed_at").toInstant(),
        r.getObject("evidence_reference", UUID.class),
        r.getTimestamp("recorded_at").toInstant(),
        r.getObject("actor_id", UUID.class),
        r.getObject("source_correction_id", UUID.class));
  }
}
