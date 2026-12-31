package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.*;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;

@Repository
public class ReadingDirectoryReadRepositoryAdapter implements ReadingDirectoryReadRepository {
  private final NamedParameterJdbcOperations jdbc;

  public ReadingDirectoryReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  private static final String PROJECTION =
      """
      t.id AS reading_id,t.meter_id,t.unit,r.id AS revision_id,r.revision,r.observed_at,
      r.register_value,r.recorded_at,r.actor_id,r.evidence_reference,r.source_correction_id,
      c.id AS origin_id,c.source_kind,c.source_id,c.previous_revision,c.corrected_revision,c.reason,
      c.recorded_at AS origin_recorded,c.actor_id AS origin_actor,c.evidence_reference AS origin_evidence,
      (re.kind='ROLLOVER' AND oe.kind='CORRECTION') AS retained_rollover
      """;

  /** Evidence kinds of the revision and its origin; see {@link #PROJECTION}. */
  private static final String EVIDENCE_KINDS =
      """
      LEFT JOIN finance_evidence re ON re.id=r.evidence_reference
      LEFT JOIN finance_evidence oe ON oe.id=c.evidence_reference
      """;

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public Page page(Query query) {
    Objects.requireNonNull(query);
    var p =
        new MapSqlParameterSource("sort", query.sort())
            .addValue("limit", query.size())
            .addValue("offset", (long) query.page() * query.size());
    var filters = new ArrayList<String>(3);
    if (query.meterId() != null) {
      filters.add("t.meter_id=:meter");
      p.addValue("meter", query.meterId());
    }
    if (query.from() != null) {
      filters.add("t.observed_at>=:from");
      p.addValue("from", Timestamp.from(query.from()));
    }
    if (query.to() != null) {
      filters.add("t.observed_at<:to");
      p.addValue("to", Timestamp.from(query.to()));
    }
    String where = filters.isEmpty() ? "" : " WHERE " + String.join(" AND ", filters);
    String time =
        switch (query.sort()) {
          case "observedAt,desc" -> "t.observed_at DESC,";
          case "observedAt,asc" -> "t.observed_at,";
          default -> "";
        };
    // Count and pick the page from finance_reading alone, then join only the chosen rows. Its
    // observed_at and current_revision equal the revision's observed_at and id; revision() refuses
    // a chosen row where they do not.
    String sql =
        "WITH total AS(SELECT count(*) AS total FROM finance_reading t"
            + where
            + "),page AS(SELECT t.* FROM finance_reading t"
            + where
            + " ORDER BY "
            + time
            + "t.current_revision LIMIT :limit OFFSET :offset),chosen AS(SELECT "
            + PROJECTION
            + """
            ,t.observed_at AS canonical_observed,t.register_value AS canonical_value,t.source_revision
            FROM page t LEFT JOIN finance_reading_revision r ON (r.id,r.reading_id)=(t.current_revision,t.id)
            LEFT JOIN finance_source_correction c ON c.id=r.source_correction_id
            """
            + EVIDENCE_KINDS
            + """
            )
            SELECT NULL::uuid AS owner_id,n.total,s.* FROM total n LEFT JOIN chosen s ON TRUE
            ORDER BY CASE WHEN :sort='observedAt,desc' THEN s.observed_at END DESC,
             CASE WHEN :sort='observedAt,asc' THEN s.observed_at END ASC,s.revision_id ASC
            """;
    return read(sql, p, query.page(), query.size(), true)
        .orElseThrow(() -> new IllegalStateException("Missing reading count"));
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-08
  @Override
  public Optional<Page> history(UUID id, int page, int size) {
    Objects.requireNonNull(id);
    if (page < 0 || size < 1 || size > 100)
      throw new IllegalArgumentException("Invalid reading history page");
    var p =
        new MapSqlParameterSource("id", id)
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
    String sql =
        "WITH owner AS(SELECT id,meter_id,unit FROM finance_reading WHERE id=:id),filtered AS(SELECT "
            + PROJECTION
            + """
            FROM owner t JOIN finance_reading_revision r ON r.reading_id=t.id
            LEFT JOIN finance_source_correction c ON c.id=r.source_correction_id
            """
            + EVIDENCE_KINDS
            + """
            ),
            total AS(SELECT count(*) AS total FROM filtered),
            chosen AS(SELECT * FROM filtered ORDER BY revision,revision_id LIMIT :limit OFFSET :offset)
            SELECT o.id AS owner_id,n.total,s.* FROM owner o CROSS JOIN total n LEFT JOIN chosen s ON TRUE
            ORDER BY s.revision,s.revision_id
            """;
    return read(sql, p, page, size, false);
  }

  private Optional<Page> read(
      String sql, MapSqlParameterSource p, int page, int size, boolean current) {
    return jdbc.query(
        sql,
        p,
        (ResultSetExtractor<Optional<Page>>)
            rs -> {
              if (!rs.next()) return Optional.empty();
              long total = rs.getLong("total");
              UUID owner = rs.getObject("owner_id", UUID.class);
              if (!current && total < 1)
                throw new IllegalStateException("Missing original reading history");
              var items = new ArrayList<Revision>();
              do {
                if (rs.getObject("reading_id") == null) continue;
                items.add(revision(rs, current));
              } while (rs.next());
              return Optional.of(new Page(owner, items, total, page, size));
            });
  }

  private static Revision revision(ResultSet rs, boolean current) throws SQLException {
    UUID id = rs.getObject("revision_id", UUID.class),
        reading = rs.getObject("reading_id", UUID.class);
    if (id == null) throw new IllegalStateException("Missing current reading revision");
    long version = rs.getLong("revision");
    Instant observed = rs.getTimestamp("observed_at").toInstant(),
        recorded = rs.getTimestamp("recorded_at").toInstant();
    var value = rs.getBigDecimal("register_value");
    if (current
        && (version != rs.getLong("source_revision")
            || !observed.equals(rs.getTimestamp("canonical_observed").toInstant())
            || value.compareTo(rs.getBigDecimal("canonical_value")) != 0))
      throw new IllegalStateException("Reading projection does not match retained history");
    UUID origin = rs.getObject("source_correction_id", UUID.class);
    String previous = null, reason = null;
    if (origin == null) {
      if (version != 1) throw new IllegalStateException("Missing retained reading correction");
    } else {
      previous = rs.getString("previous_revision");
      reason = rs.getString("reason");
      if (version <= 1
          || !origin.equals(rs.getObject("origin_id", UUID.class))
          || !"READING".equals(rs.getString("source_kind"))
          || !reading.equals(rs.getObject("source_id", UUID.class))
          || !Long.toString(version - 1).equals(previous)
          || !Long.toString(version).equals(rs.getString("corrected_revision"))
          || !Objects.equals(
              rs.getObject("actor_id", UUID.class), rs.getObject("origin_actor", UUID.class))
          // A corrected revision that closes a retained cycle keeps its ROLLOVER proof while the
          // origin keeps the CORRECTION evidence (decision ROLL-1); otherwise both are the same.
          || !(Objects.equals(
                  rs.getObject("evidence_reference", UUID.class),
                  rs.getObject("origin_evidence", UUID.class))
              || rs.getBoolean("retained_rollover"))
          || !Objects.equals(rs.getTimestamp("recorded_at"), rs.getTimestamp("origin_recorded"))
          || reason == null
          || reason.isBlank())
        throw new IllegalStateException("Unmatched reading correction origin");
    }
    return new Revision(
        id,
        reading,
        rs.getObject("meter_id", UUID.class),
        observed,
        value,
        rs.getString("unit"),
        version,
        recorded,
        previous,
        origin,
        reason);
  }
}
